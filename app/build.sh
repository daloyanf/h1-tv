#!/usr/bin/env bash
#
# 简洁桌面（API 19）—— 无 Gradle 构建
# 手工 aapt2 + javac + d8 + zipalign + apksigner，编译期只允许 Android 4.4 API。
#
set -euo pipefail

die() { printf '\033[1;31m%s\033[0m\n' "$*" >&2; exit 1; }

ROOT="$(cd "$(dirname "$0")" && pwd)"
# SDK 自动探测：优先 $ANDROID_SDK，其次常见安装位置；
# build-tools 取最高版本，平台取最低版本（保证只用到 API 19 就有的类）。
SDK="${ANDROID_SDK:-}"
if [ -z "$SDK" ]; then
  for candidate in "$HOME/android-sdk" "$HOME/.local/share/android-sdk" "$HOME/Android/Sdk"; do
    if [ -d "$candidate/build-tools" ] && [ -d "$candidate/platforms" ]; then
      SDK="$candidate"
      break
    fi
  done
fi
[ -n "$SDK" ] || die "找不到 Android SDK，请设置 ANDROID_SDK"
BT="$(ls -1d "$SDK"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
BT="${BT%/}"
AJ="$(ls -1d "$SDK"/platforms/android-*/ 2>/dev/null | sort -V | head -1)"
AJ="${AJ%/}/android.jar"
KS="${CLEANHOME_KEYSTORE:-$HOME/.android-keys/h1home.jks}"
KSPASS="${CLEANHOME_KEYPASS_FILE:-$HOME/.android-keys/h1home.pass}"
ALIAS="${CLEANHOME_KEY_ALIAS:-h1home}"
OUT="$ROOT/build"
VERSION=1.0

[ -x "$BT/aapt2" ] || die "缺少 aapt2：$BT"
[ -f "$AJ" ] || die "缺少 android-19/android.jar：$AJ"
[ -f "$KS" ] || die "缺少签名密钥：$KS"
[ -f "$KSPASS" ] || die "缺少密钥口令：$KSPASS"

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen"

printf '\n\033[1;36m== 1/5 资源与清单\033[0m\n'
"$BT/aapt2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$AJ" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --min-sdk-version 19 \
  --target-sdk-version 19 \
  --java "$OUT/gen" \
  "$OUT/res.zip"

printf '\n\033[1;36m== 2/5 javac（bootclasspath=android-19）\033[0m\n'
find "$ROOT/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
LAMBDA_STUBS="$BT/core-lambda-stubs.jar"
BOOT="$AJ"
[ -f "$LAMBDA_STUBS" ] && BOOT="$AJ:$LAMBDA_STUBS"
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$BOOT" \
  -d "$OUT/classes" @"$OUT/sources.txt"
python3 "$ROOT/tools/fix_class_jdk.py" "$OUT/classes"

printf '\n\033[1;36m== 3/5 d8\033[0m\n'
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --min-api 19 --lib "$AJ" --release --output "$OUT/dex" @"$OUT/classes.txt"

printf '\n\033[1;36m== 4/5 组装 + zipalign\033[0m\n'
python3 - "$OUT" <<'PY'
import os, shutil, sys, zipfile
out = sys.argv[1]
unsigned = os.path.join(out, 'unsigned.apk')
shutil.copyfile(os.path.join(out, 'base.apk'), unsigned)
with zipfile.ZipFile(unsigned, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(out, 'dex', 'classes.dex'), 'classes.dex')
print('  entries:', ', '.join(zipfile.ZipFile(unsigned).namelist()))
PY
"$BT/zipalign" -p -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

printf '\n\033[1;36m== 5/5 签名（仅 v1）\033[0m\n'
FINAL="$OUT/cleanhome-$VERSION.apk"
java -jar "$BT/lib/apksigner.jar" sign \
  --ks "$KS" --ks-key-alias "$ALIAS" --ks-pass "file:$KSPASS" \
  --min-sdk-version 19 \
  --v1-signing-enabled true --v2-signing-enabled false \
  --v3-signing-enabled false --v4-signing-enabled false \
  --out "$FINAL" "$OUT/aligned.apk"
java -jar "$BT/lib/apksigner.jar" verify -v --min-sdk-version 19 "$FINAL" 2>/dev/null \
  | grep -E 'Verifies|Verified using v1' || true
"$BT/aapt" dump badging "$FINAL" 2>/dev/null \
  | grep -E '^package:|^sdkVersion|^targetSdkVersion|^application-label' || true
ls -lh "$FINAL"

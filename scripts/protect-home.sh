#!/usr/bin/env bash
#
# 让 H1 ROM 的「主页键内存清理」跳过自建桌面。
#
# 取证（android.policy.jar + services.jar）：
#   PhoneWindowManager 在 HOME 键抬起 500ms 后调用
#   SystemUtilsManager.doRamClear()；该方法会 forceStopPackage 掉所有
#   不在硬编码白名单 / DBProcessKillList 里的第三方包。
#   桌面被杀 → 系统冷启动 → 0.5~0.8 秒黑屏。
#
# /data/dblist/DBProcessKillList 是 ROM 自带的名单（目录 0777，adb shell 可写），
# 每行一个包名；写进去的包不会被 doRamClear 杀。
#
# 用法：TV_HOST=<盒子IP>:5555 ./scripts/protect-home.sh
#
set -euo pipefail

DEV="${TV_HOST:?请先设置 TV_HOST（盒子地址，形如 <盒子IP>:5555）}"
PKG="${HOME_PACKAGE:-com.h1home}"
FILE="/data/dblist/DBProcessKillList"

if ! adb -s "$DEV" get-state >/dev/null 2>&1; then
  echo "设备未连接：$DEV" >&2
  exit 1
fi

tmp="$(mktemp)"
existing="$(adb -s "$DEV" shell "cat $FILE 2>/dev/null" | tr -d '\r' || true)"
{
  if [ -n "$existing" ]; then
    printf '%s\n' "$existing"
  fi
  printf '%s\n' "$PKG"
} | awk 'NF && !seen[$0]++' > "$tmp"

adb -s "$DEV" push "$tmp" "$FILE" >/dev/null
rm -f "$tmp"

echo "保护名单 $FILE："
adb -s "$DEV" shell "cat $FILE" | tr -d '\r'
echo
echo "验证（按主页键后不应出现 Force stopping $PKG）："
echo "  adb -s $DEV logcat -c && adb -s $DEV shell input keyevent 3"
echo "  adb -s $DEV logcat -d | grep -E 'Force stopping|Killing'"

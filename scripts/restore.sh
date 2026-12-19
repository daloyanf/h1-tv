#!/usr/bin/env bash
#
# 恢复 H1：解除 blocklist.txt 里所有包的 blocked 状态。
# 用法：TV_HOST=<盒子IP>:5555 ./scripts/restore.sh
#
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
DEV="${TV_HOST:?请先设置 TV_HOST（盒子地址，形如 <盒子IP>:5555）}"
LIST="$HERE/blocklist.txt"

[ -f "$LIST" ] || { echo "找不到 $LIST" >&2; exit 1; }

while read -r pkg; do
  [ -n "$pkg" ] || continue
  printf '%-55s ' "$pkg"
  adb -s "$DEV" shell "pm unblock $pkg" </dev/null 2>&1 | tr -d '\r'
done < "$LIST"

echo
echo "恢复完成后，如果需要把默认桌面切回当贝："
echo "  设置 → 主屏幕 → 当贝桌面"
echo
echo "当前仍处于 blocked 的包："
adb -s "$DEV" shell 'for p in $(pm list packages -u | sed "s/package://"); do d=$(dumpsys package $p | grep -m1 "User 0" | grep "blocked=true"); [ -n "$d" ] && echo $p; done' </dev/null 2>&1 | tr -d '\r'

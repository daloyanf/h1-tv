#!/usr/bin/env bash
#
# 只恢复 Etna 整包（HDMI 输入浏览/CEC）。
# 注意：Etna 的更新下载服务会随包一起恢复；本固件组件级 block 不可靠。
# 用法：TV_HOST=<盒子IP>:5555 ./scripts/restore-hdmi.sh
#
set -euo pipefail
DEV="${TV_HOST:?请先设置 TV_HOST（盒子地址，形如 <盒子IP>:5555）}"

echo "恢复 Etna 整包（HDMI 输入/CEC）"
adb -s "$DEV" shell 'pm unblock com.dangbei.lerad.etna.sample' </dev/null 2>&1 | tr -d '\r'

echo
echo "验证："
adb -s "$DEV" shell 'dumpsys package com.dangbei.lerad.etna.sample' </dev/null 2>&1 \
  | grep 'User 0' | head -1 | tr -d '\r'

echo
echo "注意：Etna 的更新下载服务会随包恢复运行，可能重新出现更新提示。"
echo "要同时屏蔽更新，需要只停更新 Activity/Service 的精细版，不能碰 HDMI。"

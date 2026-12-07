# 修复记录

本文记录三个已修问题的根因、修复与验证方法。环境：当贝 H1（Hi3798MV310 / Android 4.4.2 / API 19）。

## 1. 主页键黑屏（ROM 杀桌面进程）

现象：按 HOME 回到桌面时黑 0.5~0.8 秒。

| 位置 | 行为 |
|---|---|
| `android.policy.jar` → `PhoneWindowManager` | HOME 键抬起后 `postDelayed(500ms)` 调用 `SystemUtilsManager.doRamClear()` |
| `services.jar` → `SystemUtilsManagerService.doRamClear()` | 对 `getRunningAppProcesses()` 里所有不在硬编码白名单、且不在 `/data/dblist/DBProcessKillList` 的第三方包执行 `forceStopPackage()` |
| 结果 | 桌面进程被杀 → AMS 冷启动 → 黑屏 |

修复：

```bash
TV_HOST=<盒子IP>:5555 ./scripts/protect-home.sh    # 把 com.h1home 写进 /data/dblist/DBProcessKillList
```

`/data/dblist` 权限 `0777`，无需 root。名单里含桌面包名时 `doRamClear` 会跳过它，HOME 键只把已有任务带到前台。

验证：

```bash
adb -s "$TV" logcat -c
adb -s "$TV" shell input keyevent 3
adb -s "$TV" logcat -d | grep -E 'Force stopping|Killing'    # 不应出现 com.h1home
```

兜底：即使保护名单丢失，桌面也不会闪纯黑——主题 `HomeTheme` 的 `windowBackground` 是同一套渐变，`onCreate` 只建 UI，应用列表与图标在后台线程加载。

## 2. 边缘丢焦点

现象：全部应用网格首排按「上」、或菜单里按「左 / 上」之后，按键没反应、选中框消失。

根因（按 AOSP 4.4 源码核对）：

| 位置 | 行为 |
|---|---|
| 全部应用页 / 菜单 | 浮层叠在主屏之上，浮层背后的顶栏页签、卡片在 View 层仍是 `VISIBLE` + `focusable` |
| `GridView.commonKey` | 行首 / 行尾 / 首行 / 末行时 `arrowScroll` 返回 false，事件冒到 `ViewRootImpl` |
| `ViewRootImpl` 兜底导航 | `focused.focusSearch(direction)` → `FocusFinder` 在整棵树里找候选；首排上方最近的就是浮层背后那个看不见的页签，焦点被它吃掉 |
| 之后按 OK | 触发页签的 `onClick`，而 `restoreHomeFocus()` 因浮层可见直接 return |

修复（三层焦点栅栏）：

- 主页 / 全部应用 / 菜单三层，任一时刻只有当前层 `FOCUS_AFTER_DESCENDANTS`，其余层 `FOCUS_BLOCK_DESCENDANTS`（`MainActivity.applyFocusFences()`）。
- `dispatchKeyEvent`：按下时若焦点不在当前层立即拉回（`isFocusLost()` / `recoverFocus()`）；**只有网格层**未被消费的方向键直接吞掉。菜单层不能吞——菜单项之间的上下移动正是靠 `ViewRootImpl` 的兜底导航完成的。
- 菜单遮罩的点击改走 `MainActivity.closeMenu()`，否则栅栏会停在「全屏蔽」状态。
- 菜单打开时先放开本层栅栏再绑定（`ActionMenu.show()` 里 `setFocusLayer(true)` 早于 `bind()`），否则菜单项的 `requestFocus()` 会被静默拒绝。
- `onWindowFocusChanged` / `onResume` 回到前台时同样按层校正一次。

验证方法：`adb shell dumpsys activity top`，看视图私有标志位里的 `F`（当前焦点）。

## 3. 聚焦缩放被裁剪

这套 KitKat 固件的父容器裁剪不可靠（`clipChildren` / `clipToPadding` 都别指望），任何缩放动画都要预留边界——卡片上下各留 16dp。

# 简洁桌面 cleanhome

当贝 H1 电视盒子（Hi3798MV310 / Android 4.4.2 / API 19）的自建桌面，Apple TV（tvOS）风格，遥控器全可达。

仓库里还有几个配套脚本：去开机广告（`pm block`，只屏蔽两个开机广告包），以及修复这套 ROM「主页键内存清理」导致的黑屏。

当前版本 **1.2**（`versionCode 4`），最低 Android 4.4。

## 目录结构

| 路径 | 作用 |
|---|---|
| `app/` | 桌面源码，包名 `com.h1home`；无 Gradle，`aapt2` + `javac` + `d8` + `apksigner` |
| `app/build.sh` | 一键构建，产物 `app/build/cleanhome-<版本>.apk`（不入库） |
| `app/tools/fix_class_jdk.py` | 改掉新版 JDK 生成的 `MethodParameters` 属性（d8 解析空参数名会崩） |
| `scripts/` | 盒子侧脚本：`protect-home.sh`（主页键黑屏保护）、`blocklist.txt`（开机广告 `pm block` 清单）、`restore.sh`（解除屏蔽） |
| `docs/` | 文档：[修复记录](docs/troubleshooting.md) |

## 功能

- 顶部导航（主页 / 应用 / 设置），右上角时钟、日期、网络状态。
- 「常用应用」4 张大卡片：按应用主色渐变，聚焦放大；背景氛围光随选中应用的主色平滑过渡。
- 「更多应用」7 个图标 + 「全部应用」入口。
- 「全部应用」图标网格：无边框风格，选中项发亮 + 柔光 + 放大，未选中略暗。
- 遥控器全可达、窗口常亮；应用列表与图标在后台线程加载，首帧不等图标。

布局可自定义，**长按 OK 或按遥控器菜单键**出菜单：

| 位置 | 菜单项 |
|---|---|
| 常用应用大卡片 | 打开 / 左移一位 / 右移一位 / 移出主屏卡片 / 应用信息 / 卸载 |
| 更多应用小图标 | 打开 / 加入主屏卡片（满 4 个时禁用）/ 置顶 / 上移 / 下移 / 应用信息 / 卸载 |
| 全部应用网格 | 同上（主屏卡片项显示左移、右移、移出） |

- 两个入口（主页「全部应用」磁贴、顶栏「应用」页签）进的是同一页；网格用 `INVISIBLE` 常驻预布局，任一入口打开即带选中框。
- 主屏卡片固定 4 格：换应用先「移出」再「加入」；顺序即主屏顺序，重启后保留。
- 其他应用共用一个全局顺序，更多应用行与全部应用网格都按它显示；上移 / 下移跳过主屏卡片。
- 菜单内的移动类操作执行后菜单保持打开并停在同一项，可连按快速挪位。
- 卸载走系统卸载器；系统应用会被系统拒绝，属预期。
- 布局偏好存于 `/data/data/com.h1home/shared_prefs/home.xml`；`adb shell pm clear com.h1home` 恢复默认布局。

## 构建

依赖：JDK 17+、Python 3、Android SDK（build-tools 较新版本 + 平台 android-19 或更高）。

```bash
cd app
./build.sh
# 产物：app/build/cleanhome-1.2.apk
```

`build.sh` 自动探测 SDK（`$ANDROID_SDK` → `~/android-sdk` → `~/.local/share/android-sdk` → `~/Android/Sdk`），build-tools 取最高版本，平台取最低版本。实测环境：JDK 17、build-tools 36.0.0、android-19。

签名密钥默认读 `~/.android-keys/h1home.jks`（别名 `h1home`）和口令文件 `~/.android-keys/h1home.pass`，可用 `CLEANHOME_KEYSTORE` / `CLEANHOME_KEYPASS_FILE` / `CLEANHOME_KEY_ALIAS` 覆盖。**密钥不入库**，自己生成：

```bash
keytool -genkeypair -keystore ~/.android-keys/h1home.jks -alias h1home \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=H1 Home, OU=Local, O=Local, C=CN" -storepass '你的口令' -keypass '你的口令'
printf '%s' '你的口令' > ~/.android-keys/h1home.pass
```

## 安装

```bash
TV=<盒子IP>:5555
adb connect "$TV"
adb -s "$TV" install app/build/cleanhome-1.2.apk
```

然后在电视上：**设置（AOSP，不是当贝设置）→ 设备 → 主屏幕 → 简洁桌面**。

必须走这个入口：这套 ROM 的 `ResolverActivity` 只把包名含 `leradlauncher` 的桌面放进 HOME 选择列表，第三方桌面无法通过 HOME 弹窗选中；AOSP 设置里的「主屏幕」会写 `PreferredActivity`（`mAlways=true`），之后 HOME 直接进本桌面。

确认：

```bash
adb -s "$TV" shell dumpsys package preferred-activities | grep -B2 -A6 'category.HOME'
# 应看到 com.h1home/.MainActivity mMatch=0x100000 mAlways=true
```

## 兼容性

- `minSdkVersion=19`：Android 4.4 起可装，4.3 及以下不行。
- `targetSdkVersion=19`，仅 v1（JAR）签名：老设备能装；5.0 以上也能装，但只在 4.4.2 上实测过。
- 只用到 API 19 及以前的类和方法：用 android-19 的 `android.jar` 编译零错误，已发布 APK 的 dex 引用集合与 android-19 编译结果完全一致（765 条，差异 0）。
- 主页键保护名单、默认桌面的设置路径是这套当贝固件特有的，换别的设备不适用。

## 修复记录

三个已修问题的根因、修复与验证方法见 [docs/troubleshooting.md](docs/troubleshooting.md)：

- **主页键黑屏**：ROM 在 HOME 键后 `forceStopPackage` 掉桌面进程；把 `com.h1home` 写进 `/data/dblist/DBProcessKillList` 即可跳过。
- **边缘丢焦点**：浮层背后看不见的页签抢走焦点；用三层焦点栅栏隔离（主页 / 全部应用 / 菜单）。
- **聚焦缩放被裁剪**：这套固件的父容器裁剪不可靠，缩放动画要预留边界。

## 去广告

`blocklist.txt` 只屏蔽两个开机广告包（`pm block`，不卸载，电视设置里仍可见）：

- `com.dangbei.bootadmanager`（BootAdManager，开机广告下载与管理）
- `com.dangbei.bootadplayer`（开机广告播放）

当贝市场、当贝播放器、当贝屏保、语音助手、HDMI/CEC 等属于功能组件，不屏蔽。解除：

```bash
TV_HOST=<盒子IP>:5555 ./scripts/restore.sh
```

## 恢复

```bash
TV=<盒子IP>:5555

# 1) 去掉主页键保护
adb -s "$TV" shell "rm -f /data/dblist/DBProcessKillList"

# 2) 默认桌面切回当贝：电视上 设置（AOSP）→ 设备 → 主屏幕 → 当贝OS

# 3) 卸载自建桌面
adb -s "$TV" uninstall com.h1home

# 4) 解除去广告屏蔽（可选）
TV_HOST="$TV" ./scripts/restore.sh
```

## 许可证

[MITNC-1.0](LICENSE)（MIT + 禁止 Anthropic 使用，详见 https://github.com/the-shop/mitnc）

## Star History

<a href="https://www.star-history.com/?repos=daloyanf%2Fh1-tv&type=date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=daloyanf/h1-tv&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=daloyanf/h1-tv&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=daloyanf/h1-tv&type=date" />
  </picture>
</a>

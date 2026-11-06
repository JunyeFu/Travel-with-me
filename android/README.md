# 随行手账 Android 开发版

单模块 Kotlin / Jetpack Compose 应用，最低 Android 8（API 26）。北京四日行程来自当前 Web 的工作区导出。行程保存在应用私有目录，工具页可通过系统文件选择器导入或导出工作区 JSON。替换前可预览，有一次恢复点。

## 本地运行

在仓库根目录运行本项目已有的 Node 服务。本开发版通过 ADB 连接本机 BFF，地图瓦片、POI、交通与 AI 提取均使用这条连接。后端使用本机已有服务配置。

```powershell
$env:PORT = '8193'
npm start
```

在另一窗口连接已启用 USB 调试的手机或启动模拟器，进入 Android 工程。Windows 使用 JDK 17 或 21、Android SDK 35。ANDROID_HOME 应指向实际 SDK 安装目录。

```powershell
cd android
.\gradlew.bat assembleDebug
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
& $adb devices
& $adb reverse tcp:8193 tcp:8193
& $adb install -r build/outputs/apk/debug/TravelJournal-debug.apk
& $adb shell am start -n me.travel.journal/.MainActivity
```

多台设备时在 ADB 命令中加 `-s 设备序列号`。断开电脑后仍可处理本地行程、生成分享图和备份文件。地图底图使用高德瓦片，osmdroid 绘制原生地图与路线，导航交给外部应用；AI 与地图服务密钥留在服务端。

## 已检查的流程

2026-11-06 的十六项修复与本地验证见 [修复记录](../docs/engineering/interview-repair-2026-11-06.md)。34 项原生专项可用 [qa 回归入口](qa/README.md)复跑；源码合并不会自动更新历史开发版安装包。

Pixel 9 模拟器（Android 15）上安装 Debug APK，编辑并重启恢复、查看当天道路、查询时间评估、导入三城 Web 样本、匹配并确认断桥残雪地址、生成并保存 PNG、导出 JSON、恢复上次工作区、从实际 AI 服务提取并确认两天三地点。Android 导出的北京行程通过 Web 的文件导入、预览和替换，并显示修改后的评估。杭州、成都、苏州三条样本逐条修改时段后，强制停止并重新启动应用，三处修改均保留。已打开 Android 系统分享面板并核对随行手账 JSON 文件名；接收方取决于设备上安装的应用。外部地图入口已实现，真实导航行程尚未验证。实体手机签收和发行签名待办。

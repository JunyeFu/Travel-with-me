# 随行手账 · Android 比赛最终版

版本日期为 2026-11-29。封存的是已在 vivo 安装并验证过的原 APK。

| 项目 | 信息 |
| --- | --- |
| 安装文件 | TravelJournal-debug.apk |
| 包名与内部版本 | me.travel.journal · 0.1（versionCode 1） |
| 运行环境 | Android 8 或更新系统（最低 API 26） |
| 版本类型 | Debug 签名的比赛最终版 |
| APK SHA-256 | 6743b9b050bd25f52fcb045984cd9ddf6d5cd52481269036fabc674cc33a7ce7 |
| Android SDK 绑定 SHA-1 | DC:0D:5B:5E:38:38:29:85:52:FE:66:D2:3E:00:62:5D:CA:E1:C0:E8 |
| 固定源码 | [同一提交](https://github.com/JunyeFu/Travel-with-me/tree/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01) |
| 下载及版本记录 | [GitHub 发布页](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-competition-20261129-6743b9b0) |

## 安装与演示

1. 解压后用 PowerShell 运行 `Get-FileHash ./TravelJournal-debug.apk -Algorithm SHA256`，与上表 APK SHA-256 比对。此目录的 SHA256SUMS.txt 仅用于原发布页提供的三份归档。
2. 使用 Android 系统安装器打开 APK，或在已授权 ADB 的设备运行 `adb install -r TravelJournal-debug.apk`。若设备已有不同签名的同包名版本，优先使用独立设备，或在迁移前先做本地行程备份。
3. 打开示例行程。离线先演示编辑、重启恢复和长图分享取消。在线演示在「探索 → 助手设置 → 模型与地图服务」填写自备的高德 Android SDK Key、高德 Web 服务 Key 和 DeepSeek Key。Android SDK 按上表包名和签名绑定；打开地图后按应用提示选择授权。外跳导航需设备安装高德 App。
4. 需要重新构建时，领取发布页的 Source code，从固定提交按 [Android 构建说明](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/android/README.md) 使用 JDK 17、SDK 35 和 Gradle Wrapper。重新构建的 Debug 签名取决于本机环境。

## 验收证据

- vivo Android 14 已安装同包，确认高德底图、Day 1 与 Day 2 道路实线和方向箭头、「全部」清除当前日路线。[真机记录](https://github.com/JunyeFu/Travel-with-me/commit/606bf43218b1b2dbd863a73a61872a14d615b85b)
- Android 15 同包验证断网编辑、冷启动恢复、生成长图、系统分享取消并返回预览，以及探索工作目标与附件回程。[同包记录](https://github.com/JunyeFu/Travel-with-me/commit/1664a1bd6bca019f851d3114cca843738db55552)
- Figma Present 已点测北京选日应用和取消、杭州 Day 2、全局任务及附件逐层返回。[原型记录](https://github.com/JunyeFu/Travel-with-me/commit/3fdf2ea65bc9d541abd8a08cfda1cfbae24ec74f)
- 逐控件和同状态视觉对照按比赛范围收口保留在 [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)。比赛平台提交回执独立留档。

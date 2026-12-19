# 随行手账 Android

[比赛最终版 `6743b9b0`](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-competition-20261129-6743b9b0)沿用已验证的 Debug 安装件，源码固定为 [`01b5aa24`](https://github.com/JunyeFu/Travel-with-me/tree/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01)。[安装、哈希与验收](../docs/operations/android-competition-final.md)

暖色原生 Android 采用 Kotlin / Jetpack Compose，最低 Android 8（API 26）。本地可编辑、导入、备份与导出。在线功能由应用内设置中的用户凭据驱动。已验与待验按原卡记录。

[协作开工](../COLLABORATION.md) · [31 张卡](../docs/development/android-warm/README.md) · [设计图集](../output/安卓前端/README.md) · [回归说明](qa/README.md)

## 从源码构建和安装

使用 JDK 17（本次验证版本）、Android SDK 35 和 Platform Tools。连接已授权 USB 调试的设备。以下从仓库根目录运行。

```powershell
$env:ANDROID_HOME = 'C:\你的Android SDK目录'
cd android
.\gradlew.bat assembleDebug
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
& $adb devices
& $adb -s '你的测试设备序列号' install -r build/outputs/apk/debug/TravelJournal-debug.apk
& $adb -s '你的测试设备序列号' shell am start -n me.travel.journal/.MainActivity
```

验收设备上的旧 APK 如果签名不同，先保留原数据并选用干净的测试设备或用户环境。最终联验请安装集成负责人提供的同一 APK。

## 在线功能与回执

首次开机可编辑示例行程、切日期、检查详情和返回。测试在线功能时，在「探索 → 助手设置 → 模型与地图服务」分别配置 DeepSeek、高德 Web 服务与高德 Android SDK。Android SDK Key 对应包名 `me.travel.journal` 和当前 APK 签名，Web 服务 Key 需开通对应的服务。地图加载时按应用提示确认隐私条款。外部导航用例另需安装支持的高德 App。历史 Web／BFF 接线与手机独立运行的最终确认见 W-Q03。

在「绑定信息与地图验证」可手动验证 Android SDK Key，再单独打开地图检查显示。鉴权使用高德 Android SDK 的固定公开地名查询，流程先确认隐私说明，不读取行程或当前位置。SDK Key 更换后按提示重启。高德 Web 服务仍使用独立的「测试高德 Web 服务」入口。

源码每日验证和发布前验收分别记录。模拟器回归用合成数据。真机报告按协作说明提交，涉及实际分享或导航时分别记录已打开的面板、查询或路线和回到原页面的实际结果。

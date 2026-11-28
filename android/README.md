# 随行手账 Android 开发版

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

地点搜索与道路估时使用高德 Web 服务 Key，「探索」中的对话使用 DeepSeek Key 和配置的模型。两项服务由手机联网直接调用。内嵌地图使用 Android SDK Key，高德 App 导航由手机上安装的高德 App 接收。

源码每日验证和发布前验收分别记录。模拟器回归用合成数据。真机报告按协作说明提交，涉及实际分享或导航时分别记录已打开的面板、查询或路线和回到原页面的实际结果。

[`1ce4d4c5` 调试包的 vivo 验收](../docs/development/android-warm/evidence/q03-native-without-bff/README.md)记录了断网编辑、重启、长图预览，以及手机联网后的高德搜索、道路估时和实际探索回合。最终签名候选的验收进度见 [#42](https://github.com/JunyeFu/Travel-with-me/issues/42)。

## 导出与恢复行程

- 「行程设置 → 分享行程 → 长图」生成 PNG，供查看、保存和分享。选择「JSON · 全部行程」可导出供重新导入的行程、地点与日计划。
- 「行程库 → 设置 → 导入文本或文件」可选择 JSON，也可进入「完整备份与恢复」。完整备份 ZIP 还包含封面等引用图片和自定义详情。恢复前先核对预览，再确认替换本机行程。
- 服务凭据、个人资料、会话和本机设置留在当前设备。换机后在「模型与地图服务」重新填写所需 Key。

## 长图导出的地区底图

构建可提供一个 OSM 地区底图包。从 `android` 目录运行 `./gradlew assembleDebug -PexportMapAssets=/path/to/assets`，指定存放 `export-basemap-osm.dat` 的目录。未指定目录的构建使用地点示意。地区包交付记录应给出来源、版本、覆盖范围和对应的发行条件。

从仓库根目录用同一地区的 PBF 与 Geofabrik `.poly` 生成包。`--bounds` 按 WGS84 的西、南、东、北排列。生成器核对整个矩形的覆盖，并输出源文件和产物的 SHA-256。

```powershell
uv run --no-project --python 3.13 --with osmium==4.3.2 --with shapely==2.1.2 python scripts/build-export-basemap.py region.osm.pbf region.poly android/build/export-map --bounds 116.31 39.80 116.755 40.03
```

底图按本次导出的活动动态取景，显示 OpenStreetMap 署名和行程地点。覆盖不足或坐标来源不明时沿用地点示意。地图上的连线是行程顺序示意。随发行包提供衍生数据或相应转换资料的要求见 [ODbL](https://opendatacommons.org/licenses/odbl/1-0/)。

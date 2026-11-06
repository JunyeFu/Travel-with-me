# Android 原生修复回归

本入口复跑 2026-11-06 的 34 项原生断言：11 组 Web / Native 时间计算对照、攻略事实与日期边界、坐标、道路完整性、空工作区、实体引用、长图性能与内容选项。不依赖真实 AI 或地图供应商，也不安装新的测试依赖。

要求：Node.js、JDK 17/21、已配置的 Android SDK 35，以及一台明确指定的测试设备。以下以 PowerShell 为例；`$serial` 必须填写你准备测试的设备，测试使用应用私有目录中的合成数据。

在仓库根目录生成来自实际 Web 计算函数的固定样例：

```powershell
node android/qa/day-cases.mjs
cd android
.\gradlew.bat -I qa/verify.init.gradle assembleDebug assembleDebugAndroidTest
```

已缓存依赖时可以添加 `--offline`。init 脚本仅为这次构建指定测试源码和 runner，不改应用的正式构建配置。

```powershell
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
& $adb devices
$serial = 'YOUR_TEST_DEVICE_SERIAL'
& $adb -s $serial install -r build/outputs/apk/debug/TravelJournal-debug.apk
& $adb -s $serial install -r build/outputs/apk/androidTest/debug/TravelJournal-debug-androidTest.apk
& $adb -s $serial shell run-as me.travel.journal mkdir -p files
& $adb -s $serial push qa/day-cases.json /data/local/tmp/travel-day-cases.json
& $adb -s $serial shell run-as me.travel.journal cp /data/local/tmp/travel-day-cases.json files/day-cases.json
& $adb -s $serial shell am instrument -w me.travel.journal.test/me.travel.journal.repairs.ProbeInstrumentation
```

成功必须同时包含 `INSTRUMENTATION_CODE: 0` 和本次 `INSTRUMENTATION_RESULT: results=`，并且 34 条记录的 `passed` 全为 true。运行失败时不要读取上一次结果冒充本次通过。

```powershell
& $adb -s $serial exec-out run-as me.travel.journal cat files/native-results.json
```

长图计时刻意直接在主线程调用生成函数，便于对照原来的慢路径；应用实际预览在后台生成。1 秒阈值用于该组回归样例，不是生产 p95。界面流程另见 [修复与验证记录](../../docs/engineering/interview-repair-2026-11-06.md)；本入口不等于完整界面或 LIVE 验收。

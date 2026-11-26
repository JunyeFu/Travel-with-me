# Android 原生修复回归

默认入口聚合既有34项断言与当前暖色版专项。原34项覆盖Web / Native时间计算、攻略事实、坐标、道路完整性、空工作区、实体引用和长图；新增专项覆盖实际存储/共享操作及供应商合成协议。均不调用真实收费供应商。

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

成功必须同时包含 `INSTRUMENTATION_CODE: 0` 和本次 `INSTRUMENTATION_RESULT: results=`，并且本次全部记录的 `passed` 全为 true。仅有CODE 0但显示Process crashed不算通过；运行失败时不要读取上一次结果冒充本次通过。

原生UI树中，底栏Tab用`selected=true`判读；日期FilterChip用`checked=true`判读，文字出现本身不代表选中。

```powershell
& $adb -s $serial exec-out run-as me.travel.journal cat files/native-results.json
```

长图计时刻意直接在主线程调用生成函数，便于对照原来的慢路径；应用实际预览在后台生成。1 秒阈值用于该组回归样例，不是生产 p95。界面流程另见 [修复与验证记录](../../docs/engineering/interview-repair-2026-11-06.md)；本入口不等于完整界面或 LIVE 验收。

## 暖色专项与进程重开

已观测到单个loopback夹具异常可终止整个Android测试进程，因而支持固定专项隔离执行：`-e phase workspace`、`preferences`、`credentials`、`credential-sdk`、`deepseek`、`amap`、`navigation`，加在上述`am instrument -w`之后。每次只认当次results及退出码，不把某组通过扩成全组通过。

`legacy`只执行原34项，包含F14三种文本量和三种长图选项；M02修改渲染后用它复核原契约，无需重复未变供应商组。新增模块单独运行`root-navigation`、`conversation`、`conversation-reopen`、`artifact`、`artifact-album`、`assessment`；其中`artifact-album`会在模拟器相册实际创建一张合成PNG，应只在明确的验收阶段执行。

`credentials`后另起进程运行`-e phase credentials-reopen`，验证并清空该组的合成凭据库。默认全组中的旧WarmChecks另会准备偏好/凭据重开检查，随后运行`-e phase preferences-reopen`以验证并恢复原正式偏好；即使后续其他组失败，也应在已完成准备后执行这个收尾。独立`preferences`使用独立DataStore，不需要这个旧重开阶段。

有授权的调试设备可在首次打开前预配服务。从仓库根目录运行 `python android/qa/service-setup.py`，只核对本机凭据是否齐备。DeepSeek 取本机 `DEEPSEEK_API_KEY`，高德 Web 取 Web 项目的 `AMAP_WEB_SERVICE_KEY`，Android 地图另取 `AMAP_ANDROID_SDK_KEY`。完成上方测试 APK 构建后，运行 `python android/qa/service-setup.py --adb $adb --serial $serial --install` 安装并预配。真机已有当次主包时省略 `--install`。只有明确要先写部分凭据时使用 `--available-only`。脚本经设备私有管道写入系统加密存储，保留已有模型选择，只回显各项保存回读状态。

Windows 下从仓库根目录运行 `.\android\qa\set-amap-android-sdk-key.ps1`，在隐藏输入提示中粘贴 Android SDK Key。脚本写入当前 Windows 用户的环境变量，预配置脚本可以直接读取已保存的值。

新模块固定入口还有`dayplan-draft`、`media`/`media-reopen`/`media-pinch`、`itinerary`/`itinerary-ui`/`itinerary-large-ui`/`itinerary-scroll-ui`、`library`、`agent`/`agent-capability`、`explore`、`map`/`map-reopen`、`dayroute`、`dayjourney`/`dayjourney-reopen`、`settings`/`settings-ui`/`settings-reopen`。带reopen的入口须紧接对应本轮准备阶段实际结束测试进程后执行。UI阶段按各卡指定字号执行；settings安全页不截图或转储凭据。所有模块取当次结果，不计入旧聚合。

`media-invalidation`/`media-invalidation-reopen`检查媒体关闭、实际清理失败及整库替换前的持久失效，后者也必须结束进程后执行；这两组与图像/裁切阶段分开取本次结果。

`dayplan-closure`仅执行B03新增7项，使用受控响应，不重跑原`dayplan-draft`。先核Native结果；当前事实保存失败时保留原始负例并交B03负责人，修后再进行原根五页UI。

`dayplan-live`单独执行获授权的B03高德Web步行验收。测试从目标App私有的`files/qa-dayplan-live/web-key.pipe`读取一行，仅接受宿主通过`run-as`写入的本次凭据。请先建立权限为0600的命名管道，再启动Instrumentation并通过标准输入送入凭据，避免把Key放进命令和文件。最多顺序调用两段，首个失败即停，脱敏结果写入`files/qa-dayplan-live/results.json`。

`deepseek-live`单独执行获授权的V02原生工具往返和接收中取消。私有入口为目标App的`cache/v02-live-input`。以0600命名管道从本机配置经标准输入提供，写入端关闭后QA读到EOF并移除管道。它使用独立的加密凭据库，结束时清除测试凭据。脱敏结果写入`files/qa-deepseek-live-results.json`，每轮执行一次。

`library-live`单独执行获授权的B02攻略提取及单个高德POI验收。通过`-e model`提供模型ID，并依次把本机DeepSeek与Web高德凭据送入目标App的`files/qa-library-live/deepseek-key.pipe`、`web-key.pipe`。两个入口均为0600命名管道。使用隔离草稿和加密凭据库，首个验收失败即停。脱敏结果写入`files/qa-library-live/results.json`。

`library-live-poi`用于续验已有的B02真实隔离草稿。通过`-e runId`指定初次运行的私有目录ID，仅向上述高德Web管道送入凭据。验证原草稿恢复后才查候选和所选地点详情。结果写入`files/qa-library-live/poi-results.json`，初次结果保留。

`library-import-recovery` 使用隔离安装 `me.travel.journal.ui94qa`。构建时同时加载 `-I qa/verify.init.gradle -I qa/library-recovery.init.gradle`，执行 `assembleDebug assembleDebugAndroidTest`，安装 `build/library-recovery/outputs/apk` 下的两个包。在对应测试包执行 `-e phase library-import-recovery`。它在真实界面点测满额管理、模型与凭据恢复、受控提取失败或取消、草稿保留和显式替换。结果与合成数据实拍写入 `files/qa-library-import-recovery`。凭据编辑页只检查可达性和实际回程。

`capability-parity`检查F01–F30手动入口与注册工具的同权操作；`capability-parity-sdk-root`单独运行真实地图View/Root接线，须先隔离设备网络，结束测试进程后恢复原网络设置。后者不验证真实Key、地图加载或LIVE导航。

`library-ui-seed`只检查实际行程库公开提取与未采用草稿保存。它使用受控传输，正式Core和App凭据不变，返回后Activity会结束；不代表真实供应商提取或后续UI交接通过，也不加入普通`explore`组。

草稿封面完整验收使用`media-draft-ui`：同一次Instrumentation内准备实际未采用草稿、系统选图取消、重新选图、预览和应用返回，再结束测试。

`root-library-ui`在同一次Instrumentation内检查行程库交接、历史选会话、真实聊天/照片取消及返回原草稿；`root-replacement-ui`检查实际App恢复取消、失败和IO期间旋转。后者仅用于本任务合成工作区，会保留受影响原文件并更换正式根测试数据，结束后按本次证据恢复验收前上下文。

## 完整备份的另一安装验收

`-e phase backup`使用隔离合成目录；`backup-crash-stage`在核心已写、扩展未写时暂停，必须确认本次`crash.json`与`paused.json`的root相同、phase为`after-core-before-presentation`，再结束该测试进程并运行`backup-crash-reopen`。暂停阶段不会返回PASS。这些检查不替代正式filesDir的Application启动gate与SAF页面流程。

真正另一安装使用同源码、同依赖缓存的独立包；先确认`pm list packages me.travel.journal.backupqa`为空，再执行：

```powershell
.\gradlew.bat -I qa/clean-install.init.gradle assembleDebug --offline
& $adb -s $serial install build/backupqa/outputs/apk/debug/TravelJournal-debug.apk
& $adb -s $serial shell am start -n me.travel.journal.backupqa/me.travel.journal.MainActivity
```

它不改正式包名，输出在`build/backupqa`以避免覆盖交付APK。通过真实文件选择器预览、取消、确认恢复、保存和发起分享；仅记录分享已拉起。`backup-root-fixtures.py OLD_POINT_ZIP INCOMING_CORE OUTPUT_DIR`准备新核心＋旧扩展/资产/恢复点的合成半写态，用于该QA包正式根的自动恢复与失败重试；不复制其他包的预览ID、`.bak`或`.new`。`emulator-ui.py SERIAL dump|tap [EXACT_LABEL]`读取真实可访问树，并且只点击唯一启用控件。

冷启动先用`am start -W`等待Activity启动；若UI dump报`null root`，立即停止后续点击和XML读取。本次实际成功生成的新树才可作为证据，不能沿用设备上旧的同名XML。`pidof`退出1且输出为空表示目标进程已停止，网络恢复收尾应接受该状态。

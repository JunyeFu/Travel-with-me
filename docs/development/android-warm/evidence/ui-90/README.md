# #90 同一 APK 的阶段复验

[验收卡 #90](https://github.com/JunyeFu/Travel-with-me/issues/90) · [修前画面库](https://github.com/JunyeFu/Travel-with-me/blob/5d35a50a41867d47ed4c13aaf9d5cc9b499f3dab/docs/development/android-warm/defects/evidence/ui-61-pre/README.md) · [批准设计和 Figma 演示回执](https://github.com/JunyeFu/Travel-with-me/blob/38acbd842b5f6e8568273ead94d95bc32cb08409/docs/development/android-warm/figma-62-coverage.json) · [逐项对照](coverage.json)

地图返修已另外合成到当前主线基线，并在隔离包完成模拟器回归。标准与隔离 APK 的校验、D39 修后对照及真实高德待验项见[合成候选回执](map-integration-candidate/README.md)。下方矩阵继续对应原标准 APK。

候选 `caf893b` 完成 NAV-16 和 D52。同日补齐后才允许准备，窄屏验证过期队列。vivo 实测高德预填、原队列返回、显式推进和地图镜头。 [修前修后实拍与原生回执](nav16-current/README.md)

候选 `e085bbf` 已通过 vivo 核心 JSON 和完整 ZIP 真机确认与取消、两类恢复点、200% 字号行程库与探索来源。实际中断恢复的进程后也重新读回原核心和扩展。 [真机实拍与各入口回执](nav24-live-sources/README.md)

候选 `e085bbf` 已复验完整 ZIP 恢复。常规和 200% 字号均只有一条恢复结果，可查看恢复点并返回，失败提示仍可达。[修前／修后实拍和回执](restore-result-current/README.md)

文件回调复验已在合成候选完成修前和修后对照。完整 ZIP 与根导航的核心 JSON 按请求接收一次结果，原文件身份、明确确认和正常重选均有设备证据。 [NAV-24 回调复验](picker-replay/README.md)

合成候选 `3f4dc0d` 的标准 APK 已在 API 26–30 经桌面图标冷启动并进入行程，Android 11 复验圆角方形遮罩。五个系统均完成长图相册写入及字节读回，并比较了 API 28 与 29 的权限分界。 [旧系统同候选回执](legacy-current/README.md)

同一标准 APK 的 NAV-01–12 在常规及大字档 24/24 通过，包含 Day、非默认地图地点、探索滚动和草稿。常规档行程库满库仍可一屏显示，另用同宽短屏补测三个滚动往返并全部通过。 [四根回程回执](root-retention/README.md)

同一标准 APK 的 NAV-17 已复验跨年写入、按日隔离、象牙白日历、大字闰日取消和留存旧值。本地选点与缺高德配置回程保留草稿。停留跨午夜及预约回程通过，配对原生检查 80/80。 [当天安排回执](dayplan-current/README.md)

标准候选 `fdb8af7` 修复实际高德候选需要滚到底再次点击的问题。vivo 双档从当天设置实际搜索并点选，核对独立起终点和取消逐层回程。49 项配对检查通过。 [线上选点修前／修后](day-plan-live/README.md)

同一候选完成 NAV-17 的过期交通。双档定位到同一受影响路段，真实高德新估时先停在草稿，确认之后原 Day 3 结果立即更新。 [估时与原结果回程](traffic-live/README.md)

标准候选 `d442b64` 修复了草稿地点搜索取消后列表跳顶。360dp／100% 与 320dp／200% 各两轮返回均保留活动和滚动位置，同修后候选通过时间线旋转、长会话前后台及系统相册取消。 [多层回程和修前／修后回执](layer-current/README.md)

标准候选 `f2a4718` 在 Android 15 的同一任务换进程后恢复草稿地点搜索。两档字号均保留所选活动和搜索词，取消后列表位置一致。同一 APK 通过时间线后插和探索附件草稿回归。 [后台进程回收回执](process-current/README.md)

标准候选 `d34f180` 修复已有行程更名页第二次系统返回退出应用的问题。地图、行程、时间评估及行程库两档共 8 次验收通过，均回到原调用者。vivo 已复验地图齿轮入口的两次边缘返回。 [双档更名返回](name-back-current/README.md) · [vivo 回执](service-current/vivo-edge/observations.json)

标准候选 `9d4abe3` 恢复第一条自定义信息从内联字段进入独立编辑，以及取消回内联的路径。两档点测区分第一条内联入口和第二条直接入口。 [自定义信息回执](custom-detail-current/README.md)

标准候选 `cb0416b` 补齐搜索命中行的「更多」，并恢复原查询、键盘和阅读位置。R08 修前结果卡上移 190px，修后 R08 和 C07 两档均为 0px。 [会话历史回执](history-current/README.md)

标准候选 `dac5cb1` 将背包移入地图左下角，导航卡回到底栏上方。vivo 实机核对高德署名、计数、选点与镜头回程，Android 15 在 320dp／200% 核对完整的服务配置入口及两种日程返回。 [Figma、修前／修后实拍及回执](backpack-overlay/README.md)

同一候选双档验证 SDK 包名与指纹复制粘贴、缺凭据返回及缺模型引导。vivo 通过 DeepSeek 实际响应和高德 Web 地点联想。 [NAV-22 修前／修后及真机回执](service-current/README.md)

候选 `95f8532` 通过 NAV-22、23、26。本轮复验双档设置、长会话历史滚动、真实键盘／系统选择器和深层回程。NAV-19 文件链路复验通过，带真实底图的 PNG 保持开放。 [本轮验收](final-four/README.md)

## 候选与证据口径

- 标准 Debug，包名 `me.travel.journal`，SHA-256 `d47b726c661025d3ce86b5457b89422c5d6164a74c0c5b6acccc2da499e72d86`。构建提交 `df04dfedbde1e3e5dc1f3977bc3cc38c0e7ee7de` 与合并基线 `3b4faa515f63ab0ebd6abc34d81df5011a1718dd` 的 `android/` 树一致。Android 15、11 安装件 SHA-256 与发布资产一致。 [发布资产](https://github.com/JunyeFu/Travel-with-me/releases/tag/android-brand-96-integrated)
- 运行原生用例使用配对的 `me.travel.journal.test`，测试 APK SHA-256 `7dbff6d24d3d8c34b837d40312dde5457b1823da981b272a12a8c56060f18dc8`。Android 15 Pixel 9a 在 420dpi、360dp／100% 运行本轮 13 组原生检查，369 项均通过。独立 Android 15 的文件确认批次另运行 70 项配对检查。 [原生测试回执](native/) · [独立 AVD 配对回执](file-apply/native-summary.json)
- 对照表保留 67 个设计状态、32 条 Compose 路由、6 项平台表面、26 条导航场景、53 个缺陷的原始 ID。现有修前截图、批准设计和阶段实测分别关联到对应行。未执行的分支标记为未验。原型点测证据链接固定到批准提交。
- 26 条导航均有设备回执。25 条在所列候选与条件下通过，NAV-19 的授权真实底图仍待验。整卡仍需在同一最终候选上复验。 [逐条覆盖](coverage.json)

## 从正常入口复验

| 范围 | 测试与结果 |
| --- | --- |
| NAV-01–12 | Android 11 常规档先验四根身份和底栏选中态。Android 15 标准 APK `3f4dc0d` 再验双档 24 次往返及常规短屏 3 次。保留原行程、日期、地图非默认点、非默认长会话、草稿和列表位置。真实高德镜头随 NAV-16、25 复验。 [初次回执](roots/matrix/root-pairs.json) · [双档及短屏回执](root-retention/README.md) |
| NAV-13、系统相册 | Android 15 模拟器，360dp／100%。从 Day 3 设置走实际系统选择器。相册取消回原设置。选带方向的合成图旋转、预览、重调与取消保留原封面。另一次确认新增一份资产，预览和保存 PNG 哈希一致，重启后仍为同一引用。 [系统相册](cover-return/01-system-picker.png) · [重调](cover-return/04-adjust-again.png) · [取消回程](cover-return/path.json) · [应用核对](cover-return/apply.json) |
| NAV-14、NAV-26 键盘支路 | Android 15 模拟器，360dp／100% 和 320dp／200%。两档各执行两轮，从已滚动的 Day 3 活动菜单进入后插搜索，真实输入并用系统返回收键盘。两轮分别用顶部、系统返回退出搜索，再取消添加。目标活动位置和工作区数据保持。运行于未配置高德 Web Key 的场景。 [已滚动位置](activity-append/01-scroll-anchor.png) · [输入及键盘](activity-append/04-filled-keyboard.png) · [回程](activity-append/06-restored-activity-list.png) · [常规回执](activity-append/path.json) · [大字回执](activity-append-narrow/path.json) · [大字回程](activity-append-narrow/06-restored-activity-list.png) |
| NAV-15 | Android 15 模拟器两档。行程和地图打开同一亮马河漫步。原批通过添加时两输入失焦提交、关闭重开、跨入口读回和活动图标取消/保存。`9d4abe3` 通过第一条字段进入独立编辑、取消回原内联、确认只写当前字段，以及第二条直接进入再退回只读的 6 例回归。两个来源各保持滚动或非默认地图地点。 [原添加路径](detail-return/path.json) · [双档修复回执](custom-detail-current/README.md) |
| NAV-16、D52 | Android 11 验过缺项、未安装高德回退及明确到达只推进一站。修前缺项仍突出显示准备队列，caf893b 已修复。另在 Android 15 从正常界面把同 Day 首段步行改为打车，旧队列保留进度并停止发起及推进。过期提示的补齐入口进入同 Day，逐层返回保留地图选点。明确重新准备才使用新方式和新进度。 [缺项与回退](map-route-return/path.json) · [过期队列回执](map-context/route-360.json) |
| NAV-17、D37／D38 | Android 15 模拟器，360dp／100% 和 320dp／200%。在行程库切换北京和杭州，核对跨年日期归属、Day 2 补齐设置入口、Day 3 过期中段、系统返回和确认回同一结果。旧数字仍隐藏。使用固定估时夹具。 [路径回执](assessment/paths.json) · [320dp 过期结果](assessment/320-04-stale.png) · [320dp 确认回程](assessment/320-07-save-back-to-result.png) |
| NAV-18 | Android 15 的 R08 360dp／100% 与 C07 320dp／200% 实点搜索结果的「更多」。两档依次取消重命名、删除确认和菜单，保留查询、结果位置和原键盘状态。常规档实输后缀从原光标续写。两档返回原会话的锚点位移均为 0px，草稿、会话文件和工作区数据保持。 [修前回执](history-current/before-360/observations.json) · [双档修复回执](history-current/README.md) |
| NAV-19 附件 | Android 15 模拟器。两个会话都验过附件取消、行程文本返回与追加、系统相册取消。R08 在 320dp／200%、C07 在 360dp／100% 进一步从实际 Photo Picker 选中同一合成图片，经裁剪确认使用，各生成一条结果。原工作目标、卡片、草稿与滚动锚点保持。 [取消和文本](attachment-returns/paths.json) · [两会话确认回执](attachment-photo-apply/paths.json) · [R08 照片结果](attachment-photo-apply/320-R08-03-photo-receipt.png) |
| NAV-19 D32 修复 | `91cd83b` 的源卡和预览均保存到相册，显式文件另存仍走系统文件选择器。Android 15、Android 8 和 vivo 验证保存、文件取消、系统权限拒绝或分享回程，源卡回执就地更新。 [修复回执](nav19-save-current/README.md) |
| NAV-19 系统面板中断 | `20ee388` 在实际系统文件选择器打开期间终止 App，确认写入一份同字节 PNG 并回同一文件卡，取消零写入并回原预览。vivo 的 C07 和 R08 均完成真实选图裁剪及原会话回程。 [修前与修后回执](nav19-process-current/README.md) |
| NAV-19 照片选择器中断 | `1f01bf7` 的 Android 15 和 vivo 回到原系统选择器。R08 选中后恢复同一裁剪草稿，明确使用才提交一条结果。两台设备的 C07 取消后均回原附件面板，零新增图片。 [修前与修后回执](nav19-photo-recovery/README.md) |
| NAV-19 长图、D32 | Android 15 模拟器，360dp／100% 和 320dp／200%。用普通入口生成 900×2080 的 Day 3 PNG，合成 R08 挂接同一文件。预览主保存写相册，源卡保存打开 DocumentsUI，取消零写入，确认后文件与相册副本和原 PNG 字节相同。预览与源卡分享实际打开和关闭系统面板，预览返回保留原卡位置及草稿。预览保存反馈未写回原文件卡，保存目的地分歧归 #35。窄屏下动作换行贴合及扩展名断行归 #22。进程中断、特殊回调、旧系统权限、实体设备和授权底图待验。 [实际出图](r08-artifact/generated-source.png) · [常规长图回执](r08-artifact/path.json) · [大字长图回执](r08-artifact/narrow.json) · [标记位置](r08-artifact/narrow-layout.json) |
| NAV-20 | Android 11 模拟器，360dp／100%，用普通界面生成示例草稿并输入攻略。缺模型进参数页，取消保留数据，保存模型后需主动再次提取。缺 Key 进入受保护的输入页，取消回原导入。进入旧草稿地点搜索试输及取消，预览逐层退回，保留旧稿、攻略、已选模型及工作区。Android 15 与 vivo 已补验真实请求、带实际封面的旧稿保留、明确创建、真实高德选点和探索采用回程。 [复验回执](nav20-live-adoption/README.md) [导入回执](import-return/path.json) · [缺模型](import-return/01-missing-model.png) · [缺 Key](import-return/03-missing-key-decision.png) · [旧稿预览](import-return/05-existing-draft-preview.png) |
| NAV-21 | Android 15 模拟器。360dp／100% 从满额进入管理，取消保留三条，设置入口确认只删目标并返回原设置，删至仅剩一条验证自动切换当前行程，删至零条后仍可进入空管理。320dp／200% 在真实界面从两条新建第三条，再验证满额、取消、仅删新建条目和容量恢复。 [常规回执](library-management/path.json) · [空库管理](library-management/09-empty-management-reopened.png) · [大字首屏](library-management-narrow/02-at-capacity.png) · [大字回执](library-management-narrow/path.json) |
| NAV-22、D25／D49／D53 | Android 11 专用 AVD，360dp／100%。四根各进设置子页并回原根。双方名称字段试输入、系统返回收键盘、子页取消和服务回程，原资料保持。SDK 绑定签名与 APK 相符，空 Key 地图验证回原绑定页。凭据窗口维持安全标志，合成输入切换显隐并取消，重开清空。地图的独立行程名称页第二次系统返回退到桌面，顶部箭头可回同一设置及点位。绑定信息缺复制，DeepSeek 缺 Key 的恢复动作到点测试之后才出现。 [设置回执](settings-return/path.json) · [更名系统返回](settings-return/name-back.json) · [绑定信息](settings-return/07-sdk-static-binding-identity.png) |
| NAV-23 | Android 11 模拟器，360dp／100%。活动菜单、会话历史搜索和行程库导入参数各开合两轮并逐层返回。长列表、草稿与输入区的折叠要另复验。 [活动](roots/matrix/06-activity-sheets-after-two-cycles.png) · [探索](roots/matrix/07-explore-multilevel-return.png) · [行程库](roots/matrix/08-library-multilevel-return.png) |
| NAV-24 文件选择与取消 | Android 15 真实 DocumentsUI。核心 JSON 和完整 ZIP 分别验证选择取消、坏文件、有效预览取消及返回原导入。核心、旧攻略和旧草稿及适用扩展保持。标准核心 v6 进入显式替换确认，Figma 未注明格式的样例进入编辑草稿。 [核心取消](system-file-returns/core-preview.json) · [ZIP 取消](system-file-returns/backup-preview.json) |
| NAV-24 确认及恢复点 | 独立 Android 15 标准 APK，360dp／100%。实际选 JSON 后旋转进入一份预览，再转回并确认。核心精确替换，保留同 ID 本机扩展和原恢复点。完整 ZIP 的同一预览跨旋转重建，确认后读回封面字节、自定义详情及替换前完整回滚点。从行程库实点恢复上次核心，取消留原导入，确认装回旧核心并保留独立的完整回滚点。正式结果经冷启动复验。文件重建、探索入口及 vivo 已有后续回执。 [后续复验](nav24-live-sources/README.md) [核心确认](file-apply/core-confirm.json) · [ZIP 确认](file-apply/backup-confirm.json) · [恢复出的详情](file-apply/10-installed-custom-detail.png) · [上次工作区](file-apply/core-recovery-point.json) |
| NAV-24 启动恢复 | 独立 Android 11 正常 APK 在构造损坏恢复点下持续锁定编辑，修好后重试能恢复。独立 Android 15 配对用例在核心已写而扩展仍旧时实际停止进程，新进程恢复旧核心、详情和封面，待处理标记清除。 [启动门禁](system-file-returns/startup-recovery.json) · [进程中断回执](file-apply/native-summary.json) |
| NAV-25、D05／D06／D07、D46 | Android 11 验过从非空北京切换到空杭州。Android 15 在 360dp／100% 和 320dp／200% 补两个非空行程。切换到杭州清掉北京旧点，点龙井茶园并往返详情保持原选。同行程底栏仍用地图独立日期和点位，行程页顶部地图按行程日期定位，同日保留活动。再切回北京无杭州旧点。vivo 补验真实底图、同坐标活动和跨行程。 [同坐标修后验收](shared-marker-current/README.md) · [空杭州回程](roots/after/03-bottom-map.png) · [常规回执](map-context/map-360.json) · [大字回执](map-context/map-320.json) |
| T05 地图入口 | 修前 T05 底栏把北京 Day 2 的选点重置为第一站。Kotlin 修后双档保留原日期和选点，跨行程同步目标。顶部地图及回程与底栏分开。Figma 同步顶部子地图及原评估回程，且保留底栏独立选点。 [修前与修后](assessment-map-current/README.md) · [修复卡 #111](https://github.com/JunyeFu/Travel-with-me/issues/111) |
| D39 | 320dp／200% 的杭州 Day 1。缺 SDK 提示在首屏被裁切，服务配置须在地图占位区域内滚动才能点到。实际从按钮进入 SDK Key，使用系统返回仍留在龙井茶园。 [首屏](map-context/320-service-01-no-key-first-viewport.png) · [滚动后](map-context/320-service-02-config-after-scrolling.png) · [回执](map-context/service-320.json) |
| D30、NAV-17 时间编辑支路 | Android 15 模拟器，320dp／200%。同一活动从 E04 编辑和 S05 停留各进入一次，均点选 23:00 至次日 00:30。核对预约关闭重开、取消保留草稿、底部按钮触区和父页确认后实际保存 90 分钟。 [两入口数据](activity-clock/paths.json) · [活动编辑](activity-clock/320-E04-interval.png) · [停留安排](activity-clock/320-S05-interval.png) |
| 启动和 Launcher | Android 11 模拟器启动视口为 1080×2280、440dpi，根导航测试为 990×2220、440dpi。已复验应用从冷启动到行程首页。水彩画铺至两侧，字标实测 411px，150dp 对应 412.5px。启用系统圆角方形遮罩后实拍 Pixel Launcher 并从网格点开，结束后恢复遮罩设置。Android 15 的圆形与主题单色在同一 SHA 下已实拍。 [旧系统启动](android-11/launch.json) · [圆角方形 Launcher](android-11/launcher-rounded-rectangle.png) · [Android 15 同包实拍](../brand-96/integration/README.md) |

首次 Android 8 虚拟设备未进入 ADB，后续已用另一个 API 26 官方镜像和独立 AVD 完成复验。Android 8 至 11 的合成候选回执见[旧系统同候选回执](legacy-current/README.md)。实体设备的圆角方形 Launcher 待核对。

新增路径差异的预期、实测、截图位置和复验条件逐项登记。地点详情归 #23，独立行程更名系统返回归 #70，会话历史归 #20，返回结果卡的锚点与探索 #22 关联。样例草稿与核心 v6 文件的入口规格归 #24 对齐，核心替换保持现有显式确认。 [差异记录](relationship-findings.json)

## 整卡签收前的依赖

| 原卡 | 当前源码查到的差异 |
| --- | --- |
| [#22](https://github.com/JunyeFu/Travel-with-me/issues/22) | D28 输入建议、D33 评估卡应进入 T05、D43 无目标时就地进入目标选择。 |
| [#45](https://github.com/JunyeFu/Travel-with-me/issues/45) | D42 双名称原子保存、D45 凭据校验与清除确认、D49 复制 SDK 绑定信息、D53 连接测试前置配置。 |
| [#23](https://github.com/JunyeFu/Travel-with-me/issues/23)、[#35](https://github.com/JunyeFu/Travel-with-me/issues/35)、[#39](https://github.com/JunyeFu/Travel-with-me/issues/39) | D47 已匹配地点更换提示、D32 探索长图保存目的地、D52 逐站导航未就绪主操作。 |
| [#111](https://github.com/JunyeFu/Travel-with-me/issues/111) | Kotlin 双档与 Figma 顶部、底栏、缺凭据回程已验。候选整包仍待合入和复验。 |
| [#37](https://github.com/JunyeFu/Travel-with-me/issues/37) | 原地图返修 PR #58 与当前主线的四块冲突已在独立合成分支解决。合成候选还有真实底图、同坐标选点、镜头和高德外跳待验。 [历史冲突](map-context/map-integration.json) · [合成 PR #112](https://github.com/JunyeFu/Travel-with-me/pull/112) |
| [#41](https://github.com/JunyeFu/Travel-with-me/issues/41)、[#59](https://github.com/JunyeFu/Travel-with-me/issues/59) | 此批 ADB 只有模拟器。真实供应商请求、实体设备的导航返回和权限顺序仍待验。 |

源码待修项的文件和行号已写入对照表。复验状态保留进行中，当前冻结包用于复现与分阶段对比。后续修复合并后需要重新固定候选并按矩阵复验。

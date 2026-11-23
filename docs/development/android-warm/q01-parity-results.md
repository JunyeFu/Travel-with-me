# W-Q01 同权结果矩阵

11 月 18 日 W-Q01 增量复验完成。八个受影响功能逐项列在下方，原 30 项矩阵和既有回归保留各自候选。功能定义沿用 [唯一 F01—F30 能力映射](agent-capabilities.md)。

## 11 月 18 日增量复验

| 实际候选（上海时间） | 适用证据 |
|---|---|
| 11 月 17 日主包 22:25、Test 23:28 | 原 Q01 业务配对、独立 SDK 根、原生旧组及 Web 基线按各自结果继续引用。 |
| 11 月 18 日主包 13:19:32、Test 13:20:06 | A03 新增 7/7 和原能力回归 29/29，受控响应与真实业务方法均有原始结果。[候选与汇总][a03-candidate] |
| 11 月 18 日主包 13:38:47、Test 13:39:19 | A04 原根八案、真实草稿选图裁剪、受控选点及 PNG 系统操作。有效导入预览仍出现上一次失败提示，负证按本候选保留。[首候选][a04-first] · [原目录索引][a04-final] |
| 11 月 18 日主包 14:10:37、Test 13:39:19 | 只复验无效导入后打开有效预览。失败提示在无效案可见，有效案已清除，仍为 launched，正式 Core 原字节保持，有效预览未确认。[修后结果][a04-fix] |
| 同一 14:10:37 主包、仅更新 Test 14:32:55 | Q01 新跑 **1/1、Code 0**。用同一份输入配对草稿编辑、旋转裁剪、取消和正式采用。正式数据元数据、原 10 个资产、系统设置及主包安装记录前后一致。[增量原始结果][paired-draft] · [候选][paired-candidate] · [环境][paired-env] |

| 功能 | 同输入手动与对话核对 | 实际候选和补检 |
|---|---|---|
| F01 | 同初始工作区和两天草稿扩为三天，继续引用各自原草稿 ID。取消时两侧正式 Core 保持初值，明确采用后实际行程字段和活动引用等价。 | 14:10:37 + Test 14:32:55 补配对成功。[草稿配对][paired-draft] · [13:38 草稿操作][a04-draft] |
| F06 | 原 Q01 对同一 POI、坐标与活动执行手动和对话绑定，结果一致。本批单独核对对话预填、可编辑查询、受控候选及实际选中归属。保存的原活动指向 a04-poi，坐标为 116.72/39.91。 | 沿原已验绑定配对。13:19 受控同名候选及 13:38 真实组件预填、搜索和确认。无需再跑选点。[原 F06][native] · [受控原生 UI][a04-place] · [存档对读][saved-comp] |
| F11 | 同一原文与提取事实，两侧均把景山公园由第二天移至未排期再移至第三天。采用只应用天坛 37 分钟，最终草稿及正式 Core 等价。 | 14:10:37 + Test 14:32:55 补配对成功。13:38 的真实聊天编辑另证同草稿 ID。[草稿配对][paired-draft] · [聊天证据][a04-draft] |
| F12 | 手动与对话实际选择同一 v6，保存后工作区和文件内 Core 相等。v7 失败和选择取消保留各自原数据。聊天确认写回 imported，核心恢复回原 Core，原请求结算后旧执行均处于终态。 | B02 手动主包 11:43:30，手动取消沿 11 月 17 日 16:28 backupqa。A04 业务 13:38:47，误留提示仅在 14:10:37 复验清除。无需再跑替换。[手动][b02-manual] · [手动取消][b02-cancel] · [同输入及回执对读][saved-comp] · [窄复验][a04-fix] |
| F14 | 原 Q01 在相同选项下比较手动与注册输出的真实 PNG 像素。本批指定日 PNG 为 900×354、21,186 字节，缩略图与预览使用同一文件，系统保存字节相同，取消另有回执，分享前台获同 URI 且只返回 launched。 | 沿原像素配对，13:19 新增三种范围数据，13:38 真实系统场景。无需重跑文件操作。[原 F14][native] · [PNG 实跑][a04-png] · [存档对读][saved-comp] |
| F16 | 两侧使用相同的不对称 PNG、同一 90° 旋转和 18:7 裁剪。Prepared 阶段正式封面无写入。采用后各自封面引用对应实际裁剪产物，234×91 两图逐像素相同。 | 14:10:37 + Test 14:32:55 补配对成功，13:38 保留真实系统选图与源 UI 证据。[草稿配对][paired-draft] · [13:38 草稿操作][a04-draft] |
| F24 | 原 Q01 用相同受控查询比较手动和对话读取当前 Web 凭据。A03 证实受控成功、取消与失败可更新原卡，拒绝错归属及重复。13:38 原生根实测未配置和取消，回执仅有 provider/outcome。 | 沿原 Q01/U03 基线、13:19 原生回执及 13:38 根案例。实际鉴权与本批 SDK 正向初始化沿各自验收，本轮无需增加供应商请求。[原 F24][native] · [SDK 根基线][sdk] · [受控回执][a03-rework] · [同卡对读][saved-comp] |
| F29 | M03 手动及 A04 对话均确认同一 complete.zip。对话恢复后的 Core、逐活动详情及两个新封面引用均与包内语义对应。完整恢复点回到本次替换前 Core，回执落原会话。取消、非法 ZIP 失败另外由 A03 受控覆盖。 | 11 月 17 日 M03 手动 backupqa 独立恢复、13:19 受控取消/失败/成功、13:38 真实根两种入口。无需再跑系统恢复。[手动 ZIP][m03-manual] · [调用与恢复对读][saved-comp] · [受控回执][a03-rework] |

[saved-comp]: ../../../output/android-warm-20261117/q01/rework/saved-comparison.json
[paired-draft]: ../../../output/android-warm-20261117/q01/rework/draft/native-results.json
[paired-candidate]: ../../../output/android-warm-20261117/q01/rework/draft/candidate.json
[paired-env]: ../../../output/android-warm-20261117/q01/rework/draft/environment.json
[a03-candidate]: ../../../output/android-warm-capability-20261117/rework/candidate.json
[a03-rework]: ../../../output/android-warm-capability-20261117/rework/new-7/results.json
[a04-first]: ../../../output/android-warm-20261117/explore/rework/device/candidate.json
[a04-final]: ../../../output/android-warm-20261117/explore/rework/device/final-results.json
[a04-fix]: ../../../output/android-warm-20261117/explore/rework/device/preview-fix/results.json
[a04-draft]: ../../../output/android-warm-20261117/explore/rework/device/draft-result.json
[a04-place]: ../../../output/android-warm-20261117/explore/rework/device/place/results.json
[a04-png]: ../../../output/android-warm-20261117/explore/rework/device/png-result.json
[b02-manual]: ../../../output/android-warm-20261117/library/acceptance/ui-run/results.json
[b02-cancel]: ../../../output/android-warm-20261117/library/ui-results.json
[m03-manual]: ../../../output/android-warm-20261117/backup/clean-restore-results.json

## 11 月 17 日原始基线

候选为同一主App：normal 22:25、backupqa 22:27；最终测试包23:28单独更新，未重产主包。当前新Native36/36（30项业务＋6边界，含F26重复引用增量）、OS200 SDK根8/8、本App legacy34/34、Web11/11及有效新root备份中断重开2/2均已核读。Native、SDK及legacy原始run均有当次results与CODE0。

F24实际先在隐私viewport滚动，再点击真实同意按钮，两个场景均构造1个attached MapView；失败写/清保同一旧View，成功同值替换/清除后旧View退出、状态文案正确。实际osFontScale=2。网络记录隔离defaultNetwork=none、仅dummy默认路由，非供应商探测exit2且output为空；记录targetProcessStoppedBeforeRestore=true后恢复原0/1/1及实际默认路由。harnessCorrection保留最终器将pidof exit1误判为错误后立即纠正的说明，未重启目标，不将该纠正算产品故障。

A04所需真实footer/IME/评估打开原日返回及最新Library交接4项原始结果均通过；原owner已终审勾选其三框并更新最终入口，依赖已齐。供应商鉴权、地图加载、导航/分享等系统外部LIVE与真机仍归Q02；受控原生回执只证明状态映射，不代外部实际成功。

| 功能 | 手动入口 | 工具／原生控制 | 实际方法 | 本次预期 | 当前实际结果 | 本次证据 |
|---|---|---|---|---|---|---|
| F01 | 行程库/设置 | createTrip/updateTrip/selectTrip | ImportActions.create、WorkspaceActions.updateTrip/selectTrip | 新建/修改/选择行程语义一致，实际返回ID保持正式引用 | 通过：新行程改名为“改名”、城市“另一城市”，选择后正式引用与2日结构一致 | [Q01-F01][native] |
| F02 | 行程库删除确认 | deleteTrip → confirmation | WorkspaceActions.deleteTrip | 删除取消不写；明确确认删除同一目标且保留其他行程 | 通过：删除前取消不写；确认后只保留other行程，两路径一致 | [Q01-F02][native] |
| F03 | 日期/行程页 | addDay/updateDay/removeDay → confirmation | WorkspaceActions.addDay/updateDay/removeDay | 日期新增/改名/移除同权，删除日活动按共享方法转未排期 | 通过：新增/改名日一致；移除原第一天后2活动进入未排期 | [Q01-F03][native] |
| F04 | B01编辑/排序 | addEvent/moveEvent/removeEvent → confirmation | WorkspaceActions.saveEvent/moveEvent/removeEvent | 活动真实字段/插入锚点/跨日排序/移除及引用保持一致 | 通过：锚点插入、移至第二天索引0、删除均一致，顺序/引用正确 | [Q01-F04][native] |
| F05 | B01/B03 | updateEvent | WorkspaceActions.updateEvent | 停留范围/预约/次日字段复用相同校验与保存 | 通过：25.5—45.5分钟、fixedStart1470及合法morning字段一致 | [Q01-F05][native] |
| F06 | 地点编辑 | requestPlaceBinding → PlaceSelected | WorkspaceActions.bindPlace（受控POI事实输入） | 实际受控POI输入经同bindPlace保存，坐标/POI与活动引用一致 | 通过：q01-poi与116.25/40.05保存一致，新locationId按实际活动绑定配对 | [Q01-F06][native] |
| F07 | 地图根/活动地图 | openMap → Opened | NavigationActions.map、Registry页面交接 | 地图交接保原trip/day/event，实际投影一致且仅launched | 通过：原trip/day/a地图投影一致，原生交接仅记launched | [Q01-F07][native] |
| F08 | B03 | setLegMode/queryRoutes → RoadQueried | AmapClient.queryRoad、DayPlanActions.saveSchedule/票据匹配 | 交通方式与真实道路票据结果保存同权，输入变化不复活旧估计 | 通过：600秒道路一致；改driving后旧票据拒收，queryState=changed禁止采用旧walking估计 | [Q01-F08][native] |
| F09 | A_DAY | updateDayPlan | DayPlanActions.boundaries/saveBoundaries | 当天边界只改明确字段，保留其他最新字段与地点引用 | 通过：09:10出发、20:00结束，其他边界/地点引用保持 | [Q01-F09][native] |
| F10 | T05/A_RESULT | evaluateDay | DayPlanService.evaluateDay | 缺资料分支的状态一致，完整日的完成区间、目标和余量相同 | 通过：原缺资料样例的实际结果一致。11 月 18 日测试包补验完整日，两边均为 09:30–09:40、11:00、80–90 分钟，完整 JSON 相等 | [原 Q01-F10][native]、完整态补证（原本机记录） |
| F11 | B02原文/预览/采用 | extractGuide → GuideExtracted；adoptTripDraft → TripDraftAccepted | ImportActions.guideCandidate/adopt（受控提取结构输入） | 攻略原文/时长候选先预览，再逐点采用；随机ID按实际稿绑定并核引用 | 通过：prepared不写Core；首点30分钟显式采用，第二点不采用，稿/日/地点引用一致 | [Q01-F11][native] |
| F12 | Library/Backup | manageWorkspace → Opened后实际Root替换门 | ImportActions.previewJson、WorkspaceReplacementModel.replaceCore | JSON预览不替换；原生交接后实际Root替换门提交同一核心数据 | 通过：预览不替换；真实Root替换门保存同Core，并保原恢复点 | [Q01-F12][native] |
| F13 | M02 | exportWorkspace/saveArtifact/shareArtifact → ArtifactFinished | ArtifactActions.exportWorkspace、ArtifactFiles.saveDocument/shareIntent、回执映射 | 真实JSON生成/文件保存与回读同权，分享仅产生真实Intent并记launched | 通过：真实JSON保存回读一致；真实chooser Intent与受控launched映射通过 | [Q01-F13][native] |
| F14 | M02 | renderLongImage＋F13保存分享 | ArtifactActions.renderLongImage、ArtifactFiles | 长图选项产生真实可读PNG，两路径像素/尺寸一致 | 通过：实际PNG尺寸与解码像素一致 | [Q01-F14][native] |
| F15 | 单点导航 | launchNavigation → NavigationFinished | NavigationActions.prepareNavigation、Registry.navigationRequest/回执映射 | 真实单点Ready与交接协议一致，launched不表示到达 | 通过：真实Ready参数一致；受控回执仅launched，未声明外部到达 | [Q01-F15][native] |
| F16 | 设置/媒体 | requestCoverPhoto → M01实际Applied | MediaActions.beginPhotoSelection/markPickerLaunched/acceptPickedPhoto/previewCrop/applyCrop | 同M01真实选图裁剪应用封面，正式引用指向相同像素 | 通过：真实M01 Applied封面引用成立，解码像素一致 | [Q01-F16][native] |
| F17 | B01详情/图标 | upsertCustomInfo/removeCustomInfo → confirmation | WorkspaceActions.upsertCustomInfo/removeCustomInfo（含修改和已知iconId字段） | 详情新增/修改/图标/删除使用相同活动归属与正式扩展 | 通过：详情新增、同infoId修改为ticket及新值、确认删除后为空 | [Q01-F17][native] |
| F18 | A04对话控制 | AgentRunner.send/cancel原生控制 | AgentRunner与ConversationActions，实际受控HTTP/消息落盘 | 真实发送/停止与消息持久化控制同权，停止join受控HTTP且无业务改写 | 通过：实际send完成、第二请求stop/cancel并join；消息持久化且Core不变 | [Q01-F18][native] |
| F19 | A01历史 | createConversation/renameConversation/pinConversation | ConversationActions.create/rename/pin | 真实会话创建/改名/置顶语义一致，UUID/时间不当业务差异 | 通过：独立会话改名/置顶一致，随机ID按实际返回配对 | [Q01-F19][native] |
| F20 | A01目标选择 | setConversationContext；后续getTrip | ConversationActions.selectTarget、Runner固定run.context | 工作目标只影响后续请求，本次run原归属不漂移 | 通过：本run仍trip；后续run为other/other-day，目标不漂移 | [Q01-F20][native] |
| F21 | U03/M01 | requestProfilePhoto(role=assistant) | MediaActions选图裁剪/applyCrop、ProfileStore.update | 助手名字及真实头像应用保角色/资产一致 | 通过：助手新名字及真实头像像素一致，用户角色未被覆盖 | [Q01-F21][native] |
| F22 | U03/M01 | requestProfilePhoto(role=user) | MediaActions选图裁剪/applyCrop、ProfileStore.update | 用户名字及真实头像应用独立于助手角色 | 通过：用户新名字及真实头像像素一致，助手角色未被覆盖 | [Q01-F22][native] |
| F23 | U03/C01安全页 | requestServiceConfiguration/updateProviderModel/clearProviderKey | CredentialStore、PreferencesStore.setDeepSeekModelId | 安全表单实际保存/清除凭据与型号同权，结果/会话不含Key | 通过：实际配置/清除状态、q01-model落盘一致，普通会话不含Key | [Q01-F23][native] |
| F24 | U03 Services | testConnection → Opened；clearProviderKey；独立SDK根阶段 | AmapClient.suggestPlaces、CredentialStore写/清、MapPage→AmapSdkView真实View生命周期 | 原生测试仅交接；真实Web请求读取当前凭据；SDK根宿主另runSdkRoot联验 | 通过：Web成功/失败变更后请求读当前凭据；SDK根OS200真实滚动/构造/保旧/替换/清除8项全过 | [Q01-F24][native]＋[SDK根联验][sdk] |
| F25 | 地图路线面板 | prepareDayRoute/setNavigationMode | DayRouteActions.prepareDayRoute、PreferencesStore.setNavigationMode | 独立默认导航方式同权，整天drivingOverride不覆盖默认 | 通过：walking默认独立保存；整天drivingOverride未覆盖默认 | [Q01-F25][native] |
| F26 | N02 | updateDayPlan；launchDayRoute（Unsupported不发起） | DayPlanActions.saveBoundaries、DayRouteActions.prepareDayRoute；起终点同locationId的4节点 | 完整点序/重复引用与路段一致，未验证via不得生产发起 | 通过：新36实证4有序节点首尾同s而stopId不同，Unsupported不发起且投影一致 | [Q01-F26][native] |
| F27 | N03 A_DAYNAV | startDayJourney/nextLeg/markStopVisited → confirmation | DayJourneyActions.startDayJourney/nextLeg/markStopVisited | 逐站真实队列/当前腿/明确到达推进同权，launch本身不推进 | 通过：真实队列/当前腿一致；明确确认后Visited一站，等待不推进 | [Q01-F27][native] |
| F28 | 正式Store/资料/媒体/会话 | 真实修改/媒体/详情后自动持久化；无save工具 | Workspace/Presentation/Profile/Asset/Conversation全新Store读取 | 真实动作自动落盘，重开Core/会话保ID/字段及已完成结果，无虚设save | 通过：新Core/Presentation/Profile/Asset/Conversation实例读回，4条真实工具均completed | [Q01-F28][native] |
| F29 | M03 | exportFullBackup → 真实文件；previewFullRestore → Opened后Root恢复 | BackupActions.exportFullBackup/previewFullRestore/confirmFullRestore、Root before/finish门 | 真实完整ZIP/预览/Root恢复门与封面/详情引用一致，不把Opened记已恢复 | 通过：真实ZIP输出与Root恢复后Core/封面/详情一致，预览前后正式快照未变 | [Q01-F29][native] |
| F30 | U03 A_DISPLAY | updateDisplayPreferences；手动预览重置；新DataStore读取 | PreferencesStore.applyDisplayPreferences、DisplayDraft、实际DataStore重开 | 五项显示偏好一次真实应用同权；预览重置取消不提交 | 通过：1.15/.94/roomy/12/16实际落盘与新DataStore读回一致，重置取消不提交 | [Q01-F30][native] |

[native]: ../../../output/android-warm-20261117/q01/native-results.json
[sdk]: ../../../output/android-warm-20261117/q01/sdk-root-results.json
[legacy]: ../../../output/android-warm-20261117/q01/legacy-results.json
[web]: ../../../output/android-warm-20261117/q01/web-results.json

当前原始证据：Native run（原本机记录）、SDK run（原本机记录）、网络隔离与恢复（原本机记录）、legacy run（原本机记录）、[Web11][web]、备份恢复2项（原本机记录）。备份以backup-crash-marker/backup-paused-marker的同一有效新root bacc8268…、after-core-before-presentation及真实重开为准。该实现未改，此同轮恢复证据为支持材料；最终Native F12/F29仍在当前App实际走Root门；backup-driver-stale-*为驱动误读旧标记的无效记录，不计PASS。

A04依赖证据：最终footer/评估（原本机记录）、原导入—会话—原导入交接4项（原本机记录）。两者均已直接核读当前主App结果，不用旧失败记录冒充通过。

必要边界6项已通过：真实IO失败不发布且旧文件未变；取消拒迟到媒体回执；同run重复call只新增一次；目标删除使旧卡失效且错ID不改他项；业务已存但结果未登记的重开保持needs_verification且不自动重做；文件取消/错误回执不成为保存成功。

负结果保留：native-before-save-fixture-*记录首轮35/36；sdk-root-before-window-fix-*与sdk-root-before-scroll-*记录两轮初始2false。返修仅纠正真实失败夹具、窗口观测和已有隐私区滚动；F26用真实边界保存构造同地点回访。没有修改生产或放宽断言，没有改OS100掩盖200。旧阶段记录不计当前新36/8通过。

复跑入口：本线verify-local.ps1 -CompileOnly（复用既有Kotlin/Compose与当前main classes.jar）；verify-web.mjs只读现有day-cases并调用当前JS计算。公共phase capability-parity→WarmCapabilityParityChecks.run(Context)正常36；capability-parity-sdk-root→runSdkRoot(Instrumentation)正常8，由集成独占设备/网络隔离执行。UUID按实际返回配对，时间/URI按业务与可读产物比较；不抹UUID或硬比随机ZIP字节。

主agent实施、原amap_supervisor持续审查并独立核原始结果，终审同意本机边界收口。只新增本卡QA/矩阵/output，生产、旧QA、共享日志、构建环境均未改；未提交/推送/永久删除。

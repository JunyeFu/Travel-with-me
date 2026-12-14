# F01—F30 Agent 同权映射

更新：2026-11-18。唯一能力映射，由W-A03维护，供A04/Q01消费。11 月 17 日 20:05 的 29/29 为本机基线；下表保留原实现和证据。11 月 18 日 [W-A03](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-A03.md#验收) 新增工具验收 7/7，原回归 29/29。真实聊天与根页面消费沿 [W-A04](https://github.com/JunyeFu/Travel-with-me/blob/01b5aa24b4e6a479c62bd98d97c076e9a6aa8b01/docs/development/android-warm/cards/W-A04.md#验收)。

| 功能 | 手动入口 → 真实方法 | 工具／原生控制 | 实际结果、动作与验证边界 |
|---|---|---|---|
| F01 | 行程库/设置 → ImportActions.create/newDraft/resizeDays/moveDraftEvent/adopt | createTrip/prepareTripDraft/resizeTripDraft/moveTripDraftEvent/adoptTripDraft | 空草稿和攻略草稿沿同会话的同一 draftId 更新。采用确认读取最新草稿，调用共享导入写正式行程。 [新增实测][rework-result] A03-F01-F11-same-draft-resize-move-and-cancel。 |
| F02 | 行程库删除确认 → WorkspaceActions.deleteTrip | deleteTrip → confirmation | 原生Confirmed后才领取执行；模型不能传confirmed；旧卡失效不重绑当前行程 证据：[注册源码][registry] confirmation/deleteTrip；[能力结果][cap-result] A03-delete-cancel-and-late-confirm-no-write已过。 |
| F03 | 日期/行程页 → WorkspaceActions.addDay/updateDay/removeDay、Root日期选择 | addDay/updateDay/removeDay/selectDay | 删除沿共享活动归宿；selectDay是原生页面选择，不制造Core activeDay 证据：[注册源码][registry] addDay/updateDay/removeDay/selectDay；手动方法归WorkspaceActions，独立逐项对照待Q01。 |
| F04 | B01编辑/排序 → WorkspaceActions.saveEvent/updateEvent/removeEvent/moveEvent | addEvent/updateEvent/removeEvent/moveEvent | 真实day/event/anchor/index，删除原生确认；QA比较字段/顺序/引用 证据：[能力结果][cap-result] A03-event-fields-manual-tool-same-facts、A03-move-event-order-and-reference-parity、A03-confirmed-delete-manual-tool-parity；目的日卡断言已包含本批通过结果。 |
| F05 | B01/B03 → WorkspaceActions.updateEvent | updateEvent/setCurrentEventStay | 沿validateEventTime与原子保存；缺具体目标报错，不代选；QA真实字段对照 证据：[能力结果][cap-result] A03-event-fields-manual-tool-same-facts；[Runner结果][runner-result] A02-real-stay-and-assessment-chain。 |
| F06 | 原生地点编辑 → C02 suggestPlaces/resolvePlace、WorkspaceActions.bindPlace | requestPlaceBinding(tripId, dayId, eventId, name?, city?) → place | placeInputFor 提供查询初值。用户选实际候选后，绑定成功才回传 placeName/city/address/poiId 和原活动 ID。 [新增实测][rework-result] A03-F06-dialog-prefill-controlled-candidates-and-bind。 |
| F07 | 地图根/活动地图 → NavigationActions.map与Root selection | openMap → page(map,真实ID) | Opened仅launched；旧目标重新查当前事实；Root消费待验 证据：[注册源码][registry] page(map)与resolveCardAction；[能力结果][cap-result] A03-wrong-id-and-deleted-card-target-no-unrelated-write已过；真实Root展示待A04。 |
| F08 | B03 → DayPlanActions.saveSchedule、C02 queryRoad | setLegMode/queryRoutes → road | 非公交不塞地铁偏好；roadInputFor重读票据，真实RoadQueried匹配后保存；查询UI/LIVE待验 证据：[能力结果][cap-result] A03-leg-mode-manual-tool-parity、A03-external-preference-and-icon-rejected；road完成分支沿真实ticket输入；LIVE待验。 |
| F09 | A_DAY → DayPlanActions.boundaries/saveBoundaries | updateDayPlan | 只改明确四字段，地点沿当前行程引用；QA部分边界与手动对照 证据：[能力结果][cap-result] A03-partial-day-boundary-parity；[草稿结果][day-result]复用DayPlanActions保存契约。 |
| F10 | T05/A_RESULT → DayPlanService.evaluateDay | evaluateDay/getDayAssessment | 真实availability/latest/missing/区间；不代选首日；open-day；QA与同service对照 证据：[能力结果][cap-result] A03-assessment-is-shared-program-result；[Runner结果][runner-result] A02-real-stay-and-assessment-chain。 |
| F11 | B02原文/预览/采用 → DeepSeekClient.extractGuide、ImportActions.guideCandidate/resizeDays/moveDraftEvent/adopt | extractGuide → guide；resizeTripDraft/moveTripDraftEvent/adoptTripDraft | 原请求决定原文和城市，真实提取产生草稿。编辑后仍用同 ID，逐点选择时长，再采用当前草稿。 [新增实测][rework-result] A03-F01-F11-same-draft-resize-move-and-cancel。 |
| F12 | Library/Backup → ImportActions.previewJson/confirmReplacement/previewRestorePoint及Root替换门 | manageWorkspace → workspace；AgentHandoffReceipt.WorkspaceFinished | 先登记 launched 并结束旧执行，现有原生确认和替换门完成后回原卡登记 imported/restored/cancelled/failed。 [新增实测][rework-result] A03-F12-json-import-receipts-and-replacement-gate。 |
| F13 | M02 → ArtifactActions.exportWorkspace、ArtifactFiles.saveDocument/shareIntent | exportWorkspace/saveArtifact/shareArtifact | 真实ArtifactRef/同会话localId，无模型路径/URI；savedToFile与launched分开；已知预览/保存/分享动作；QA实际文件/取消回执 证据：[能力结果][cap-result] A03-export-real-file-and-native-parse、A03-file-cancel-not-saved；实际系统文件保存与分享证据归[W-M02][m02]。 |
| F14 | M02 → ArtifactActions.renderLongImage、ArtifactFiles | renderLongImage＋F13保存分享 | 真实 ArtifactRef 指向同一 PNG，结果包含 fileType 和 exportScope。省略 dayId 为整条，空串为未排期，其余为当前真实日。 [新增实测][rework-result] A03-F14-actual-PNG-scopes-one-file-per-card。 |
| F15 | 单点导航 → NavigationActions.prepareNavigation及固定高德交接 | prepareNavigation/launchNavigation → navigation | Root领取后navigationRequest重读，仅Ready；launched不是arrived；Intent/UI/LIVE待验 证据：[能力结果][cap-result] A03-single-leg-works-while-whole-via-unverified；实际Intent/App/LIVE归[W-N01][n01]。 |
| F16 | 设置/媒体 → MediaActions选图、updateCrop/previewCrop/applyCrop、WorkspaceActions.setCover | requestDraftCoverPhoto/requestCoverPhoto/beginCoverCrop/removeTripCover → photo | DraftCover 走同源 18:7 旋转裁剪。Prepared 先保存在草稿版本，采用共享导入后才写正式封面。正式 TripCover 沿原 Applied。 [新增实测][rework-result] A03-F16-rotated-draft-cover-applies-with-latest-adoption。 |
| F17 | B01详情/图标 → WorkspaceActions.upsertCustomInfo/removeCustomInfo、ItineraryIcons | upsertCustomInfo/removeCustomInfo/requestIcon | 本机图标范围；编辑infoId须属该活动；删除确认；选择图标不自动写；QA外参拒绝，正向/UI待Q01 证据：[能力结果][cap-result] A03-external-preference-and-icon-rejected；[注册源码][registry]已知图标/真实infoId与共享Actions，正向全覆盖/UI待Q01/A04。 |
| F18 | A04对话控制 → AgentRunner.send/cancel/cancelAllAndJoin | 原生控制，runTool为已知本机动作 | 一会话一run/8轮；无send/save递归工具；A02修后28已实际通过，A04实际聊天与LIVE另验 证据：[Runner结果][runner-result] A02-same-conversation-one-run、A02-eight-round-limit-before-ninth-action、A02-cancel-all-joins-two-http-runs；真实聊天交互归A04。 |
| F19 | A01历史 → ConversationActions.create/select/rename/pin/delete | createConversation/renameConversation/pinConversation/manageConversations | 当前会话删除/切换交历史页，Opened结束旧Agent run，再由原生用户操作；Root待验 证据：[注册源码][registry] createConversation/renameConversation/pinConversation/manageConversations；实际会话存储与历史UI证据归[W-A01][a01]。 |
| F20 | A01目标选择 → ConversationActions.selectTarget | setConversationContext | Global与未选null/失效不同；只改后续请求，不漂移旧run；v1/v2 codec归A01；QA空库Global 证据：[能力结果][cap-result] A03-global-entity-tool-requires-explicit-target、A03-explicit-global-empty-workspace-creates-first-trip；Global/v2持久化归[W-A01][a01]。 |
| F21 | U03/M01 → ProfileActions.updateAgentProfile、MediaActions.Avatar | updateAgentProfile/requestProfilePhoto(role=assistant) | 改名保最新头像；原生当前Applied/归属一致才回applied；QA改名同权，头像UI待验 证据：[能力结果][cap-result] A03-profile-name-manual-tool-parity；[注册源码][registry] role=assistant与MediaActions固定目标；头像UI归M01/A04。 |
| F22 | U03/M01 → ProfileActions.updateUserProfile、MediaActions.Avatar | updateUserProfile/requestProfilePhoto(role=user) | 两角色独立，真实ProfileStore保存；系统头像待验，不用模型图片替输入 证据：[注册源码][registry] updateUserProfile/requestProfilePhoto(role=user)，同ProfileActions；实际角色头像与名字归[W-U03][u03]/M01。 |
| F23 | U03/C01安全页 → CredentialStore、PreferencesStore.setDeepSeekModelId | requestServiceConfiguration/updateProviderModel/clearProviderKey | Key不进普通参数/会话/结果；仅配置状态与真实型号，不猜默认；清除失败不谎称已清除 证据：[Runner结果][runner-result] A02-no-credential-in-conversation、A02-config-needs-real-native-save、A02-config-result-status-only；清除/型号沿[注册源码][registry]真实状态。 |
| F24 | U03 Services → 实际 DeepSeek/C02/SDK 测试 | testConnection → connectionTest；AgentHandoffReceipt.ConnectionTestFinished | 明确测试后以有限状态回原卡，区分 tested、SDK initialized、取消、失败。原生安全表单保留凭据。 [新增实测][rework-result] A03-F24-native-test-receipts-safe-owned-and-durable。 |
| F25 | 地图路线面板 → DayRouteActions.prepareDayRoute、PreferencesStore.setNavigationMode | prepareDayRoute/setNavigationMode | 默认walking/riding/driving独立保存，整天驾车override不改默认；Root/外部高德待验 证据：[注册源码][registry] setNavigationMode/prepareDayRoute；独立默认与override证据归[W-N02][n02]，实际App仍待其外部验收。 |
| F26 | N02 → DayRouteActions.prepareDayRoute、NavigationHandoff | prepareDayRoute/launchDayRoute | 完整正式点序/有序腿；testCandidate永不生产启动；via未验证返回unsupported，仍可F27；QA无假启动 证据：[能力结果][cap-result] A03-unverified-via-no-test-candidate-launch；完整点序/有序腿归[W-N02][n02]；无生产testCandidate。 |
| F27 | N03 A_DAYNAV → DayJourneyActions current/start/next/visited/skip/end | getDayJourney/startDayJourney/nextLeg/launchNextLeg/markStopVisited/skipStop/endDayJourney | 真实journeyId/expectedStopId；用户确认推进；外部返回不推进；QA单点不被全日via封死、旧站拒绝 证据：[能力结果][cap-result] A03-arrival-only-after-native-confirmation、A03-old-journey-stop-does-not-advance-next；实际队列/重开证据归[W-N03][n03]。 |
| F28 | 正式Store/资料/媒体/会话 → 现AtomicFile/DataStore | 统一自动落盘，无额外save工具 | 实际保存结果；claimed未知不重做；结果已存续跑前中断仍可能needs_verification，不套用A02 waiting继续结论 证据：[Runner结果][runner-result] A02-duplicate-id-reuses-saved-result、A02-write-before-result-gap-needs-verification、A02-reopen-receiving-interrupted-no-network；实际Store结果在[能力结果][cap-result]字段/引用对照读取。 |
| F29 | M03 → BackupActions.exportFullBackup/previewFullRestore/confirmFullRestore | exportFullBackup → backupExport；previewFullRestore → workspace；WorkspaceFinished | 导出确认保存才返回 savedToFile。恢复沿原根确认与替换门，在原卡登记实际 restored/cancelled/failed。 [新增实测][rework-result] A03-F29-full-restore-actual-outcome-to-origin-card。 |
| F30 | U03 A_DISPLAY → PreferencesStore.applyDisplayPreferences | openDisplaySettings/updateDisplayPreferences | 原生预览/重置/取消不提交；明确应用一次写五项，默认导航/模型独立；QA同初始DataStore对照 证据：[能力结果][cap-result] A03-display-five-fields-manual-tool-parity；原生预览/取消/应用证据归[W-U03][u03]。 |

## 实际构造与系统回执

[registry]: ../../../android/src/main/java/me/travel/journal/agent/ToolRegistry.kt
[amap-source]: ../../../android/src/main/java/me/travel/journal/services/AmapClient.kt
[rework-result]: ../../../output/android-warm-capability-20261117/rework/new-7/results.json
[cap-result]: ../../../output/android-warm-20261117/qa-agent-capability-results.json
[runner-result]: ../../../output/android-warm-20261117/qa-agent-results.json
[day-result]: ../../../output/android-warm-20261117/qa-dayplan-draft-results.json
[a01]: cards/W-A01.md
[m01]: cards/W-M01.md
[m02]: cards/W-M02.md
[m03]: cards/W-M03.md
[u03]: cards/W-U03.md
[n01]: cards/W-N01.md
[n02]: cards/W-N02.md
[n03]: cards/W-N03.md

- ToolRegistry依次接同一Application业务图的WorkspaceActions、PresentationStore、ConversationActions、DayPlanActions、DayPlanService、ImportActions、ArtifactActions、MediaActions、ProfileActions、PreferencesStore、CredentialStore、NavigationActions、DayRouteActions、DayJourneyActions。没有第二业务图/数据库。
- AgentRunner保原六参，末尾可选registry:ToolRegistry?=null。Model.toolRegistry为public val，Agent与UI消费同一个14依赖实例；20:02—20:03共同候选已包含该接线并实际产包安装，能力29使用真实Runner/Actions独立数据图验证，不将其称为Root全UI验收。
- send使用明确目标/modelId；runTool(conversationId,name,args,context)为已知本机动作，无模型网络但复用同开始/结果/取消链。空库用显式ConversationContext.Global，不是未选null或假tripId；普通实体写仍核run工作目标。
- systemRequests仅数据。Root保留已核归属原请求，真实IO/Intent/取景启动前调用claimSystemRequest(request)，仅MutationStatus.applied授权一次；started/未知不重做，不从清空tool.result恢复请求。
- resume(request,modelId,native=Completed)接同effect的started真实回执并消费内存grant。确认/选点/道路本机写在Runner所属Job内领取/收尾，停止会join。旧六参附件/配置实际读回合同保留，不能借此让新系统IO免领取。
- AgentNativeResult为Completed、Confirmed、Opened、Cancelled、PlaceSelected、RoadQueried、ArtifactFinished、NavigationFinished、IconSelected、GuideExtracted(resultJson:String)、TripDraftAccepted(adoptedDurations:Set<String>)、Failed，没有Key、任意URL或代码字段。外部分享/导航返回不能当取消/到达。
- Opened 登记 launched 并结束旧执行。对 workspace 和 connectionTest，宿主在实际流程结束后调用 completeNativeHandoff(request, AgentHandoffReceipt)。ConversationActions 匹配原 launch、run/call/effect 和卡片，一次提交更新同工具、卡片和工具消息。旧 run 保持结束，Root 保留原替换停止门。
- navigationRequest立即重读计划，仅Ready.request可启动；roadInputFor重读实际票据；artifactFor仅artifact kind，backupExport必须分流现BackupActions，不能假作现成文件。
- resolveCardAction从已存卡读取knownActions/data，只接受已知动作与当前真实ID；旧卡不重绑当前选择，不直接重放旧tool call。IO/写动作仍需用户明确受控调用。

## A04草稿消费合同

- prepareTripDraft(name,city,days)返回status=prepared、data={draftId,draft}，不写Core。extractGuide等待guide，claim后真实C03结果由resume(request,modelId,GuideExtracted(resultJson))转同ImportActions.guideCandidate；原文及城市取已保存请求，回执不能覆盖。
- 草稿卡动作包含 preview-trip-draft、adopt-trip-draft、resize-trip-draft、move-trip-draft-event 和 choose-draft-cover。resolveCardAction 从同会话取同 ID 最新草稿和封面。采用按钮使用真实 draftId 调 runTool。
- adoptTripDraft 返回 confirmation。原生确认页从 tripDraftDetailsFor 读当前 draft/coverAssetId，选择所属真实活动 ID 后回 TripDraftAccepted。共享 ImportActions.adopt 与 WorkspaceActions.setCover 成功后给出正式行程和封面资产。若行程已创建而封面保存失败，回执保留实际 tripId 与失败状态。
- 已存completed采用记录在行程后来手动删除后仍阻重；started/needs_verification未知采用阻重。未执行的取消可重新明确请求，不自动重放；没有Library单草稿覆盖、第二草稿数据库或模型confirmed参数。

可编译的 A04 调用与回执（原本机记录）

## 当前验证

11 月 18 日 13:19 主包和 13:20 测试包，在现有模拟器执行 [新增 7/7][rework-result] 和 原能力回归 29/29（原本机记录），两组均 CODE0。新增组使用受控地点及测试回执、真实共享裁剪与文件、JSON 替换和 ZIP 恢复，实际供应商请求 0 次。11 月 17 日 20:05 的 [原结果][cap-result] 保留为回归基线。源码与运行边界见 W-A03 的验证记录（原本机记录）。

package me.travel.journal.agent

import java.io.IOException
import kotlinx.coroutines.flow.first
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.services.*
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.ItineraryIcons
import org.json.JSONArray
import org.json.JSONObject

data class AgentCardTarget(val action: String, val tripId: String?, val dayId: String?, val eventId: String?, val artifact: ArtifactRef? = null,
    val draftJson: String? = null, val draftCoverAssetId: String? = null, val draftCardId: String? = null,
    val artifactCardId: String? = null, val artifactRunId: String? = null)
data class AgentTripDraft(val draft: JSONObject, val coverAssetId: String?)

/** Static names -> existing application operations. All instances come from the one application graph. */
class ToolRegistry(
    private val workspace: WorkspaceActions,
    private val presentation: PresentationStore,
    private val conversations: ConversationActions,
    private val days: DayPlanActions,
    private val assessment: DayPlanService,
    private val imports: ImportActions,
    private val artifacts: ArtifactActions,
    private val media: MediaActions,
    private val profiles: ProfileActions,
    private val preferences: PreferencesStore,
    private val credentials: CredentialStore,
    private val navigation: NavigationActions,
    private val routes: DayRouteActions,
    private val journeys: DayJourneyActions,
) {
    private data class Tool(val name: String, val description: String, val required: Map<String, String>, val optional: Map<String, String> = emptyMap())
    private val tools = listOf(
        Tool("getTrip", "读取指定真实行程、日期与活动ID", fields("tripId")),
        Tool("createTrip", "明确新建空行程；生成的多日攻略需走攻略预览采用", fields("name", "city") + ("days" to "integer")),
        Tool("prepareTripDraft", "准备可预览的新行程草稿，不写正式工作区", fields("name", "city") + ("days" to "integer")),
        Tool("resizeTripDraft", "调整本会话草稿的天数，沿用同一draftId", fields("draftId") + ("days" to "integer")),
        Tool("moveTripDraftEvent", "移动本会话草稿内的活动；targetDayId空串表示未排期", fields("draftId", "eventId", "targetDayId")),
        Tool("requestDraftCoverPhoto", "给本会话草稿选图并进行18:7裁剪，采用时才写入正式封面", fields("draftId")),
        Tool("adoptTripDraft", "只引用本会话已准备的draftId，等待原生逐点确认后采用", fields("draftId")),
        Tool("updateTrip", "直接修改指定行程的名称或城市", fields("tripId"), fields("title", "city")),
        Tool("selectTrip", "切换正式当前行程", fields("tripId")),
        Tool("deleteTrip", "等待原生删除确认后删除指定行程", fields("tripId")),
        Tool("addDay", "新增日期", fields("tripId", "title")),
        Tool("updateDay", "重命名日期", fields("tripId", "dayId", "title")),
        Tool("removeDay", "等待原生确认后删除日期，活动沿共享规则移至未排期", fields("tripId", "dayId")),
        Tool("addEvent", "添加活动；fields沿共享编辑合同，不接受模型坐标或URL", fields("tripId", "dayId") + ("fields" to "object"), fields("afterEventId")),
        Tool("updateEvent", "修改名称/备注/时段/停留/预约等明确字段", fields("tripId", "dayId", "eventId") + ("fields" to "object")),
        Tool("removeEvent", "等待原生删除确认后移除活动", fields("tripId", "dayId", "eventId")),
        Tool("moveEvent", "按真实目标日和索引移动活动，空dayId代表未排期", fields("tripId", "dayId", "eventId", "targetDayId") + ("index" to "integer")),
        Tool("requestPlaceBinding", "将对话明确的地点名和城市预填原生查询，由用户核对真实候选后绑定", fields("tripId", "dayId", "eventId"), fields("name", "city")),
        Tool("openMap", "打开指定日/活动的原生地图", fields("tripId"), fields("dayId", "eventId")),
        Tool("openTrip", "打开真实行程页", fields("tripId")),
        Tool("selectDay", "在原生行程页选择真实日期", fields("tripId", "dayId")),
        Tool("setLegMode", "按真实from/to路段保存交通方式与公交偏好", fields("tripId", "dayId", "from", "to", "mode"), fields("transitPreference")),
        Tool("queryRoutes", "等待用户在原生页明确查询当前真实路段，按原输入核对事实后保存", fields("tripId", "dayId", "from", "to")),
        Tool("updateDayPlan", "只改明确的当天边界字段，复用四字段草稿合并", fields("tripId", "dayId"), fields("startLocationId", "departure", "endLocationId", "deadline") + mapOf("departureNextDay" to "boolean", "deadlineNextDay" to "boolean")),
        Tool("evaluateDay", "读取真实当天评估，不代选第一天", fields("tripId", "dayId")),
        Tool("extractGuide", "原生攻略原文/提取/确认采用流程；提取由用户明确启动", fields("guide", "city")),
        Tool("manageWorkspace", "原生JSON导入/预览替换/恢复入口；由现Root停止任务并协调替换，工具只交接", fields("operation")),
        Tool("exportWorkspace", "生成真实v6 JSON文件，生成不是外部保存", emptyMap()),
        Tool("renderLongImage", "生成真实行程PNG；dayId空串仅未排期，省略导整条", fields("tripId") + mapOf("notes" to "boolean", "transport" to "boolean", "unscheduled" to "boolean"), fields("dayId")),
        Tool("saveArtifact", "保存同一会话已生成的真实文件；不接受路径或URI", fields("artifactId", "destination")),
        Tool("previewArtifact", "打开同一会话真实生成文件的原生预览", fields("artifactId")),
        Tool("shareArtifact", "发起同一会话真实文件的系统分享，仅记录launched", fields("artifactId")),
        Tool("requestCoverPhoto", "等待原生选图裁剪并明确应用指定行程封面", fields("tripId")),
        Tool("requestProfilePhoto", "原生头像选图裁剪；role为user/assistant", fields("role"), fields("name")),
        Tool("beginCoverCrop", "对当前已有封面进入原生裁剪，不接受任意文件路径", fields("tripId", "assetId")),
        Tool("removeTripCover", "移除当前封面引用，不删除用户原图", fields("tripId")),
        Tool("upsertCustomInfo", "新增或修改活动自定义详情，iconId来自本机图标选择", fields("tripId", "dayId", "eventId", "iconId", "name", "value"), fields("infoId")),
        Tool("removeCustomInfo", "原生确认后删除指定活动详情", fields("tripId", "dayId", "eventId", "infoId")),
        Tool("requestIcon", "打开本机详情图标选择器", emptyMap()),
        Tool("manageConversations", "打开本地会话管理；当前会话删除由原生确认并结束旧任务", emptyMap()),
        Tool("createConversation", "创建独立本地会话，名称来自明确输入", fields("name")),
        Tool("renameConversation", "修改真实会话名称", fields("conversationId", "name")),
        Tool("pinConversation", "置顶或取消置顶真实会话", fields("conversationId") + ("pinned" to "boolean")),
        Tool("setConversationContext", "选择后续消息工作目标，不覆盖原行程或改本run归属", fields("tripId"), fields("dayId", "eventId")),
        Tool("updateAgentProfile", "直接保存助手名字，保留最新头像", fields("name")),
        Tool("updateUserProfile", "直接保存用户名字，保留最新头像", fields("name")),
        Tool("updateProviderModel", "保存用户明确输入的DeepSeek模型ID，不猜型号", fields("modelId")),
        Tool("clearProviderKey", "清除指定服务凭据，只返回配置状态", fields("provider")),
        Tool("testConnection", "打开对应原生测试页，只有用户按钮触发连接测试", fields("provider")),
        Tool("openDisplaySettings", "原生预览/重置/应用五项显示偏好，返回不提交", emptyMap()),
        Tool("updateDisplayPreferences", "用户明确应用五项偏好，一次DataStore提交", mapOf("fontScale" to "number", "cardWidthRatio" to "number", "cardDensity" to "string", "horizontalGapDp" to "integer", "verticalGapDp" to "integer")),
        Tool("setNavigationMode", "保存独立默认高德出行方式，不随整天驾车预填改写", fields("mode")),
        Tool("prepareNavigation", "准备指定真实活动的单点高德输入", fields("tripId", "dayId", "eventId")),
        Tool("launchNavigation", "等待原生交接当前真实单点，只记录发起不记录到达", fields("tripId", "dayId", "eventId")),
        Tool("prepareDayRoute", "按完整实际点序准备整天路线，不能发起testCandidate", fields("tripId", "dayId"), mapOf("drivingOverride" to "boolean")),
        Tool("launchDayRoute", "仅Ready可原生交接，via未验证仍可使用逐站队列", fields("tripId", "dayId"), mapOf("drivingOverride" to "boolean")),
        Tool("getDayJourney", "读取真实本机逐站队列/当前站/有效性", fields("tripId", "dayId")),
        Tool("startDayJourney", "准备或续用同一正式队列，不打开外部App；替换旧队列需原生确认", fields("tripId", "dayId"), fields("replaceJourneyId")),
        Tool("nextLeg", "读取当前队列待走腿，不推进", journeyFields()),
        Tool("launchNextLeg", "重新核当前队列/站点后发起单点高德，不推进", journeyFields()),
        Tool("markStopVisited", "仅用户原生确认已到达后推进当前站", journeyFields()),
        Tool("skipStop", "仅用户原生确认跳过后推进当前站", journeyFields()),
        Tool("endDayJourney", "原生确认结束指定队列，保留已保存进度", journeyFields()),
        Tool("exportFullBackup", "通过原生文件位置导出真实含资产备份，saved才算保存", emptyMap()),
        Tool("previewFullRestore", "打开现完整备份预览/恢复页，Root负责替换门，工具不直接恢复", emptyMap()),
    )
    internal fun handles(name: String) = tools.any { it.name == name }
    fun definitions(): JSONArray = AgentTools.definitions().apply { tools.forEach { tool ->
        put(JSONObject().put("type", "function").put("function", JSONObject().put("name", tool.name).put("description", tool.description)
            .put("parameters", JSONObject().put("type", "object").put("additionalProperties", false)
                .put("properties", JSONObject().apply { (tool.required + tool.optional).forEach { (name, type) -> put(name, JSONObject().put("type", type)) } })
                .put("required", JSONArray(tool.required.keys.toList())))))
    } }

    internal suspend fun execute(name: String, args: JSONObject, context: ConversationContext, owner: AgentSystemRequest): AgentToolResult {
        val tool = tools.first { it.name == name }
        validate(args, tool)
        if (args.has("tripId")) target(args, event = args.has("eventId"))
        authorize(name, args, context)
        fun s(key: String) = args.getString(key)
        fun mutation(result: MutationResult) = mutationResult(result, targetData(args))
        fun wait(kind: AgentSystemKind, payload: JSONObject = args) = waiting(owner.copy(kind = kind, payloadJson = payload.toString()))
        return when (name) {
            "getTrip" -> success(trip(s("tripId")), listOf("open-trip", "open-map"))
            "createTrip" -> {
                val actual = imports.create(s("name"), s("city"), args.getInt("days"))
                mutationResult(actual, JSONObject().apply { actual.entityId?.let { put("tripId", it) } })
            }
            "prepareTripDraft" -> draftResult(ImportActions.newDraft(s("name"), s("city"), args.getInt("days")))
            "resizeTripDraft", "moveTripDraftEvent" -> {
                val draft = editableDraft(owner.conversationId, s("draftId"))
                if (name == "resizeTripDraft") ImportActions.resizeDays(draft.draft, args.getInt("days"))
                else ImportActions.moveDraftEvent(draft.draft, s("eventId"), s("targetDayId").ifEmpty { null })
                draftResult(draft.draft, draft.coverAssetId)
            }
            "adoptTripDraft" -> {
                draftById(owner.conversationId, s("draftId"))
                val reason = draftUnavailable(owner.conversationId, s("draftId"), owner)
                if (reason != null) failure("draft_unavailable", reason)
                else wait(AgentSystemKind.confirmation, payload(name, args))
            }
            "updateTrip" -> mutation(workspace.updateTrip(s("tripId"), optional(args, "title"), optional(args, "city")))
            "selectTrip" -> mutation(workspace.selectTrip(s("tripId")))
            "deleteTrip", "removeDay", "removeEvent", "removeCustomInfo" -> wait(AgentSystemKind.confirmation, payload(name, args))
            "addDay" -> mutation(workspace.addDay(s("tripId"), s("title")))
            "updateDay" -> mutation(workspace.updateDay(s("tripId"), s("dayId"), s("title")))
            "addEvent" -> mutation(workspace.saveEvent(s("tripId"), EventEdit(s("dayId"), null, eventFields(args), insertAfterEventId = optional(args, "afterEventId"))))
            "updateEvent" -> mutation(workspace.updateEvent(s("tripId"), s("dayId"), s("eventId"), eventFields(args)))
            "moveEvent" -> {
                target(JSONObject().put("tripId", s("tripId")).put("dayId", s("targetDayId")))
                val actual = workspace.moveEvent(s("tripId"), s("dayId"), s("eventId"), s("targetDayId"), args.getInt("index"))
                mutationResult(actual, targetData(args).put("sourceDayId", s("dayId")).put("dayId", if (actual.accepted) s("targetDayId") else s("dayId")))
            }
            "requestPlaceBinding" -> {
                val trip = trip(s("tripId"))
                val event = requireNotNull(ImportActions.allEvents(trip).firstOrNull { it.getString("id") == s("eventId") }) { "原活动已不存在" }
                val saved = trip.getJSONObject("locations").optJSONObject(event.optString("locationId"))
                val name = args.optString("name").trim().ifEmpty { saved?.optString("name").orEmpty().ifEmpty { event.title() } }
                val city = args.optString("city").trim().ifEmpty { saved?.optString("city").orEmpty().ifEmpty { trip.optString("city") } }
                wait(AgentSystemKind.place, args.put("name", name).put("city", city))
            }
            "openMap", "openTrip", "selectDay" -> wait(AgentSystemKind.page, payload(when (name) { "openMap" -> "map"; "openTrip" -> "trip"; else -> "day" }, args))
            "setLegMode" -> {
                val (view, leg) = leg(args)
                val draft = DayScheduleDraft(view.key)
                val preference = optional(args, "transitPreference")
                require(preference == null || preference in setOf("", "subway"))
                require(s("mode") == "transit" || preference.isNullOrEmpty()) { "非公交路段不能设置地铁偏好" }
                draft.mode(days.legKey(leg), s("mode"))
                if (s("mode") == "transit" && preference != null) draft.preference(days.legKey(leg), preference)
                mutation(days.saveSchedule(draft))
            }
            "queryRoutes" -> { val (view, leg) = leg(args); wait(AgentSystemKind.road, JSONObject(args.toString()).put("input", days.ticket(view, leg).input.query())) }
            "updateDayPlan" -> mutation(updateBoundaries(args))
            "evaluateDay" -> success(assessment.evaluateDay(s("tripId"), s("dayId")).toJson(), listOf("open-day"))
            "extractGuide" -> wait(AgentSystemKind.guide)
            "manageWorkspace" -> { AgentWorkspaceOperation.valueOf(s("operation")); wait(AgentSystemKind.workspace) }
            "exportWorkspace" -> artifact(artifacts.exportWorkspace())
            "renderLongImage" -> {
                val options = LongImageOptions(optional(args, "dayId"), args.getBoolean("notes"), args.getBoolean("transport"), args.getBoolean("unscheduled"))
                val id = s("tripId")
                val ref = artifacts.renderLongImage(id, options)
                val scope = when (options.dayId) { null -> "trip"; "" -> "unscheduled"; else -> "day" }
                val label = when (scope) {
                    "trip" -> "整条行程"
                    "unscheduled" -> "未排期"
                    else -> artifacts.choices(id).days.firstOrNull { it.first == options.dayId }?.second ?: "指定日期"
                }
                artifact(ref, JSONObject().put("fileType", "PNG").put("exportScope", JSONObject()
                    .put("kind", scope).put("label", label).put("tripId", id)
                    .put("dayId", options.dayId ?: JSONObject.NULL).put("includeUnscheduled", options.dayId == "" || options.unscheduled)
                    .put("notes", options.notes).put("transport", options.transport)))
            }
            "saveArtifact", "shareArtifact" -> {
                val ref = artifactById(owner.conversationId, s("artifactId"))
                val operation = if (name == "shareArtifact") "share" else s("destination").also { require(it in setOf("file", "album")) }
                require(operation != "album" || ref.mimeType == "image/png")
                wait(AgentSystemKind.artifact, artifactJson(ref).put("operation", operation))
            }
            "previewArtifact" -> wait(AgentSystemKind.page, artifactJson(artifactById(owner.conversationId, s("artifactId"))).put("action", "artifactPreview"))
            "requestCoverPhoto", "beginCoverCrop", "requestProfilePhoto", "requestDraftCoverPhoto" -> photo(name, args, owner)
            "removeTripCover" -> mutation(media.removeTripCover(s("tripId")))
            "upsertCustomInfo" -> {
                require(ItineraryIcons.customItems.any { it.id == s("iconId") }) { "请选择本机详情图标" }
                if (args.has("infoId")) require(presentation.customInfo(s("tripId"), s("eventId")).any { it.getString("id") == s("infoId") }) { "详情已不存在或不属于该活动" }
                val info = CustomInfo(optional(args, "infoId") ?: uid(), s("iconId"), s("name"), s("value"))
                mutationResult(workspace.upsertCustomInfo(s("tripId"), s("eventId"), info), targetData(args).put("info", info.json()))
            }
            "requestIcon" -> wait(AgentSystemKind.icon)
            "manageConversations" -> wait(AgentSystemKind.page, JSONObject().put("action", "conversations"))
            "createConversation" -> mutationResult(conversations.create(s("name")))
            "renameConversation" -> mutationResult(conversations.rename(s("conversationId"), s("name")))
            "pinConversation" -> mutationResult(conversations.pin(s("conversationId"), args.getBoolean("pinned")))
            "setConversationContext" -> mutationResult(conversations.selectTarget(owner.conversationId,
                ConversationContext(s("tripId"), optional(args, "dayId"), optional(args, "eventId"))), targetData(args).put("appliesTo", "subsequentRequests"))
            "updateAgentProfile" -> mutationResult(profiles.updateAgentProfile(s("name")))
            "updateUserProfile" -> mutationResult(profiles.updateUserProfile(s("name")))
            "updateProviderModel" -> {
                val actual = preferences.setDeepSeekModelId(s("modelId"))
                mutationResult(actual, JSONObject().apply { if (actual.accepted) put("modelId", preferences.deepSeekModelId.first()) })
            }
            "clearProviderKey" -> {
                val provider = Provider.valueOf(s("provider"))
                val actual = credentials.clearCredential(provider)
                mutationResult(actual, JSONObject().put("provider", provider.name).put("configurationState", credentials.states.value.getValue(provider).name))
            }
            "testConnection" -> { val provider = Provider.valueOf(s("provider")); wait(AgentSystemKind.connectionTest, JSONObject().put("provider", provider.name)) }
            "openDisplaySettings" -> wait(AgentSystemKind.page, JSONObject().put("action", "display"))
            "updateDisplayPreferences" -> mutationResult(preferences.applyDisplayPreferences(DisplayPreferences(args.getDouble("fontScale").toFloat(), args.getDouble("cardWidthRatio").toFloat(),
                CardDensity.valueOf(s("cardDensity")), args.getInt("horizontalGapDp"), args.getInt("verticalGapDp"))))
            "setNavigationMode" -> mutationResult(preferences.setNavigationMode(s("mode")), JSONObject().put("mode", s("mode")))
            "prepareNavigation", "launchNavigation", "prepareDayRoute", "launchDayRoute", "launchNextLeg" -> prepareNavigation(name, args, owner)
            "getDayJourney" -> success(journeyJson(journeys.current(s("tripId"), s("dayId"))))
            "startDayJourney" -> if (args.has("replaceJourneyId")) wait(AgentSystemKind.confirmation, payload(name, args)) else mutation(journeys.startDayJourney(s("tripId"), s("dayId")))
            "nextLeg" -> { val value = journeys.nextLeg(s("tripId"), s("dayId"), s("journeyId"), s("expectedStopId"));
                if (value == null) failure("stale_journey", "队列或当前站已变化") else success(JSONObject().put("journeyId", value.journeyId).put("stopId", value.destination.stopId).put("mode", value.mode).put("prepared", preparedJson(value.prepared))) }
            "markStopVisited", "skipStop", "endDayJourney" -> wait(AgentSystemKind.confirmation, payload(name, args))
            "exportFullBackup" -> wait(AgentSystemKind.backupExport, JSONObject().put("operation", "exportFullBackup"))
            "previewFullRestore" -> wait(AgentSystemKind.workspace, JSONObject().put("operation", "fullRestore"))
            else -> failure("unknown_tool", "工具未注册")
        }
    }

    internal suspend fun completed(request: AgentSystemRequest, result: AgentNativeResult): AgentToolResult {
        val args = JSONObject(request.payloadJson)
        if (result is AgentNativeResult.Failed) return failure("native_failed", result.message)
        require(result != AgentNativeResult.Cancelled) { "原生操作已取消" }
        if (args.has("tripId")) target(args, event = args.has("eventId"))
        val context = requireNotNull(conversations.store.state.value?.conversations?.firstOrNull { it.id == request.conversationId }
            ?.runs?.firstOrNull { it.id == request.runId }?.context) { "所属请求已不存在" }
        if (request.kind in setOf(AgentSystemKind.confirmation, AgentSystemKind.place, AgentSystemKind.road, AgentSystemKind.photo))
            authorize(args.optString("action", "nativeMutation"), args, context)
        fun s(key: String) = args.getString(key)
        return when (request.kind) {
            AgentSystemKind.confirmation -> {
                if (s("action") == "adoptTripDraft") {
                    require(result is AgentNativeResult.TripDraftAccepted) { "请先逐点确认这份真实草稿" }
                    val draftId = s("draftId")
                    require(draftUnavailable(request.conversationId, draftId, request) == null) { "这份草稿已采用或结果待核实，不能重复执行" }
                    val draft = draftById(request.conversationId, draftId)
                    val ids = ImportActions.allEvents(draft.draft).map { it.getString("id") }.toSet()
                    require(result.adoptedDurations.all { it in ids }) { "停留采用项不属于这份草稿" }
                    val actual = imports.adopt(draft.draft.toString(), result.adoptedDurations)
                    val id = actual.entityId ?: return mutationResult(actual)
                    val data = JSONObject().put("adoptedDraftId", draftId).put("tripId", id)
                    draft.coverAssetId?.let { cover ->
                        val applied = workspace.setCover(id, cover)
                        if (!applied.accepted) return mutationResult(applied.copy(message = "行程已创建，封面保存失败"), data)
                        data.put("coverAssetId", cover)
                    }
                    return mutationResult(actual, data)
                }
                require(result == AgentNativeResult.Confirmed)
                val actual = when (s("action")) {
                    "deleteTrip" -> workspace.deleteTrip(s("tripId"))
                    "removeDay" -> workspace.removeDay(s("tripId"), s("dayId"))
                    "removeEvent" -> workspace.removeEvent(s("tripId"), s("dayId"), s("eventId"))
                    "removeCustomInfo" -> workspace.removeCustomInfo(s("tripId"), s("eventId"), s("infoId"))
                    "startDayJourney" -> journeys.startDayJourney(s("tripId"), s("dayId"), s("replaceJourneyId"))
                    "markStopVisited" -> journeys.markStopVisited(s("tripId"), s("dayId"), s("journeyId"), s("expectedStopId"))
                    "skipStop" -> journeys.skipStop(s("tripId"), s("dayId"), s("journeyId"), s("expectedStopId"))
                    "endDayJourney" -> journeys.endDayJourney(s("tripId"), s("dayId"), s("journeyId"), s("expectedStopId"))
                    else -> throw IllegalArgumentException("确认动作已不存在")
                }
                mutationResult(actual, targetData(args))
            }
            AgentSystemKind.place -> {
                require(result is AgentNativeResult.PlaceSelected)
                val applied = workspace.bindPlace(s("tripId"), s("dayId"), s("eventId"), result.place.location())
                mutationResult(applied, targetData(args).apply {
                    if (applied.accepted) put("placeName", result.place.name).put("city", result.place.city)
                        .put("address", result.place.address).put("poiId", result.place.id)
                })
            }
            AgentSystemKind.road -> {
                require(result is AgentNativeResult.RoadQueried)
                val (view, leg) = leg(args)
                val ticket = days.ticket(view, leg)
                require(ticket.input == result.facts.input && ticket.input.query().toString() == args.getJSONObject("input").toString()) { "道路输入已变化，请重新查询" }
                val draft = DayScheduleDraft(view.key).apply { roads[ticket] = AmapResult.Ready(result.facts) }
                mutationResult(days.saveSchedule(draft), targetData(args).put("seconds", result.facts.road.seconds))
            }
            AgentSystemKind.photo -> {
                require(result == AgentNativeResult.Completed)
                val session = requireNotNull(media.current(requireNotNull(request.sessionId))) { "图片流程已失效" }
                val target = photoTarget(args)
                val expectedPhase = if (target is MediaTarget.DraftCover) MediaPhase.Prepared else MediaPhase.Applied
                require(session.request.owner == MediaOwner(request.conversationId, request.runId) && session.request.target == target &&
                    session.request.id == request.sessionId && session.request.sourceRoute == request.sourceRoute &&
                    session.phase == expectedPhase && !session.resultAssetId.isNullOrBlank()) { "图片尚未完成，或不属于当前请求" }
                if (target is MediaTarget.DraftCover) {
                    val draft = editableDraft(request.conversationId, target.draftId)
                    return draftResult(draft.draft, session.resultAssetId)
                }
                success(targetData(args).put("state", "applied").put("assetId", session.resultAssetId).put("sessionId", session.request.id))
            }
            AgentSystemKind.artifact, AgentSystemKind.backupExport -> {
                require(result is AgentNativeResult.ArtifactFinished)
                val actual = result.result
                val operation = s("operation")
                require(when (operation) {
                    "share" -> actual.status in setOf(ArtifactSystemStatus.launched, ArtifactSystemStatus.failed)
                    "album" -> actual.status in setOf(ArtifactSystemStatus.savedToAlbum, ArtifactSystemStatus.permissionDenied, ArtifactSystemStatus.failed)
                    else -> actual.status in setOf(ArtifactSystemStatus.savedToFile, ArtifactSystemStatus.cancelled, ArtifactSystemStatus.failed)
                }) { "系统结果与操作不匹配" }
                AgentToolResult(JSONObject().put("status", actual.status.name).put("message", actual.message), failed = actual.status in setOf(ArtifactSystemStatus.failed, ArtifactSystemStatus.permissionDenied))
            }
            AgentSystemKind.navigation -> {
                require(result is AgentNativeResult.NavigationFinished)
                // The host must obtain a fresh Ready via navigationRequest immediately before ACTION_VIEW.
                AgentToolResult(JSONObject().put("status", result.outcome.name), failed = result.outcome != AgentLaunchOutcome.launched)
            }
            AgentSystemKind.icon -> {
                require(result is AgentNativeResult.IconSelected && ItineraryIcons.customItems.any { it.id == result.iconId })
                success(JSONObject().put("iconId", result.iconId))
            }
            AgentSystemKind.guide -> {
                if (result is AgentNativeResult.GuideExtracted)
                    draftResult(ImportActions.guideCandidate(JSONObject(result.resultJson), s("guide"), s("city")))
                else {
                    require(result == AgentNativeResult.Opened)
                    AgentToolResult(JSONObject().put("status", "launched").put("data", args), handoff = true)
                }
            }
            AgentSystemKind.workspace, AgentSystemKind.connectionTest -> {
                require(result == AgentNativeResult.Opened)
                AgentToolResult(handoffOpened(request), handoff = true)
            }
            AgentSystemKind.page -> {
                require(result == AgentNativeResult.Opened)
                AgentToolResult(JSONObject().put("status", "launched").put("data", args), handoff = true)
            }
            else -> throw IllegalArgumentException("原生回执类型不匹配")
        }
    }

    internal fun handoffOpened(request: AgentSystemRequest): JSONObject {
        require(request.kind in setOf(AgentSystemKind.connectionTest, AgentSystemKind.workspace))
        return JSONObject().put("status", "launched").put("data", JSONObject(request.payloadJson)).put("handoff", request.json())
    }

    internal fun handoffReceipt(request: AgentSystemRequest, receipt: AgentHandoffReceipt): JSONObject {
        val args = JSONObject(request.payloadJson)
        val detail = JSONObject()
        val (status, text) = when (receipt) {
            is AgentHandoffReceipt.ConnectionTestFinished -> {
                require(request.kind == AgentSystemKind.connectionTest && args.getString("provider") == receipt.provider.name)
                require(receipt.outcome != AgentConnectionOutcome.connected || receipt.provider != Provider.AMapSdk)
                require(receipt.outcome != AgentConnectionOutcome.initialized || receipt.provider == Provider.AMapSdk)
                require(receipt.outcome != AgentConnectionOutcome.authorized || receipt.provider == Provider.AMapSdk)
                detail.put("provider", receipt.provider.name).put("outcome", receipt.outcome.name)
                when (receipt.outcome) {
                    AgentConnectionOutcome.connected -> "tested" to "连接测试成功"
                    AgentConnectionOutcome.initialized -> "initialized" to "地图 SDK 已初始化"
                    AgentConnectionOutcome.authorized -> "tested" to "Android SDK Key 鉴权通过"
                    AgentConnectionOutcome.cancelled -> "cancelled" to "连接测试已取消"
                    AgentConnectionOutcome.notConfigured -> "failed" to "服务尚未配置，请在原生页面填写"
                    AgentConnectionOutcome.needsInput -> "failed" to "连接测试缺少必要输入"
                    AgentConnectionOutcome.failed -> "failed" to "连接测试失败"
                }
            }
            is AgentHandoffReceipt.WorkspaceFinished -> {
                require(request.kind == AgentSystemKind.workspace && args.getString("operation") == receipt.operation.name)
                val importing = receipt.operation == AgentWorkspaceOperation.importJson
                detail.put("operation", receipt.operation.name).put("outcome", receipt.outcome.name)
                when (receipt.outcome) {
                    AgentWorkspaceOutcome.applied -> if (importing) "imported" to "JSON 导入完成" else "restored" to "工作区恢复完成"
                    AgentWorkspaceOutcome.cancelled -> "cancelled" to (if (importing) "已取消 JSON 导入" else "已取消工作区恢复")
                    AgentWorkspaceOutcome.failed -> "failed" to (if (importing) "JSON 导入失败" else "工作区恢复失败")
                }
            }
        }
        return JSONObject().put("status", status).put("message", text).put("data", detail)
    }

    /** UI calls immediately before Intent. Only actual Ready is launchable; testCandidate is never exposed. */
    suspend fun navigationRequest(request: AgentSystemRequest): PreparedNavigation {
        require(request.kind == AgentSystemKind.navigation)
        val args = JSONObject(request.payloadJson)
        target(args, event = args.has("eventId"))
        val current = navigationFor(args.getString("action"), args) ?: return PreparedNavigation.Unsupported(NavigationLimitation.MissingEndpoints, NavigationInput(emptyList(), emptyList()))
        val saved = inputJson(currentInput(current))
        return if (saved.toString() == args.getJSONObject("input").toString()) current
            else PreparedNavigation.Stale(currentInput(current))
    }

    fun artifactFor(request: AgentSystemRequest): ArtifactRef {
        require(request.kind == AgentSystemKind.artifact)
        val args = JSONObject(request.payloadJson)
        return artifactById(request.conversationId, args.getString("localId"))
    }

    fun roadInputFor(request: AgentSystemRequest): AmapRoadInput {
        require(request.kind == AgentSystemKind.road)
        val args = JSONObject(request.payloadJson)
        val (view, leg) = leg(args)
        return days.ticket(view, leg).input.also { require(it.query().toString() == args.getJSONObject("input").toString()) { "道路输入已变化" } }
    }

    fun placeInputFor(request: AgentSystemRequest): AmapPlaceInput {
        require(request.kind == AgentSystemKind.place)
        val args = JSONObject(request.payloadJson)
        return AmapPlaceInput(args.optString("name"), args.optString("city"))
    }

    fun tripDraftFor(request: AgentSystemRequest): JSONObject = tripDraftDetailsFor(request).draft

    fun tripDraftDetailsFor(request: AgentSystemRequest): AgentTripDraft {
        require(request.kind == AgentSystemKind.confirmation)
        val args = JSONObject(request.payloadJson)
        require(args.getString("action") == "adoptTripDraft")
        val id = args.getString("draftId")
        require(draftUnavailable(request.conversationId, id, request) == null) { "草稿已采用或结果待核实" }
        return draftById(request.conversationId, id)
    }

    internal fun cancel(request: AgentSystemRequest): MutationResult {
        if (request.kind != AgentSystemKind.photo) return MutationResult(MutationStatus.unchanged)
        val session = request.sessionId?.let(media::current) ?: return MutationResult(MutationStatus.unchanged)
        if (session.request.owner != MediaOwner(request.conversationId, request.runId)) return MutationResult(MutationStatus.invalid_input, "图片流程不属于当前任务")
        return media.invalidateSession(session.request.id).result
    }

    fun resolveCardAction(card: ConversationCard, action: String): AgentCardTarget? {
        val c = conversations.store.state.value?.conversations?.firstOrNull { it.cards.any { stored -> stored.id == card.id && stored.runId == card.runId } } ?: return null
        val stored = c.cards.first { it.id == card.id && it.runId == card.runId }
        if (action !in stored.knownActions || action !in setOf("open-trip", "open-day", "open-map", "preview-artifact", "save-artifact", "share-artifact") + DRAFT_ACTIONS) return null
        val data = JSONObject(stored.dataJson).optJSONObject("data") ?: return null
        val draft = data.optJSONObject("draft")
        if (action in DRAFT_ACTIONS) {
            if (draft == null) return null
            val id = draft.getString("id")
            if (action != "preview-trip-draft" && draftUnavailable(c.id, id) != null) return null
            val actual = try { draftById(c.id, id) } catch (_: IllegalArgumentException) { return null }
            return AgentCardTarget(action, null, null, null, draftJson = actual.draft.toString(), draftCoverAssetId = actual.coverAssetId,
                draftCardId = stored.id)
        }
        val tripId = optional(data, "tripId") ?: optional(data, "id")?.takeIf { data.has("days") }
        val dayId = optional(data, "dayId"); val eventId = optional(data, "eventId")
        if (tripId != null && !ConversationActions.validTarget(workspace.store.snapshot(), ConversationContext(tripId, dayId?.takeIf(String::isNotEmpty), eventId))) return null
        val file = data.optJSONObject("artifact")?.let(::readArtifact)
        if (action.endsWith("artifact") && file == null) return null
        return AgentCardTarget(action, tripId, dayId, eventId, file,
            artifactCardId = file?.let { stored.id }, artifactRunId = file?.let { stored.runId })
    }

    private fun updateBoundaries(args: JSONObject): MutationResult {
        val view = day(args); val before = days.boundaries(view)
        fun point(key: String, old: DayPlace?) = if (!args.has(key)) old else {
            val id = args.getString(key)
            val value = requireNotNull(view.trip.getJSONObject("locations").optJSONObject(id)) { "地点不属于该行程" }
            DayPlace(id, value.toString())
        }
        val after = before.copy(start = point("startLocationId", before.start), end = point("endLocationId", before.end),
            departure = optional(args, "departure") ?: before.departure, deadline = optional(args, "deadline") ?: before.deadline,
            departureNextDay = if (args.has("departureNextDay")) args.getBoolean("departureNextDay") else before.departureNextDay,
            deadlineNextDay = if (args.has("deadlineNextDay")) args.getBoolean("deadlineNextDay") else before.deadlineNextDay)
        return days.saveBoundaries(view.key, DayBoundaryDraft(before, after))
    }
    private fun photoTarget(args: JSONObject): MediaTarget = when {
        args.has("draftId") -> MediaTarget.DraftCover(args.getString("draftId"))
        args.has("role") -> MediaTarget.Avatar(ProfileRole.valueOf(args.getString("role")), optional(args, "name"))
        else -> MediaTarget.TripCover(args.getString("tripId"))
    }

    private fun photo(name: String, args: JSONObject, owner: AgentSystemRequest): AgentToolResult {
        val target = photoTarget(args)
        if (target is MediaTarget.DraftCover) editableDraft(owner.conversationId, target.draftId)
        val mediaOwner = MediaOwner(owner.conversationId, owner.runId)
        if (name == "beginCoverCrop") require(presentation.cover(args.getString("tripId")) == args.getString("assetId")) { "封面引用已变化" }
        val session = if (name == "beginCoverCrop") media.beginCoverCrop(args.getString("tripId"), args.getString("assetId"), owner.sourceRoute, mediaOwner)
            else media.beginPhotoSelection(target, owner.sourceRoute, mediaOwner)
        return waiting(owner.copy(kind = AgentSystemKind.photo, sessionId = session.request.id, payloadJson = args.toString()))
    }
    private suspend fun prepareNavigation(name: String, args: JSONObject, owner: AgentSystemRequest): AgentToolResult {
        val value = navigationFor(name, args) ?: return failure("missing_target", "导航目标或队列已失效")
        if (!name.startsWith("launch") || value !is PreparedNavigation.Ready) return success(preparedJson(value))
        return waiting(owner.copy(kind = AgentSystemKind.navigation, payloadJson = payload(name, args).put("input", inputJson(value.request.input)).toString()))
    }
    private suspend fun navigationFor(name: String, args: JSONObject): PreparedNavigation? = when (name) {
        "prepareNavigation", "launchNavigation" -> navigation.prepareNavigation(ActivityRef(args.getString("tripId"), args.getString("dayId"), args.getString("eventId")), "explore")?.prepared
        "prepareDayRoute", "launchDayRoute" -> routes.prepareDayRoute(args.getString("tripId"), args.getString("dayId"), drivingOverride = args.optBoolean("drivingOverride", false))?.prepared
        "launchNextLeg" -> journeys.nextLeg(args.getString("tripId"), args.getString("dayId"), args.getString("journeyId"), args.getString("expectedStopId"))?.prepared
        else -> null
    }
    private fun day(args: JSONObject): DayPlanSnapshot {
        val key = DayPlanKey(args.getString("tripId"), args.getString("dayId"))
        return days.project(requireNotNull(days.snapshot(key)) { "日期已不存在" }, DayScheduleDraft(key))
    }
    private fun leg(args: JSONObject): Pair<DayPlanSnapshot, JSONObject> {
        val view = day(args)
        val leg = requireNotNull(days.legs(view).firstOrNull { it.getString("from") == args.getString("from") && it.getString("to") == args.getString("to") }) { "路段已变化" }
        return view to leg
    }
    private fun trip(id: String): JSONObject = requireNotNull(workspace.store.snapshot()?.getJSONArray("trips")?.let(::objects)?.firstOrNull { it.getString("id") == id }) { "行程已不存在" }
    private fun target(args: JSONObject, event: Boolean = false) {
        val id = args.getString("tripId")
        val dayId = optional(args, "dayId")
        require(ConversationActions.validTarget(workspace.store.snapshot(), ConversationContext(id, dayId?.takeIf(String::isNotEmpty), if (event) args.getString("eventId") else null))) { "实体不属于指定行程/日期" }
        if (dayId == "" && event) require(trip(id).getJSONArray("unscheduled").let(::objects).any { it.getString("id") == args.getString("eventId") }) { "活动不在未排期" }
    }
    private fun artifactById(conversationId: String, id: String): ArtifactRef {
        val c = requireNotNull(conversations.store.state.value?.conversations?.firstOrNull { it.id == conversationId })
        return requireNotNull(c.tools.asReversed().asSequence().filter { it.state == ConversationToolState.completed }.mapNotNull {
            it.result?.let(::JSONObject)?.optJSONObject("data")?.optJSONObject("artifact")?.let(::readArtifact)
        }.firstOrNull { it.localId == id }) { "文件不属于当前会话的真实生成结果" }
    }
    fun openLibraryConversation(sourceRoute: String, draft: JSONObject?, coverAssetId: String?,
        moreRest: Boolean, preferredTripId: String?, guide: String, exampleDraft: Boolean): MutationResult {
        val preferred = preferredTripId?.let { ConversationContext(it) }
        val context = preferred?.takeIf { ConversationActions.validTarget(workspace.store.snapshot(), it) }
            ?: ConversationContext.Global
        val source = JSONObject().put("sourceRoute", sourceRoute).put("moreRest", moreRest)
            .put("guide", guide).put("exampleDraft", exampleDraft).put("draft", draft).put("draftId", draft?.getString("id")).put("coverAssetId", coverAssetId)
        return conversations.createFromLibrary(draft?.getString("title") ?: "对话创建", context, source, DRAFT_ACTIONS)
    }

    fun libraryDraft(conversationId: String, draftId: String): AgentTripDraft? {
        val source = conversations.store.state.value?.conversations?.firstOrNull { it.id == conversationId }?.let(::librarySource)
        return if (source?.optString("draftId") != draftId) null else draftById(conversationId, draftId)
    }

    private fun draftById(conversationId: String, id: String): AgentTripDraft {
        val c = requireNotNull(conversations.store.state.value?.conversations?.firstOrNull { it.id == conversationId })
        val data = requireNotNull(c.tools.asReversed().asSequence().filter { it.state == ConversationToolState.completed }.mapNotNull {
            it.result?.let(::JSONObject)?.optJSONObject("data")
        }.firstOrNull { it.optJSONObject("draft")?.optString("id") == id }) { "草稿不属于本会话已保存的实际产物" }
        return AgentTripDraft(data.getJSONObject("draft"), optional(data, "coverAssetId"))
    }

    private fun editableDraft(conversationId: String, id: String): AgentTripDraft {
        require(draftUnavailable(conversationId, id) == null) { "这份草稿已采用或结果待核实，不能修改" }
        return draftById(conversationId, id)
    }
    private fun draftUnavailable(conversationId: String, id: String, except: AgentSystemRequest? = null): String? {
        val c = conversations.store.state.value?.conversations?.firstOrNull { it.id == conversationId } ?: return "会话已不存在"
        val attempts = c.tools.filter { it.call.name == "adoptTripDraft" && JSONObject(it.call.arguments).optString("draftId") == id &&
            !(it.runId == except?.runId && it.call.id == except?.toolCallId) }
        if (attempts.any { it.state in setOf(ConversationToolState.started, ConversationToolState.needs_verification) }) return "此草稿的采用结果待核实，不能重做"
        if (attempts.any { it.result?.let(::JSONObject)?.optJSONObject("data")?.optString("adoptedDraftId") == id })
            return "此草稿已有实际采用记录，不能重复执行"
        if (workspace.store.snapshot()?.getJSONArray("trips")?.let(::objects)?.any { it.getString("id") == id } == true)
            return "此草稿对应的行程已存在"
        return null
    }
    private fun draftResult(draft: JSONObject, coverAssetId: String? = null) = AgentToolResult(JSONObject().put("status", "prepared")
        .put("data", JSONObject().put("draftId", draft.getString("id")).put("draft", draft).put("coverAssetId", coverAssetId)),
        actions = DRAFT_ACTIONS)
    private fun artifact(ref: ArtifactRef, data: JSONObject = JSONObject()) =
        success(data.put("artifact", artifactJson(ref)), listOf("preview-artifact", "save-artifact", "share-artifact"))
    private fun eventFields(args: JSONObject): JSONObject = args.getJSONObject("fields").also { fields ->
        require(fields.keys().asSequence().all { it in setOf("title", "note", "timeSlot", "visit", "fixedStart", "routeToNext", "icon") })
        if (fields.has("icon")) require(ItineraryIcons.items.any { it.id == fields.getString("icon") }) { "请选择本机活动图标" }
    }
    private fun authorize(name: String, args: JSONObject, context: ConversationContext) {
        if (name in setOf("getTrip", "selectTrip", "setConversationContext", "openMap", "openTrip", "selectDay", "prepareNavigation", "launchNavigation", "prepareDayRoute", "launchDayRoute")) return
        if (!args.has("tripId")) return // Global/profile controls do not borrow an entity target.
        require(args.getString("tripId") == context.tripId) { "请先选择该行程作为工作目标" }
        if (context.dayId != null && args.has("dayId")) require(args.getString("dayId") == context.dayId) { "操作日期与本轮工作目标不一致" }
        if (context.eventId != null && args.has("eventId")) require(args.getString("eventId") == context.eventId) { "操作活动与本轮工作目标不一致" }
        if (context.eventId != null && args.has("from")) require(args.getString("from") == context.eventId) { "操作路段与本轮活动不一致" }
    }
    private fun validate(args: JSONObject, tool: Tool) {
        require(args.keys().asSequence().all { it in tool.required || it in tool.optional } && tool.required.keys.all(args::has))
        (tool.required + tool.optional).forEach { (name, type) -> if (args.has(name)) {
            val value = args.get(name)
            require(when (type) { "string" -> value is String; "boolean" -> value is Boolean; "object" -> value is JSONObject;
                "integer" -> value is Number && value.toDouble().isFinite() && value.toDouble() == value.toInt().toDouble(); "number" -> value is Number && value.toDouble().isFinite(); else -> false })
        } }
    }
    private fun targetData(args: JSONObject) = JSONObject().apply { listOf("tripId", "dayId", "eventId", "from", "to").forEach { if (args.has(it)) put(it, args.get(it)) } }
    private fun mutationResult(result: MutationResult, data: JSONObject = JSONObject()): AgentToolResult = AgentToolResult(
        JSONObject().put("status", result.status.name).put("message", result.message).put("data", data.apply { result.entityId?.let { put("entityId", it) } }), failed = !result.accepted,
        actions = if (data.has("tripId")) listOf("open-trip") else emptyList())
    private fun journeyJson(view: DayJourneyView) = JSONObject().put("availability", view.availability.name).put("message", view.message).apply { view.journey?.let {
        put("journeyId", it.id).put("tripId", it.tripId).put("dayId", it.dayId).put("status", it.status.name)
            .put("expectedStopId", it.currentStop?.stopId ?: JSONObject.NULL).put("processed", it.outcomes.size).put("total", it.total)
    } }

    companion object {
        internal fun librarySource(conversation: Conversation): JSONObject? = conversation.tools.firstOrNull {
            it.call.name == "importLibraryDraft" && it.state == ConversationToolState.completed
        }?.result?.let(::JSONObject)?.optJSONObject("data")

        private val DRAFT_ACTIONS = listOf("preview-trip-draft", "adopt-trip-draft", "resize-trip-draft", "move-trip-draft-event", "choose-draft-cover")
        private fun fields(vararg names: String) = names.associateWith { "string" }
        private fun journeyFields() = fields("tripId", "dayId", "journeyId", "expectedStopId")
        private fun optional(args: JSONObject, key: String): String? = if (args.has(key) && !args.isNull(key)) args.getString(key) else null
        private fun payload(action: String, args: JSONObject) = JSONObject(args.toString()).put("action", action)
        private fun waiting(request: AgentSystemRequest) = AgentToolResult(JSONObject().put("status", "waiting_user").put("request", request.json()), request)
        private fun success(data: JSONObject, actions: List<String> = emptyList()) = AgentToolResult(JSONObject().put("status", "completed").put("data", data), actions = actions)
        private fun failure(code: String, message: String) = AgentTools.failure(code, message)
        fun artifactJson(ref: ArtifactRef) = JSONObject().put("localId", ref.localId).put("contentUri", ref.contentUri).put("mimeType", ref.mimeType).put("displayName", ref.displayName)
        private fun readArtifact(value: JSONObject) = ArtifactRef(value.getString("localId"), value.getString("contentUri"), value.getString("mimeType"), value.getString("displayName"))
        private fun currentInput(value: PreparedNavigation): NavigationInput = when (value) {
            is PreparedNavigation.Ready -> value.request.input
            is PreparedNavigation.Stale -> value.current
            is PreparedNavigation.Unsupported -> value.input
            is PreparedNavigation.NeedsCoordinates -> NavigationInput(value.stops, emptyList())
        }
        private fun inputJson(input: NavigationInput) = JSONObject().put("stops", JSONArray(input.orderedStops.map { stop -> JSONObject()
            .put("stopId", stop.stopId).put("locationId", stop.locationId).put("coordinate", stop.coordinate?.let { JSONArray(listOf(it.longitude, it.latitude)) } ?: JSONObject.NULL) }))
            .put("legs", JSONArray(input.legs.map { JSONObject().put("mode", it.mode).put("transitPreference", it.transitPreference) }))
        private fun preparedJson(value: PreparedNavigation): JSONObject = JSONObject().put("status", when (value) {
            is PreparedNavigation.Ready -> "prepared"
            is PreparedNavigation.NeedsCoordinates -> "needs_coordinates"
            is PreparedNavigation.Stale -> "stale"
            is PreparedNavigation.Unsupported -> "unsupported"
        }).apply { when (value) {
            is PreparedNavigation.Ready -> put("package", value.request.packageName).put("input", inputJson(value.request.input))
            is PreparedNavigation.Unsupported -> put("reason", value.reason.name)
            is PreparedNavigation.NeedsCoordinates -> put("missingStopIds", JSONArray(value.stops.filter { it.coordinate == null }.map { it.stopId }))
            is PreparedNavigation.Stale -> Unit
        } }
    }
}

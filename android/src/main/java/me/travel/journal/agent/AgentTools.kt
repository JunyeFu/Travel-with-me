package me.travel.journal.agent

import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.ArtifactSystemResult
import me.travel.journal.services.AmapPlace
import me.travel.journal.services.AmapRoadFacts
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

enum class AgentSystemKind { photo, configuration, confirmation, page, place, road, guide, workspace, artifact, backupExport, icon, connectionTest, navigation }

/** Only the native host supplies these receipts; none is a model tool argument. */
sealed interface AgentNativeResult {
    data object Completed : AgentNativeResult
    data object Confirmed : AgentNativeResult
    data object Opened : AgentNativeResult
    data object Cancelled : AgentNativeResult
    data class PlaceSelected(val place: AmapPlace) : AgentNativeResult
    data class RoadQueried(val facts: AmapRoadFacts) : AgentNativeResult
    data class GuideExtracted(val resultJson: String) : AgentNativeResult
    data class TripDraftAccepted(val adoptedDurations: Set<String>) : AgentNativeResult
    data class ArtifactFinished(val result: ArtifactSystemResult) : AgentNativeResult
    data class NavigationFinished(val outcome: AgentLaunchOutcome) : AgentNativeResult
    data class IconSelected(val iconId: String) : AgentNativeResult
    data class Failed(val message: String) : AgentNativeResult
}
enum class AgentLaunchOutcome { launched, appUnavailable, notReady }

enum class AgentConnectionOutcome { connected, initialized, authorized, cancelled, notConfigured, needsInput, failed }
enum class AgentWorkspaceOperation { importJson, restoreCore, fullRestore, recoverFull }
enum class AgentWorkspaceOutcome { applied, cancelled, failed }

/** Actual terminal results owned by the native route after the original execution has ended. */
sealed interface AgentHandoffReceipt {
    data class ConnectionTestFinished(val provider: Provider, val outcome: AgentConnectionOutcome) : AgentHandoffReceipt
    data class WorkspaceFinished(val operation: AgentWorkspaceOperation, val outcome: AgentWorkspaceOutcome) : AgentHandoffReceipt
}

/** UI request data only. Opening a page/picker always belongs to the native host. */
data class AgentSystemRequest(
    val conversationId: String, val runId: String, val toolCallId: String, val effectId: String,
    val kind: AgentSystemKind, val sourceRoute: String,
    val sessionId: String? = null, val provider: Provider? = null,
    val restored: Boolean = false,
    val payloadJson: String = "{}",
) {
    internal fun json() = JSONObject().put("conversationId", conversationId).put("runId", runId)
        .put("toolCallId", toolCallId).put("effectId", effectId).put("kind", kind.name)
        .put("sourceRoute", sourceRoute).put("payload", JSONObject(payloadJson)).apply {
            sessionId?.let { put("sessionId", it) }; provider?.let { put("provider", it.name) }
        }

    internal companion object {
        fun read(json: JSONObject) = AgentSystemRequest(json.getString("conversationId"), json.getString("runId"),
            json.getString("toolCallId"), json.getString("effectId"), AgentSystemKind.valueOf(json.getString("kind")),
            json.getString("sourceRoute"), json.optString("sessionId").takeIf { it.isNotEmpty() },
            json.optString("provider").takeIf { it.isNotEmpty() }?.let(Provider::valueOf), restored = true,
            payloadJson = json.optJSONObject("payload")?.toString() ?: "{}")
    }
}

internal data class AgentToolResult(val json: JSONObject, val waiting: AgentSystemRequest? = null, val failed: Boolean = false,
    val handoff: Boolean = false, val actions: List<String> = emptyList())

/** The finite A02 tool set. All mutations use the same Actions as manual editing. */
internal class AgentTools(
    private val workspace: WorkspaceActions, private val assessment: DayPlanService,
    private val media: MediaActions, private val credentials: CredentialStore,
    private val registry: ToolRegistry? = null,
) {
    suspend fun execute(name: String, raw: String, context: ConversationContext, request: AgentSystemRequest): AgentToolResult {
        val tokener = JSONTokener(raw)
        val args = tokener.nextValue() as? JSONObject ?: throw IllegalArgumentException()
        require(tokener.nextClean() == '\u0000')
        if (registry?.handles(name) == true) return registry.execute(name, args, context, request)
        return when (name) {
            "listTrips" -> {
                fields(args, emptySet())
                val current = workspace.store.snapshot() ?: return failure("workspace_unavailable", "请先恢复工作区")
                val trips = current.getJSONArray("trips")
                success(JSONObject().put("trips", JSONArray().apply {
                    for (i in 0 until trips.length()) {
                        val trip = trips.getJSONObject(i)
                        put(JSONObject().put("id", trip.getString("id")).put("title", trip.getString("title"))
                            .put("city", trip.optString("city")))
                    }
                }))
            }
            "getDayAssessment" -> {
                fields(args, emptySet())
                val tripId = context.tripId ?: return failure("trip_required", "全局任务请先选择具体行程和日期")
                success(assessment.evaluateDay(tripId, context.dayId).toJson())
            }
            "setCurrentEventStay" -> {
                fields(args, setOf("minMinutes", "maxMinutes"))
                val min = minutes(args, "minMinutes"); val max = minutes(args, "maxMinutes")
                require(min <= max)
                val tripId = context.tripId ?: return failure("trip_required", "全局任务请先选择具体行程")
                val dayId = context.dayId ?: return failure("day_required", "请先选择当前日期")
                val eventId = context.eventId ?: return failure("event_required", "请先选择要修改的事件")
                val result = workspace.updateEvent(tripId, dayId, eventId,
                    JSONObject().put("visit", JSONObject().put("min", min).put("max", max)))
                val json = JSONObject().put("status", result.status.name).put("message", result.message)
                    .put("tripId", context.tripId).put("dayId", dayId).put("eventId", eventId)
                    .put("minMinutes", min).put("maxMinutes", max)
                AgentToolResult(json, failed = !result.accepted)
            }
            "requestPhotoSelection" -> {
                fields(args, emptySet())
                val session = media.beginPhotoSelection(MediaTarget.Attachment(request.effectId), request.sourceRoute,
                    MediaOwner(request.conversationId, request.runId))
                waiting(request.copy(kind = AgentSystemKind.photo, sessionId = session.request.id))
            }
            "requestServiceConfiguration" -> {
                fields(args, setOf("provider"))
                val provider = Provider.valueOf(args.getString("provider"))
                if (credentials.states.value[provider] == CredentialState.Configured) configured(provider)
                else waiting(request.copy(kind = AgentSystemKind.configuration, provider = provider))
            }
            else -> failure("unknown_tool", "该工具未注册")
        }
    }

    suspend fun completed(request: AgentSystemRequest, native: AgentNativeResult = AgentNativeResult.Completed): AgentToolResult {
        if (registry != null && (request.kind !in setOf(AgentSystemKind.photo, AgentSystemKind.configuration) || request.payloadJson != "{}"))
            return registry.completed(request, native)
        require(native == AgentNativeResult.Completed)
        return when (request.kind) {
        AgentSystemKind.configuration -> {
            val provider = requireNotNull(request.provider)
            require(credentials.states.value[provider] == CredentialState.Configured) { "尚未完成服务配置" }
            configured(provider)
        }
        AgentSystemKind.photo -> {
            val session = media.current(requireNotNull(request.sessionId))
            require(session != null && session.request.id == request.sessionId &&
                session.request.owner == MediaOwner(request.conversationId, request.runId) &&
                session.request.target == MediaTarget.Attachment(request.effectId) &&
                session.request.sourceRoute == request.sourceRoute && session.phase == MediaPhase.Prepared &&
                !session.resultAssetId.isNullOrBlank()) { "照片尚未完成，或已不属于当前任务" }
            success(JSONObject().put("sessionId", session.request.id).put("assetId", session.resultAssetId)
                .put("state", "prepared"))
        }
        else -> throw IllegalArgumentException("该原生请求未接入当前注册表")
        }
    }

    fun cancel(request: AgentSystemRequest): MutationResult = if (registry != null && request.payloadJson != "{}") registry.cancel(request) else if (request.kind == AgentSystemKind.photo) {
        val session = request.sessionId?.let(media::current)
        if (session != null && session.request.owner == MediaOwner(request.conversationId, request.runId) &&
            session.request.target == MediaTarget.Attachment(request.effectId)) media.cancel(session.request.id)
        else MutationResult(MutationStatus.unchanged)
    } else MutationResult(MutationStatus.unchanged)

    fun definitionsForRun(): JSONArray = registry?.definitions() ?: definitions()

    private fun fields(args: JSONObject, allowed: Set<String>) {
        require(args.keys().asSequence().toSet() == allowed)
    }
    private fun minutes(args: JSONObject, key: String): Int {
        val value = args.get(key)
        require(value is Number && value.toDouble().isFinite() && value.toDouble() == value.toInt().toDouble() && value.toInt() >= 0)
        return value.toInt()
    }
    private fun configured(provider: Provider) = success(JSONObject().put("provider", provider.name).put("configured", true))
    private fun waiting(request: AgentSystemRequest) = AgentToolResult(JSONObject().put("status", "waiting_user").put("request", request.json()), request)

    companion object {
        fun success(data: JSONObject) = AgentToolResult(JSONObject().put("status", "completed").put("data", data))
        fun failure(code: String, message: String) = AgentToolResult(JSONObject().put("status", "failed")
            .put("code", code).put("message", message), failed = true)

        fun definitions(): JSONArray = JSONArray().apply {
            fun tool(name: String, description: String, properties: JSONObject = JSONObject()) {
                put(JSONObject().put("type", "function").put("function", JSONObject().put("name", name)
                    .put("description", description).put("parameters", JSONObject().put("type", "object")
                        .put("properties", properties).put("required", JSONArray(properties.keys().asSequence().toList()))
                        .put("additionalProperties", false))))
            }
            tool("listTrips", "读取本机真实行程列表")
            tool("getDayAssessment", "读取当前所选行程和日期的真实评估；没有日期时返回day_required，不代选日期")
            tool("setCurrentEventStay", "修改当前所选事件的停留分钟范围并保存；不得代选其他事件",
                JSONObject().put("minMinutes", JSONObject().put("type", "integer").put("minimum", 0))
                    .put("maxMinutes", JSONObject().put("type", "integer").put("minimum", 0)))
            tool("requestPhotoSelection", "等待用户通过本机相册选择并裁剪一张附件；不会自动改正式封面")
            tool("requestServiceConfiguration", "等待用户通过原生安全表单配置服务；只返回配置状态，不索取或返回密钥",
                JSONObject().put("provider", JSONObject().put("type", "string").put("enum", JSONArray(Provider.entries.map { it.name }))))
        }
    }
}

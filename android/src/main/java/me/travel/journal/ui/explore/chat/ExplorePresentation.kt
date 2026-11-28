package me.travel.journal.ui.explore.chat

import me.travel.journal.data.*
import me.travel.journal.dayClock
import me.travel.journal.agent.AgentProgress
import me.travel.journal.agent.AgentPhase
import me.travel.journal.agent.AgentCardTarget
import me.travel.journal.objects
import me.travel.journal.application.DayPlanService
import kotlin.math.abs
import kotlin.math.ceil
import org.json.JSONObject

enum class ExploreCardKind { trip, draft, candidate, change, cover, detail, transport, assessment, file, navigation, settings, confirmation, status }
data class ExploreField(val label: String, val value: String, val assessmentMetric: Boolean = false)
data class ExploreCardContent(val kind: ExploreCardKind, val title: String, val fields: List<ExploreField>,
    val assetId: String? = null, val assessmentStatus: String? = null)
fun exploreAvatar(profile: JSONObject?): String? = profile.profileAvatarAssetId()

/** Re-read the same actual IDs; an old saved latest=true is not a current assessment. Archive data stays intact. */
fun currentAssessmentCard(card: ConversationCard, service: DayPlanService): ConversationCard {
    val root = JSONObject(card.dataJson)
    val data = root.optJSONObject("data") ?: return card
    if (data.isNull("tripId")) return card
    val value = service.evaluateDay(data.getString("tripId"), if (data.isNull("dayId")) null else data.getString("dayId"))
    val visibleData = value.toJson().put("dayNumber", value.dayNumber ?: JSONObject.NULL)
    return card.copy(dataJson = JSONObject().put("status", "completed").put("data", visibleData).toString())
}
sealed interface ExploreEntry {
    val id: String
    data class Message(val value: ConversationMessage) : ExploreEntry { override val id = "message:" + value.id }
    data class Card(val value: ConversationCard) : ExploreEntry { override val id = "card:" + value.id }
}

internal fun Conversation.photoAttachmentRuns(): Set<String> = messages.asSequence()
    .filter { it.id == "native-action:${it.runId}" && it.toolCalls.any { call -> call.name == "requestPhotoSelection" } }
    .map { it.runId }.toSet()

/** Protocol-only messages/reasoning never become visible bubbles. Cards stay beside their originating call. */
fun exploreEntries(conversation: Conversation): List<ExploreEntry> {
    val result = mutableListOf<ExploreEntry>()
    val emitted = mutableSetOf<String>()
    val attachmentRuns = conversation.photoAttachmentRuns()
    val cancelled = conversation.runs.filter { it.id in attachmentRuns && it.state == ConversationRunState.cancelled }.map { it.id }.toSet()
    val cards = conversation.cards.filter { it.runId !in cancelled }
    conversation.messages.filter {
        it.role != ConversationRole.tool && !(it.role == ConversationRole.user && it.runId in attachmentRuns)
    }.forEach { message ->
        if (message.text.isNotBlank()) result += ExploreEntry.Message(message)
        if (message.role == ConversationRole.assistant) message.toolCalls.forEach { call ->
            cards.filter { it.runId == message.runId && it.id == "${message.runId}:${call.id}" }.forEach {
                result += ExploreEntry.Card(it); emitted += it.id
            }
        }
    }
    cards.filter { it.id !in emitted }.forEach { result += ExploreEntry.Card(it) }
    return result
}

fun visibleStream(conversation: Conversation, progress: AgentProgress?): String = progress?.text.orEmpty().takeIf {
    progress?.phase == AgentPhase.receiving && it.isNotEmpty() && conversation.messages.none { message ->
        message.runId == progress.runId && message.role == ConversationRole.assistant && message.text == it
    }
}.orEmpty()

fun exploreCardContent(conversation: Conversation, card: ConversationCard,
    draftView: AgentCardTarget? = null, adoptedTrip: JSONObject? = null): ExploreCardContent {
    val tool = conversation.tools.firstOrNull { it.runId == card.runId && "${it.runId}:${it.call.id}" == card.id }
    val call = tool?.call
        ?: conversation.messages.filter { it.runId == card.runId }.flatMap { it.toolCalls }.firstOrNull { "${card.runId}:${it.id}" == card.id }
    val name = call?.name.orEmpty()
    val root = JSONObject(card.dataJson)
    val data = root.optJSONObject("data") ?: root
    val draft = draftView?.draftJson?.let(::JSONObject) ?: data.optJSONObject("draft")
    val request = root.optJSONObject("request")
    val fields = mutableListOf<ExploreField>()
    fun text(key: String): String? = if (data.isNull(key)) null else data.opt(key)?.toString()?.takeIf { it.isNotBlank() }
    fun add(label: String, key: String) { text(key)?.let { fields += ExploreField(label, it) } }
    val kind = when {
        request?.optString("kind") == "confirmation" -> ExploreCardKind.confirmation
        draft != null -> ExploreCardKind.draft
        data.has("adoptedDraftId") -> ExploreCardKind.trip
        name in setOf("evaluateDay", "getDayAssessment") -> ExploreCardKind.assessment
        data.has("artifact") || name in setOf("exportWorkspace", "renderLongImage", "saveArtifact", "shareArtifact", "exportFullBackup") -> ExploreCardKind.file
        name.contains("Navigation") || name.contains("DayRoute") || name.contains("Journey") || name in setOf("nextLeg", "launchNextLeg", "markStopVisited", "skipStop", "endDayJourney") -> ExploreCardKind.navigation
        name in setOf("requestCoverPhoto", "requestProfilePhoto", "requestPhotoSelection", "beginCoverCrop", "removeTripCover") -> ExploreCardKind.cover
        name in setOf("requestPlaceBinding", "suggestPlaces", "resolvePlace") -> ExploreCardKind.candidate
        name in setOf("setLegMode", "queryRoutes", "updateDayPlan") -> ExploreCardKind.transport
        name in setOf("upsertCustomInfo", "removeCustomInfo", "requestIcon") -> ExploreCardKind.detail
        name in setOf("createTrip", "getTrip", "listTrips", "selectTrip") -> ExploreCardKind.trip
        name in setOf("extractGuide") -> ExploreCardKind.draft
        name.contains("Profile") || name.contains("Provider") || name.contains("Settings") || name in setOf("testConnection", "requestServiceConfiguration", "setNavigationMode", "updateDisplayPreferences") -> ExploreCardKind.settings
        name.startsWith("update") || name.startsWith("add") || name.startsWith("remove") || name in setOf("moveEvent", "setCurrentEventStay", "deleteTrip") -> ExploreCardKind.change
        else -> ExploreCardKind.status
    }
    val assessmentStatus = data.optString("status").takeIf {
        kind == ExploreCardKind.assessment && data.optString("availability") == "available" &&
            data.optBoolean("latest") && it in setOf("within-window", "possible-overrun", "overrun")
    }
    val hasConflicts = (data.optJSONArray("conflicts")?.length() ?: 0) > 0
    val title = when (kind) {
        ExploreCardKind.trip -> adoptedTrip?.getString("title") ?: text("title") ?: "行程"
        ExploreCardKind.draft -> draft?.getString("title") ?: "行程文本"
        ExploreCardKind.candidate -> if (name == "requestPlaceBinding" && data.has("placeName")) "地点已绑定" else "地点候选"
        ExploreCardKind.change -> "行程变更"
        ExploreCardKind.cover -> if (name == "requestPhotoSelection") "照片附件" else "照片"
        ExploreCardKind.detail -> "自定义详情"
        ExploreCardKind.transport -> "停留与交通"
        ExploreCardKind.assessment -> {
            val verdict = when (assessmentStatus) {
                "within-window" -> if (hasConflicts) "终点可按时抵达" else "时间安排合理"
                "possible-overrun" -> "可能超时"
                "overrun" -> "超时"
                else -> "时间评估"
            }
            val day = data.optInt("dayNumber")
            if (day > 0 && assessmentStatus != null) "Day $day · $verdict" else verdict
        }
        ExploreCardKind.file -> "行程文件"
        ExploreCardKind.navigation -> "高德路线"
        ExploreCardKind.settings -> "设置"
        ExploreCardKind.confirmation -> "确认操作"
        ExploreCardKind.status -> "操作结果"
    }
    val status = when (tool?.state) {
        ConversationToolState.needs_verification -> "needs_verification"
        ConversationToolState.started -> if (conversation.runs.any { it.id == card.runId && it.state == ConversationRunState.needs_verification }) "needs_verification" else "started"
        ConversationToolState.cancelled -> "cancelled"
        ConversationToolState.failed -> "failed"
        else -> root.optString("status", card.state)
    }
    val label = when (status) {
        "waiting_user" -> "等待你的操作"
        "started" -> "正在处理"
        "needs_verification" -> "结果待核实"
        "applied" -> "已保存"
        "unchanged" -> "内容未变"
        "savedToFile" -> "已保存到文件位置"
        "savedToAlbum" -> "已保存到相册"
        "launched" -> "已打开"
        "prepared" -> "已准备，待你确认"
        "cancelled" -> "已取消"
        "failed", "save_failed", "invalid_input" -> root.optString("message").ifBlank { "操作未完成" }
        else -> if (status == "completed" && name == "requestPhotoSelection" && text("assetId") != null) "已添加照片"
            else root.optString("message").ifBlank { "已返回结果" }
    }
    if (status in setOf("started", "needs_verification", "cancelled")) {
        fields += ExploreField("状态", label)
    } else if (status in setOf("failed", "save_failed", "invalid_input")) {
        fields += ExploreField("结果", root.optString("message").ifBlank { "本次操作未完成" })
    } else if (kind == ExploreCardKind.assessment) {
        if (assessmentStatus == null || hasConflicts) add("结果", "summary")
        if (assessmentStatus != null) {
            data.optJSONArray("completionSeconds")?.let {
                val earliest = dayClock(it.getDouble(0))
                val latest = dayClock(it.getDouble(1))
                fields += ExploreField("预计结束", if (earliest == latest) earliest else "$earliest–$latest", assessmentMetric = true)
            }
            data.opt("deadlineSeconds")?.takeIf { it is Number }?.let {
                fields += ExploreField("目标结束", dayClock((it as Number).toDouble()), assessmentMetric = true)
            }
            data.optJSONArray("marginSeconds")?.let {
                val lo = it.getDouble(0); val hi = it.getDouble(1)
                fields += (when {
                    lo >= 0 -> ExploreField("可用余量", durationRange(lo, hi))
                    hi < 0 -> ExploreField("超时区间", durationRange(abs(hi), abs(lo)))
                    else -> ExploreField("余量／超时", "最多超时${duration(abs(lo))}，最多余量${duration(hi)}")
                }).copy(assessmentMetric = true)
            }
        } else data.optJSONArray("missing")?.let { items -> for (i in 0 until items.length()) fields += ExploreField("待补", items.getString(i)) }
        if (fields.isEmpty()) fields += ExploreField("结果", card.text)
    } else {
        fields += ExploreField("状态", when (data.optString("savedDestination")) {
            "savedToAlbum" -> "已保存到相册"
            "savedToFile" -> "已保存到文件位置"
            else -> label
        })
        draft?.optJSONArray("days")?.let { items -> for (i in 0 until items.length()) {
            val day = items.getJSONObject(i)
            fields += ExploreField(day.getString("title"), "${day.getJSONArray("events").length()}项活动")
        } }
        draft?.getJSONArray("unscheduled")?.length()?.takeIf { it > 0 }?.let { fields += ExploreField("未排期", "${it}项活动") }
        if (kind == ExploreCardKind.navigation) {
            val state = data.optString("status")
            fields += ExploreField("路线", when (state) {
                "prepared" -> "路线已准备"
                "needs_coordinates" -> "地点坐标待核实"
                "stale" -> "路线已变更，请重新准备"
                "unsupported" -> if (data.optString("reason") == "ViaPointsNotVerified") "途经点预填尚未验证" else "当前路线需逐站准备"
                else -> root.optString("message").ifBlank { label }
            })
        }
        if (kind != ExploreCardKind.trip) add("名称", "title")
        add("名字", "name"); add("型号", "modelId"); add("交通耗时（秒）", "seconds")
        if (kind == ExploreCardKind.candidate) { add("地点", "placeName"); add("城市", "city"); add("地址", "address") }
        data.optJSONObject("info")?.let { info -> fields += ExploreField(info.getString("name"), info.getString("value")) }
        text("provider")?.let { fields += ExploreField("服务", when (it) { "AMapWeb" -> "高德地点与路线"; "AMapSdk" -> "高德地图"; else -> it }) }
        if (data.has("configured")) fields += ExploreField("配置", if (data.getBoolean("configured")) "已配置" else "未配置")
        text("configurationState")?.let { fields += ExploreField("配置", when (it) { "Configured" -> "已配置"; "NotConfigured" -> "未配置"; "RequiresConfiguration" -> "需要重新配置"; else -> it }) }
        add("最短停留（分钟）", "minMinutes"); add("最长停留（分钟）", "maxMinutes")
        data.optJSONArray("trips")?.let { items -> for (i in 0 until items.length()) items.optJSONObject(i)?.let { fields += ExploreField("行程", it.optString("title")) } }
        data.optJSONArray("days")?.let { items -> for (i in 0 until items.length()) items.optJSONObject(i)?.let { fields += ExploreField(it.optString("title"), "${it.optJSONArray("events")?.length() ?: 0}项活动") } }
        data.optJSONObject("exportScope")?.let { fields += ExploreField("导出范围", it.getString("label")) }
        add("文件类型", "fileType")
        data.optJSONObject("artifact")?.let { fields += ExploreField("文件", it.getString("displayName")) }
    }
    if (adoptedTrip != null) {
        fun showActivities(label: String, events: org.json.JSONArray) {
            fields += ExploreField(label, objects(events).joinToString("、") { it.getString("title") }.ifBlank { "暂无活动" })
        }
        objects(adoptedTrip.getJSONArray("days")).forEach { showActivities(it.getString("title"), it.getJSONArray("events")) }
        adoptedTrip.getJSONArray("unscheduled").takeIf { it.length() > 0 }?.let { showActivities("未排期", it) }
    }
    val asset = if (draftView != null) draftView.draftCoverAssetId else text("coverAssetId") ?: text("assetId")
    return ExploreCardContent(kind, title, fields, asset, assessmentStatus)
}

private fun durationRange(lo: Double, hi: Double): String {
    if (lo == hi) return duration(lo)
    val lower = ceil(lo).toLong()
    val upper = ceil(hi).toLong()
    return if (lower % 60 == 0L && upper % 60 == 0L) "${lower / 60}–${upper / 60} 分钟"
    else "${duration(lo)}–${duration(hi)}"
}
private fun duration(seconds: Double): String {
    val value = ceil(abs(seconds)).toLong()
    return if (value % 60 == 0L) "${value / 60}分钟" else "${value / 60}分${value % 60}秒"
}

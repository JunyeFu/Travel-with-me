package me.travel.journal.ui.explore.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.AssetStore
import me.travel.journal.data.ConversationCard
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.ui.components.*
import me.travel.journal.ui.itinerary.ItineraryIcons
import me.travel.journal.ui.media.MediaPage
import me.travel.journal.ui.media.MediaPreviewLabels
import me.travel.journal.numberText
import me.travel.journal.ui.library.DraftOverview
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

/** Native Root slot must use its existing secure/place/road/file/navigation pages for the remaining kinds. */
@Composable
fun ExploreNativeHost(activity: ComponentActivity, model: ExploreViewModel, request: AgentSystemRequest,
    registry: ToolRegistry, media: MediaActions, deepSeek: DeepSeekClient, modelId: String, workspaceBusy: Boolean,
    onClose: () -> Unit,
    assets: AssetStore? = null,
    externalHost: @Composable (request: AgentSystemRequest, receipt: suspend (AgentNativeResult) -> MutationResult,
        claimIO: suspend () -> MutationResult, stop: suspend () -> MutationResult) -> Unit) {
    val scope = rememberCoroutineScope()
    var message by remember(request.effectId) { mutableStateOf("") }
    var busy by remember(request.effectId) { mutableStateOf(false) }
    val s = model.state
    val latestGate by rememberUpdatedState(workspaceBusy)
    suspend fun receipt(value: AgentNativeResult): MutationResult = if (latestGate)
        MutationResult(MutationStatus.invalid_input, "工作区替换中，旧操作不再执行") else model.completeHost(request, modelId, value)
    suspend fun claimIO(): MutationResult {
        if (latestGate) return MutationResult(MutationStatus.invalid_input, "工作区替换中，旧操作不再执行")
        val claimed = model.claimHostIO(request, modelId)
        if (claimed.status == MutationStatus.applied && latestGate) {
            model.completeHost(request, modelId, AgentNativeResult.Failed("工作区替换期间未启动原生查询"))
            return MutationResult(MutationStatus.invalid_input, "工作区替换中，旧操作不再执行")
        }
        return claimed
    }
    fun finish(value: AgentNativeResult) {
        if (busy || latestGate) return
        busy = true
        scope.launch { try {
            val result = receipt(value)
            if (result.accepted) onClose() else message = result.message
        } finally { busy = false } }
    }
    if (workspaceBusy) {
        WarmFormPage("正在替换工作区") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        return
    }
    if (s.host != request) {
        WarmFormPage("操作已结束", actions = { WarmActionButton("返回会话", onClose, Modifier.fillMaxWidth()) }) {
            if (s.message.isNotBlank()) Text(s.message, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    if (s.nativeReceiptPending) {
        WarmFormPage("正在保存操作结果") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        return
    }
    if (request.kind == AgentSystemKind.photo && s.mediaClosePending) {
        WarmFormPage("照片处理已完成", onBack = { finish(AgentNativeResult.Completed) }, actions = {
            WarmActionButton("完成并返回会话", { finish(AgentNativeResult.Completed) }, Modifier.fillMaxWidth(), enabled = !busy)
        }) {
            if (s.message.isNotBlank()) Text(s.message, style = MaterialTheme.typography.bodyLarge)
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        }
        return
    }
    when (request.kind) {
        AgentSystemKind.photo -> MediaPage(activity, media, requireNotNull(request.sessionId),
            labels = { photo -> MediaPreviewLabels(if (photo.target is MediaTarget.DraftCover) "草稿封面" else "照片", "") },
            onCancelled = { finish(AgentNativeResult.Cancelled) },
            onFinished = { finish(AgentNativeResult.Completed) })
        AgentSystemKind.confirmation -> {
            val payload = remember(request.payloadJson) { JSONObject(request.payloadJson) }
            if (payload.optString("action") == "adoptTripDraft") {
                val draft = remember(request.effectId) { registry.tripDraftDetailsFor(request) }
                var durations by rememberSaveable(request.effectId) { mutableStateOf(emptyList<String>()) }
                WarmFormPage("确认行程草稿", onBack = { finish(AgentNativeResult.Cancelled) }, actions = {
                    WarmActionButton("采用行程", { finish(AgentNativeResult.TripDraftAccepted(durations.toSet())) }, Modifier.fillMaxWidth(), enabled = !busy)
                    WarmActionButton("取消", { finish(AgentNativeResult.Cancelled) }, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.text)
                }) {
                    DraftCoverPreview(draft.coverAssetId, assets)
                    TripDraftContent(draft.draft, durations.toSet(), { id, checked -> durations = if (checked) durations + id else durations - id }, !busy)
                    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
                }
            } else externalHost(request, ::receipt, ::claimIO, { model.cancelHost(request) })
        }
        AgentSystemKind.guide -> {
            val payload = remember(request.payloadJson) { JSONObject(request.payloadJson) }
            WarmFormPage("提取行程文本", onBack = {
                scope.launch { val result = model.cancelGuide(request, modelId); if (result.accepted) onClose() else message = result.message }
            }, actions = {
                WarmActionButton(if (s.guideReceiving) "正在提取" else "提取为草稿", { model.extractGuide(request, modelId, deepSeek) },
                    Modifier.fillMaxWidth(), enabled = !s.guideReceiving && !busy)
                WarmActionButton("取消", {
                    scope.launch { val result = model.cancelGuide(request, modelId); if (result.accepted) onClose() else message = result.message }
                }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
            }) {
                Text(payload.getString("guide"), style = MaterialTheme.typography.bodyLarge)
                if (s.guideReceiving) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (s.message.isNotBlank()) Text(s.message, color = MaterialTheme.colorScheme.error)
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
        AgentSystemKind.icon -> WarmFormPage("选择图标", onBack = { finish(AgentNativeResult.Cancelled) }) {
            ItineraryIcons.customItems.forEach { item ->
                ListItem(headlineContent = { Text(item.label) }, leadingContent = { Icon(item.vector, null) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !busy) { finish(AgentNativeResult.IconSelected(item.id)) })
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        }
        AgentSystemKind.configuration, AgentSystemKind.page, AgentSystemKind.place, AgentSystemKind.road,
        AgentSystemKind.workspace, AgentSystemKind.artifact, AgentSystemKind.backupExport,
        AgentSystemKind.connectionTest, AgentSystemKind.navigation -> externalHost(request, ::receipt,
            ::claimIO, { model.cancelHost(request) })
    }
}

@Composable
internal fun ExploreDraftPage(card: ConversationCard, target: AgentCardTarget?, model: ExploreViewModel, assets: AssetStore,
    example: Boolean, request: AgentSystemRequest?, onRequest: (AgentSystemRequest) -> Unit, onBack: () -> Unit) {
    val draft = target?.draftJson?.let(::JSONObject)
    var editing by rememberSaveable(card.id) { mutableStateOf<String?>(null) }
    var showActivities by rememberSaveable(card.id) { mutableStateOf(false) }
    val canEdit = !model.state.busy && request == null
    fun available(action: String) = canEdit && model.cardTarget(card, action) != null
    val preferences = LocalDisplayPreferences.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        WarmCenteredTopBar("调整草稿", onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
            if (draft == null) Text("原草稿已不存在")
            else {
                DraftOverview(draft, assets, target?.draftCoverAssetId, example,
                    onCover = if (available("choose-draft-cover")) ({ model.chooseDraftCover(card) }) else null)
                if ("resize-trip-draft" in card.knownActions) WarmActionButton("调整天数", { editing = "days" },
                    Modifier.fillMaxWidth(), enabled = available("resize-trip-draft"), style = WarmActionStyle.tonal)
                if ("move-trip-draft-event" in card.knownActions) WarmActionButton("移动活动", { editing = "move" },
                    Modifier.fillMaxWidth(), enabled = available("move-trip-draft-event"), style = WarmActionStyle.tonal)
                WarmActionButton(if (showActivities) "收起活动" else "查看活动", { showActivities = !showActivities },
                    Modifier.fillMaxWidth(), style = WarmActionStyle.text)
                if (showActivities) TripDraftContent(draft, emptySet(), null, false, showTitle = false)
                WarmActionButton("确认创建", { model.adoptDraft(card) }, Modifier.fillMaxWidth(),
                    enabled = available("adopt-trip-draft"))
                if (request != null) WarmActionButton(nativeRequestLabel(request.kind), { onRequest(request) }, Modifier.fillMaxWidth(),
                    enabled = !model.state.busy, style = WarmActionStyle.tonal)
                WarmActionButton("继续对话", onBack, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
                if (model.state.message.isNotBlank()) Text(model.state.message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (draft != null) when (editing) {
        "days" -> ResizeDraftDialog(draft, { editing = null }) { days -> editing = null; model.resizeDraft(card, days) }
        "move" -> MoveDraftEventDialog(draft, { editing = null }) { eventId, dayId -> editing = null; model.moveDraftEvent(card, eventId, dayId) }
    }
}

@Composable
private fun DraftCoverPreview(assetId: String?, assets: AssetStore?) {
    if (assetId != null && assets != null) {
        Text("草稿封面", style = MaterialTheme.typography.titleSmall)
        ExploreAsset(assetId, assets, Modifier.fillMaxWidth().aspectRatio(18f / 7f))
    }
}

@Composable
private fun TripDraftContent(draft: JSONObject, durations: Set<String>, onDuration: ((String, Boolean) -> Unit)?, enabled: Boolean,
    showTitle: Boolean = true) {
    if (showTitle) Text(draft.getString("title"), style = MaterialTheme.typography.titleSmall)
    val days = draft.getJSONArray("days")
    for (index in 0 until days.length()) {
        val day = days.getJSONObject(index)
        WarmCard {
            Text(day.getString("title"), style = MaterialTheme.typography.titleSmall)
            val events = day.getJSONArray("events")
            for (i in 0 until events.length()) TripDraftEvent(draft, events.getJSONObject(i), durations, onDuration, enabled)
        }
    }
    draft.optJSONArray("unscheduled")?.let { events -> if (events.length() > 0) WarmCard {
        Text("未排期", style = MaterialTheme.typography.titleSmall)
        for (i in 0 until events.length()) TripDraftEvent(draft, events.getJSONObject(i), durations, onDuration, enabled)
    } }
}

@Composable
private fun TripDraftEvent(draft: JSONObject, event: JSONObject, durations: Set<String>, onDuration: ((String, Boolean) -> Unit)?, enabled: Boolean) {
    Text(event.getString("title"), style = MaterialTheme.typography.bodyLarge)
    if (!event.isNull("sourceQuote")) Text(event.getString("sourceQuote"), style = MaterialTheme.typography.bodySmall)
    val location = draft.getJSONObject("locations").optJSONObject(event.optString("locationId"))
    if (verifiedMapCoordinate(location) == null) Text("地点待匹配", style = MaterialTheme.typography.bodySmall)
    event.optJSONObject("sourceFacts")?.optJSONObject("duration")?.let { duration ->
        Text("停留候选 ${numberText(duration.get("min"))}–${numberText(duration.get("max"))}分钟", style = MaterialTheme.typography.bodyLarge)
        if (onDuration != null) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(event.getString("id") in durations, enabled, role = Role.Checkbox,
                onValueChange = { onDuration(event.getString("id"), it) })) {
            Checkbox(event.getString("id") in durations, null, enabled = enabled)
            Text("采用这项停留", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

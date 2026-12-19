package me.travel.journal.ui.explore.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.DialogPage
import me.travel.journal.agent.*
import me.travel.journal.application.ArtifactRef
import me.travel.journal.application.DayPlanService
import me.travel.journal.data.*
import me.travel.journal.objects
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreCard(conversation: Conversation, card: ConversationCard, model: ExploreViewModel, assets: AssetStore, assessment: DayPlanService,
    workspace: WorkspaceStore, requests: List<AgentSystemRequest>, enabled: Boolean,
    onTarget: (AgentCardTarget) -> Unit, onRequest: (AgentSystemRequest) -> Unit) {
    val receipt = remember(card.dataJson) { JSONObject(card.dataJson).optJSONObject("data") }
    val adoptedTripId = receipt?.takeIf { it.has("adoptedDraftId") }?.getString("tripId")
    val adoptedTrip = if (adoptedTripId == null) null else {
        val core by workspace.raw.collectAsState()
        remember(core, adoptedTripId) {
            workspace.snapshot()?.getJSONArray("trips")?.let(::objects)?.firstOrNull { it.getString("id") == adoptedTripId }
        }
    }
    val draft = if (receipt?.has("draft") == true) model.cardTarget(card, "preview-trip-draft") else null
    val stored = exploreCardContent(conversation, card, draft, adoptedTrip)
    val content = if (stored.kind == ExploreCardKind.assessment) {
        val core by assessment.changes.collectAsState()
        val current = remember(core, card.dataJson) { currentAssessmentCard(card, assessment) }
        exploreCardContent(conversation, current)
    } else stored
    var editing by rememberSaveable(card.id) { mutableStateOf<String?>(null) }
    val editTarget = editing?.let { model.cardTarget(card, it) }
    val png = if (receipt?.optString("fileType") == "PNG" && content.fields.any { it.label == "文件" }) {
        model.cardTarget(card, "preview-artifact")?.artifact?.takeIf { it.mimeType == "image/png" }
    } else null
    WarmCard {
        if (png != null) {
            ExplorePngSummary(png, receipt?.optJSONObject("exportScope")?.optString("label").orEmpty(),
                receipt?.optString("savedDestination"))
        } else {
            Text(content.title, style = MaterialTheme.typography.titleSmall)
            content.assetId?.let { ExploreAsset(it, assets, Modifier.width(112.dp).aspectRatio(18f / 7f)) }
            val (metrics, fields) = content.fields.partition(ExploreField::assessmentMetric)
            fields.forEach { field ->
                if (content.kind == ExploreCardKind.file && field.label == "文件") ExploreFileName(field.value)
                else WarmInfoRow(field.label, field.value)
            }
            if (metrics.isNotEmpty()) {
                val colors = MaterialTheme.colorScheme
                val valueColor = when (content.assessmentStatus) {
                    "within-window" -> colors.tertiary
                    "overrun" -> colors.error
                    "possible-overrun" -> colors.primary
                    else -> colors.onSurface
                }
                ExploreAssessmentMetrics(metrics, valueColor)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            card.knownActions.forEach { action ->
                val label = when (action) {
                    "open-trip" -> "查看行程"
                    "open-day" -> "查看时间评估"
                    "open-map" -> "查看地图"
                    "preview-artifact" -> "预览"
                    "save-artifact" -> if (receipt?.optJSONObject("artifact")?.optString("mimeType") == "image/png") "保存图片" else "保存"
                    "share-artifact" -> "分享"
                    "preview-trip-draft" -> "调整安排"
                    "adopt-trip-draft" -> "采用草稿"
                    "resize-trip-draft" -> "调整天数"
                    "move-trip-draft-event" -> "移动活动"
                    "choose-draft-cover" -> "选草稿封面"
                    else -> null
                }
                if (label != null) {
                    val target = model.cardTarget(card, action)
                    WarmActionButton(label, {
                        when (action) {
                            "adopt-trip-draft" -> model.adoptDraft(card)
                            "resize-trip-draft", "move-trip-draft-event" -> editing = action
                            "choose-draft-cover" -> model.chooseDraftCover(card)
                            "save-artifact" -> if (target?.artifact?.mimeType == "image/png") onTarget(target)
                                else model.artifactAction(card, action)
                            "share-artifact" -> model.artifactAction(card, action)
                            else -> model.cardTarget(card, action)?.let(onTarget) ?: model.message("原目标已失效")
                        }
                    }, modifier = if (action == "open-day") Modifier.fillMaxWidth() else Modifier,
                        enabled = enabled && target != null,
                        style = if (png != null && action == "save-artifact") WarmActionStyle.primary else WarmActionStyle.tonal)
                }
            }
        }
        requests.filter { it.conversationId == conversation.id && "${it.runId}:${it.toolCallId}" == card.id }.forEach { request ->
            WarmActionButton(nativeRequestLabel(request.kind), { onRequest(request) }, enabled = enabled, style = WarmActionStyle.tonal)
        }
    }
    if (enabled && editTarget?.draftJson != null) {
        val latest = remember(editTarget.draftJson) { JSONObject(editTarget.draftJson) }
        if (editing == "resize-trip-draft") ResizeDraftDialog(latest, { editing = null }) { days ->
            editing = null; model.resizeDraft(card, days)
        } else MoveDraftEventDialog(latest, { editing = null }) { eventId, dayId ->
            editing = null; model.moveDraftEvent(card, eventId, dayId)
        }
    }
}

@Composable
private fun ExploreAssessmentMetrics(metrics: List<ExploreField>, valueColor: Color) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale * LocalDisplayPreferences.current.fontScale
        if (maxWidth >= 264.dp && fontScale <= 1.3f) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { ExploreAssessmentMetric(it, valueColor, Modifier.weight(1f)) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { ExploreAssessmentMetric(it, valueColor, Modifier.fillMaxWidth()) }
            }
        }
    }
}

@Composable
private fun ExploreAssessmentMetric(field: ExploreField, valueColor: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(field.value, color = valueColor, style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading))
        Text(field.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ExplorePngSummary(artifact: ArtifactRef, scope: String, destination: String?) {
    val status = when (destination) {
        "savedToAlbum" -> "已保存到相册"
        "savedToFile" -> "已保存到文件位置"
        else -> "长图已生成 · 尚未保存"
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        val shape = RoundedCornerShape(8.dp)
        Box(Modifier.size(44.dp).clip(shape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center) {
            ExplorePngThumbnail(artifact, Modifier.fillMaxSize().padding(4.dp), compact = true)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExploreFileName(artifact.displayName, showLabel = false)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text(listOf(scope, "PNG").filter(String::isNotBlank).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ExploreFileName(name: String, showLabel: Boolean = true) {
    val extensionStart = name.lastIndexOf('.')
    val suffix = name.substring(extensionStart.coerceAtLeast(0))
    // Keep the visible extension on one line without changing the accessible or exported name.
    val display = if (extensionStart > 0 && suffix in setOf(".png", ".json", ".zip")) {
        name.substring(0, extensionStart) + "\u200B" + suffix.toList().joinToString("\u2060")
    } else name
    Column {
        if (showLabel) Text("文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(display, Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
            style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph))
    }
}

@Composable
internal fun ResizeDraftDialog(draft: JSONObject, close: () -> Unit, apply: (Int) -> Unit) {
    val length = draft.getJSONArray("days").length()
    var value by rememberSaveable(draft.getString("id")) { mutableStateOf(length.toString()) }
    val days = value.toIntOrNull()?.takeIf { it in 1..30 }
    DialogPage("调整天数", close, actions = {
        WarmActionButton("应用天数", { days?.let(apply) }, Modifier.fillMaxWidth(), enabled = days != null && days != length)
    }) {
        WarmInput(value, { value = it }, "行程天数（1–30）", singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (days != null && days < length) Text("移除日期中的活动会移到未排期。", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun MoveDraftEventDialog(draft: JSONObject, close: () -> Unit, move: (String, String) -> Unit) {
    val days = objects(draft.getJSONArray("days"))
    val groups = days.map { it.getString("id") to it.getJSONArray("events") } + ("" to draft.getJSONArray("unscheduled"))
    val dayNames = days.associate { it.getString("id") to it.getString("title") } + ("" to "未排期")
    var eventId by rememberSaveable(draft.getString("id")) { mutableStateOf<String?>(null) }
    var targetDay by rememberSaveable(draft.getString("id")) { mutableStateOf<String?>(null) }
    val sourceDay = groups.firstOrNull { (_, events) -> objects(events).any { it.getString("id") == eventId } }?.first
    DialogPage("移动活动", close, actions = {
        WarmActionButton("确认移动", {
            val event = eventId
            val target = targetDay
            if (event != null && target != null) move(event, target)
        }, Modifier.fillMaxWidth(), enabled = sourceDay != null && targetDay != null && targetDay != sourceDay)
    }) {
        if (eventId == null || sourceDay == null) {
            groups.forEach { (day, events) ->
                objects(events).forEach { event ->
                    WarmInfoRow(dayNames.getValue(day), event.getString("title"), onClick = {
                        eventId = event.getString("id"); targetDay = null
                    })
                }
            }
            if (groups.all { it.second.length() == 0 }) Text("草稿还没有活动")
        } else {
            Text("移动到", style = MaterialTheme.typography.titleSmall)
            dayNames.forEach { (id, name) ->
                if (id != sourceDay) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(targetDay == id, role = Role.RadioButton, onClick = { targetDay = id })) {
                    RadioButton(targetDay == id, null, Modifier.padding(12.dp))
                    Text(name, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            WarmActionButton("重选活动", { eventId = null; targetDay = null }, style = WarmActionStyle.text)
        }
    }
}

@Composable
internal fun ExplorePngThumbnail(artifact: ArtifactRef,
    modifier: Modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp), compact: Boolean = false) {
    val resolver = LocalContext.current.contentResolver
    var loaded by remember(artifact.contentUri) { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, artifact.contentUri) {
        value = withContext(Dispatchers.IO) {
            val uri = Uri.parse(artifact.contentUri)
            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                var sample = 1
                while (maxOf(options.outWidth, options.outHeight) / sample > 640) sample *= 2
                if (options.outWidth > 0) {
                    options.inJustDecodeBounds = false
                    options.inSampleSize = sample
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                } else null
            } catch (_: IOException) { null } catch (_: SecurityException) { null }
        }
        loaded = true
    }
    val image = bitmap
    if (image != null) Image(image.asImageBitmap(), "长图缩略图", modifier, contentScale = ContentScale.Fit)
    else if (compact) Icon(me.travel.journal.ui.library.LibraryIcons.file,
        if (loaded) "无法读取缩略图" else null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    else if (loaded) Text("无法读取缩略图", style = MaterialTheme.typography.bodySmall)
}

fun nativeRequestLabel(kind: AgentSystemKind): String = when (kind) {
    AgentSystemKind.photo -> "选择照片"
    AgentSystemKind.configuration -> "配置服务"
    AgentSystemKind.confirmation -> "查看并确认"
    AgentSystemKind.page -> "打开页面"
    AgentSystemKind.place -> "选择地点"
    AgentSystemKind.road -> "查询当前路段"
    AgentSystemKind.guide -> "打开行程文本"
    AgentSystemKind.workspace -> "打开工作区管理"
    AgentSystemKind.artifact -> "继续文件操作"
    AgentSystemKind.backupExport -> "选择备份位置"
    AgentSystemKind.icon -> "选择图标"
    AgentSystemKind.connectionTest -> "打开连接测试"
    AgentSystemKind.navigation -> "打开高德路线"
}

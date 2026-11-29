package me.travel.journal.ui.navigation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.JournalModel
import me.travel.journal.objects
import me.travel.journal.agent.*
import me.travel.journal.application.ArtifactRef
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.services.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.itinerary.ItineraryViewModel
import me.travel.journal.ui.explore.chat.ExplorePngThumbnail
import me.travel.journal.ui.explore.chat.ExploreViewModel
import me.travel.journal.ui.export.restoredArtifact
import me.travel.journal.ui.export.savedValues
import org.json.JSONException
import org.json.JSONObject

internal const val JOURNAL_AGENT_ITINERARY_KEY = "warm-explore-itinerary"

fun resetJournalAgentUi(activity: ComponentActivity, graph: JournalModel) {
    ViewModelProvider(activity, ItineraryViewModel.factory(graph.actions, graph.presentation, graph.amap))[
        JOURNAL_AGENT_ITINERARY_KEY, ItineraryViewModel::class.java].workspaceReplaced()
    ViewModelProvider(activity)["warm-explore-native", JournalAgentHostModel::class.java].workspaceReplaced()
    ViewModelProvider(activity)["warm-explore-chat", ExploreViewModel::class.java].workspaceReplaced()
}

internal data class PhotoAttachmentEntry(val sourceKey: String, val conversationId: String, val effectId: String)

/** Restored UI ownership can reattach to an already-open attachment picker. Other tools require an explicit action. */
class JournalAgentHostModel(saved: SavedStateHandle) : ViewModel() {
    var nativeEffectId by mutableStateOf<String?>(null)
    var nativeEntryKey: String? = null
    internal var photoAttachment by mutableStateOf(saved.get<Bundle>("photoAttachmentState")?.getStringArrayList("entry")
        ?.takeIf { it.size == 3 }?.let { PhotoAttachmentEntry(it[0], it[1], it[2]) })
    var preview by mutableStateOf(saved.get<Bundle>("exportPreview")?.let { data ->
        val key = data.getString("entry") ?: return@let null
        val file = data.restoredArtifact("file") ?: return@let null
        key to AgentCardTarget(data.getString("action").orEmpty(), null, null, null, file,
            artifactCardId = data.getString("card"), artifactRunId = data.getString("run"))
    })
    var handoff by mutableStateOf<AgentSystemRequest?>(null)
    var handoffEntryKey: String? = null
    var effectId by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var stopping by mutableStateOf(false); private set
    var message by mutableStateOf("")
    var query by mutableStateOf("")
    var city by mutableStateOf("")
    var places by mutableStateOf(emptyList<AmapPlace>())
    var road by mutableStateOf<AmapRoadFacts?>(null)
    var pickerPending by mutableStateOf(false)
    var ioClaimed = false
    var pendingReceipt: AgentNativeResult? = null
    private var operation: Job? = null

    init {
        saved.setSavedStateProvider("photoAttachmentState") {
            Bundle().apply {
                photoAttachment?.let { entry ->
                    putStringArrayList("entry", arrayListOf(entry.sourceKey, entry.conversationId, entry.effectId))
                }
            }
        }
        saved.setSavedStateProvider("exportPreview") {
            Bundle().apply {
                val (key, target) = preview ?: return@apply
                val file = target.artifact?.takeIf { it.mimeType == "image/png" } ?: return@apply
                putString("entry", key)
                putString("action", target.action)
                putString("card", target.artifactCardId)
                putString("run", target.artifactRunId)
                putStringArrayList("file", file.savedValues())
            }
        }
    }

    fun open(request: AgentSystemRequest, graph: JournalModel) {
        if (effectId == request.effectId) return
        operation?.cancel(); operation = null; busy = false; stopping = false
        effectId = request.effectId; message = ""; places = emptyList(); road = null
        ioClaimed = false; pickerPending = false; pendingReceipt = null
        val input = if (request.kind == AgentSystemKind.place) graph.toolRegistry.placeInputFor(request) else null
        query = input?.keywords.orEmpty()
        city = input?.city.orEmpty()
    }

    fun run(request: AgentSystemRequest, work: suspend () -> Unit) {
        if (busy || stopping || effectId != request.effectId) return
        busy = true
        operation = viewModelScope.launch {
            try { work() }
            catch (_: IOException) { if (effectId == request.effectId) message = "本机操作未完成，请重试" }
            catch (_: SecurityException) { if (effectId == request.effectId) message = "当前文件权限不可用，请重新选择" }
            catch (error: IllegalArgumentException) { if (effectId == request.effectId) message = error.message ?: "原目标已变更，请返回会话" }
            catch (_: JSONException) { if (effectId == request.effectId) message = "原操作数据无法读取，请返回会话" }
            finally { if (effectId == request.effectId && !stopping) busy = false }
        }
    }

    fun stop(request: AgentSystemRequest, work: suspend () -> Unit) {
        if (effectId != request.effectId || pickerPending || (busy && pendingReceipt != null) || stopping) return
        val previous = operation
        busy = true; stopping = true
        operation = viewModelScope.launch {
            try { previous?.cancelAndJoin(); work() } finally { if (effectId == request.effectId) { busy = false; stopping = false } }
        }
    }

    fun workspaceReplaced() {
        operation?.cancel(); nativeEffectId = null; nativeEntryKey = null; preview = null; handoff = null; handoffEntryKey = null
        photoAttachment = null
        effectId = ""; pendingReceipt = null; pickerPending = false; busy = false
    }
}

@Composable
internal fun JournalAgentNativeHost(activity: ComponentActivity, graph: JournalModel,
    host: JournalAgentHostModel, request: AgentSystemRequest,
    receipt: suspend (AgentNativeResult) -> MutationResult, claimIO: suspend () -> MutationResult,
    stop: suspend () -> MutationResult, onClose: () -> Unit,
    onSettings: (Provider) -> Unit, placeClient: AmapClient = graph.amap) {
    LaunchedEffect(request.effectId) { host.open(request, graph) }
    val args = remember(request.payloadJson) { JSONObject(request.payloadJson) }
    val credentialStates by graph.credentials.states.collectAsState()
    fun current() = host.effectId == request.effectId && !graph.replacements.state.value.busy && graph.agent.isPending(request)
    val enabled = current() && !host.busy && !host.stopping && !host.pickerPending && host.pendingReceipt == null
    suspend fun finish(value: AgentNativeResult) {
        if (host.effectId != request.effectId) return
        host.pendingReceipt = value
        val result = receipt(value)
        if (host.effectId != request.effectId) return
        if (result.accepted) {
            if (value == AgentNativeResult.Opened) {
                host.handoffEntryKey = host.nativeEntryKey
                host.handoff = request
            }
            host.pendingReceipt = null; onClose()
        } else host.message = result.message
    }
    suspend fun claim(): Boolean {
        if (!current()) {
            if (host.effectId == request.effectId) host.message = "原操作已停止或工作区正在替换，请返回会话"
            return false
        }
        if (host.ioClaimed) return true
        val result = claimIO()
        if (!current()) return false
        if (result.status == MutationStatus.applied) host.ioClaimed = true else host.message = result.message
        return host.ioClaimed && current()
    }
    fun leave() {
        host.stop(request) {
            val result = stop()
            if (result.accepted) onClose() else host.message = result.message
        }
    }
    BackHandler(onBack = ::leave)
    fun fileResult(uri: Uri?) {
        if (host.effectId != request.effectId || !host.pickerPending) return
        host.pickerPending = false
        if (!current()) { host.message = "原操作已停止，未写入所选文件"; return }
        host.run(request) {
            val result = if (uri == null) ArtifactSystemResult(ArtifactSystemStatus.cancelled, "已取消选择文件位置")
            else try {
                if (request.kind == AgentSystemKind.backupExport) {
                    withContext(Dispatchers.IO) {
                        val output = activity.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("所选位置无法写入")
                        output.use(graph.backup::exportFullBackup)
                    }
                    ArtifactSystemResult(ArtifactSystemStatus.savedToFile, "完整备份已保存", uri.toString())
                } else ArtifactFiles.saveDocument(activity, graph.toolRegistry.artifactFor(request), uri)
            } catch (_: IOException) { ArtifactSystemResult(ArtifactSystemStatus.failed, "文件未能保存，请重新操作") }
              catch (_: SecurityException) { ArtifactSystemResult(ArtifactSystemStatus.failed, "所选位置无法写入") }
            finish(AgentNativeResult.ArtifactFinished(result))
        }
    }
    val pngPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png"), ::fileResult)
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), ::fileResult)
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip"), ::fileResult)
    suspend fun album() {
        if (!current()) return
        val result = try { ArtifactFiles.saveAlbum(activity, graph.toolRegistry.artifactFor(request)) }
        catch (_: IOException) { ArtifactSystemResult(ArtifactSystemStatus.failed, "图片未能保存到相册") }
        finish(AgentNativeResult.ArtifactFinished(result))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (current() && host.pickerPending) {
            host.pickerPending = false
            host.run(request) {
                if (granted) album() else finish(AgentNativeResult.ArtifactFinished(
                    ArtifactSystemResult(ArtifactSystemStatus.permissionDenied, "未获相册写入权限")))
            }
        }
    }
    WarmFormPage(nativeTitle(request.kind), Modifier.fillMaxSize().systemBarsPadding(), onBack = ::leave, actions = {
        if (host.pendingReceipt != null) WarmActionButton("重试登记结果", {
            host.run(request) { host.pendingReceipt?.let { finish(it) } }
        }, Modifier.fillMaxWidth(), enabled = !host.busy)
        WarmActionButton("返回会话并停止此操作", ::leave, Modifier.fillMaxWidth(),
            enabled = !host.stopping && !host.pickerPending && !(host.busy && host.pendingReceipt != null), style = WarmActionStyle.text)
    }) {
        if (host.message.isNotBlank()) Text(host.message, color = MaterialTheme.colorScheme.error)
        if (host.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        when (request.kind) {
            AgentSystemKind.confirmation -> {
                Text(confirmationLabel(args.getString("action")), style = MaterialTheme.typography.titleSmall)
                val core by graph.workspace.raw.collectAsState()
                val trip = remember(core) { graph.workspace.snapshot()?.getJSONArray("trips")?.let(::objects)
                    ?.firstOrNull { it.getString("id") == args.optString("tripId") } }
                trip?.let { Text(it.optString("title")) }
                trip?.getJSONArray("days")?.let(::objects)?.firstOrNull { it.getString("id") == args.optString("dayId") }
                    ?.let { day ->
                        Text(day.optString("title"))
                        objects(day.getJSONArray("events")).firstOrNull { it.getString("id") == args.optString("eventId") }?.let { Text(it.optString("title")) }
                    }
                WarmActionButton("确认", { host.run(request) { finish(AgentNativeResult.Confirmed) } },
                    Modifier.fillMaxWidth(), enabled = enabled)
            }
            AgentSystemKind.configuration -> {
                val provider = requireNotNull(request.provider)
                Text(if (credentialStates[provider] == CredentialState.Configured) "服务已配置，可返回本次请求" else "请先完成服务配置")
                WarmActionButton("配置服务", { onSettings(provider) }, Modifier.fillMaxWidth(), enabled = enabled)
                WarmActionButton("继续本次请求", { host.run(request) { finish(AgentNativeResult.Completed) } },
                    Modifier.fillMaxWidth(), enabled = enabled && credentialStates[provider] == CredentialState.Configured)
            }
            AgentSystemKind.place -> {
                WarmActionButton("配置高德 Web 服务", { onSettings(Provider.AMapWeb) }, enabled = enabled, style = WarmActionStyle.text)
                WarmInput(host.query, { if (it != host.query) { host.query = it; host.places = emptyList() } },
                    "地点名称", singleLine = true, enabled = enabled)
                WarmInput(host.city, { if (it != host.city) { host.city = it; host.places = emptyList() } },
                    "城市", singleLine = true, enabled = enabled)
                WarmActionButton("搜索地点", { host.run(request) {
                    if (claim()) when (val result = placeClient.suggestPlaces(AmapPlaceInput(host.query, host.city))) {
                        is AmapResult.Ready -> if (current()) { host.places = result.value; host.message = if (result.value.isEmpty()) "没有找到地点，请修改关键词" else "" }
                        else -> if (current()) host.message = amapMessage(result)
                    }
                } }, Modifier.fillMaxWidth(), enabled = enabled && host.query.isNotBlank())
                host.places.forEach { place ->
                    WarmCard {
                        Text(place.name); Text(place.address, style = MaterialTheme.typography.bodySmall)
                        WarmActionButton("选择此地点", { host.run(request) {
                            if (claim()) when (val resolved = placeClient.resolvePlace(place)) {
                                is AmapResult.Ready -> if (current()) finish(AgentNativeResult.PlaceSelected(resolved.value))
                                else -> if (current()) host.message = amapMessage(resolved)
                            }
                        } }, enabled = enabled, style = WarmActionStyle.tonal)
                    }
                }
            }
            AgentSystemKind.road -> {
                WarmActionButton("配置高德 Web 服务", { onSettings(Provider.AMapWeb) }, enabled = enabled, style = WarmActionStyle.text)
                Text("查询并确认这个活动路段的实际交通结果")
                WarmActionButton("查询当前路段", { host.run(request) {
                    if (claim()) when (val result = graph.amap.queryRoad(graph.toolRegistry.roadInputFor(request))) {
                        is AmapResult.Ready -> if (current()) { host.road = result.value; host.message = "" }
                        else -> if (current()) host.message = amapMessage(result)
                    }
                } }, Modifier.fillMaxWidth(), enabled = enabled)
                host.road?.let { facts ->
                    Text("${facts.road.seconds} 秒 · ${facts.road.meters} 米")
                    WarmActionButton("采用查询结果", { host.run(request) { finish(AgentNativeResult.RoadQueried(facts)) } },
                        Modifier.fillMaxWidth(), enabled = enabled)
                }
            }
            AgentSystemKind.page, AgentSystemKind.workspace, AgentSystemKind.connectionTest -> {
                Text(handoffLabel(request, args), style = MaterialTheme.typography.bodyLarge)
                WarmActionButton("打开", { host.run(request) {
                    finish(AgentNativeResult.Opened)
                } }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            AgentSystemKind.artifact, AgentSystemKind.backupExport -> {
                val backup = request.kind == AgentSystemKind.backupExport
                val artifact = if (backup) null else remember(request.effectId) { graph.toolRegistry.artifactFor(request) }
                Text(artifact?.displayName ?: "完整备份 ZIP")
                val operation = args.getString("operation")
                WarmActionButton(when (operation) { "share" -> "打开系统分享"; "album" -> "保存到相册"; else -> "选择文件位置" }, {
                    host.run(request) {
                        if (!current()) return@run
                        try {
                            when (operation) {
                                "share" -> {
                                    activity.startActivity(ArtifactFiles.shareIntent(requireNotNull(artifact)))
                                    finish(AgentNativeResult.ArtifactFinished(ArtifactSystemResult(ArtifactSystemStatus.launched, "已打开系统分享")))
                                }
                                "album" -> if (ArtifactFiles.needsAlbumPermission(activity)) {
                                    host.pickerPending = true; permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else album()
                                else -> {
                                    host.pickerPending = true
                                    if (backup) backupPicker.launch("随行手账完整备份.zip")
                                    else if (artifact!!.mimeType == "image/png") pngPicker.launch(artifact.displayName)
                                    else jsonPicker.launch(artifact.displayName)
                                }
                            }
                        } catch (_: ActivityNotFoundException) {
                            host.pickerPending = false
                            finish(AgentNativeResult.ArtifactFinished(ArtifactSystemResult(ArtifactSystemStatus.failed, "设备无法打开此系统操作")))
                        }
                    }
                }, Modifier.fillMaxWidth(), enabled = enabled)
            }
            AgentSystemKind.navigation -> {
                val privacyMode by graph.appPrivacy.mode.collectAsStateWithLifecycle()
                Text(if (privacyMode.allowsNetwork) "使用这次请求的真实地点与交通方式打开高德路线"
                    else "仅离线使用，高德导航已暂停")
                WarmActionButton("打开高德路线", { host.run(request) {
                    val ready = graph.toolRegistry.navigationRequest(request)
                    if (!current()) return@run
                    val outcome = if (!graph.appPrivacy.allowsNetwork() || ready !is PreparedNavigation.Ready) AgentLaunchOutcome.notReady else try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ready.request.uri)).setPackage(ready.request.packageName))
                        AgentLaunchOutcome.launched
                    } catch (_: ActivityNotFoundException) { AgentLaunchOutcome.appUnavailable }
                    finish(AgentNativeResult.NavigationFinished(outcome))
                } }, Modifier.fillMaxWidth(), enabled = enabled && privacyMode.allowsNetwork)
            }
            else -> error("ExploreNativeHost owns this request kind")
        }
    }
}

@Composable
internal fun JournalAgentArtifactPreview(activity: ComponentActivity, artifact: ArtifactRef, onBack: () -> Unit) {
    var message by remember(artifact.localId) { mutableStateOf("") }
    val json by produceState<String?>(null, artifact.localId) {
        if (artifact.mimeType == "application/json") {
            try {
                value = withContext(Dispatchers.IO) {
                    val input = activity.contentResolver.openInputStream(Uri.parse(artifact.contentUri)) ?: throw IOException("文件无法打开")
                    input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            } catch (_: IOException) { message = "预览文件无法读取，请返回会话重新生成" }
              catch (_: SecurityException) { message = "预览文件权限不可用，请返回会话重新生成" }
        }
    }
    BackHandler(onBack = onBack)
    WarmFormPage("文件预览", Modifier.fillMaxSize().systemBarsPadding(), onBack = onBack) {
        Text(artifact.displayName)
        if (artifact.mimeType == "application/json") {
            if (json == null && message.isBlank()) LinearProgressIndicator(Modifier.fillMaxWidth())
            json?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        } else {
            if (artifact.mimeType == "image/png") ExplorePngThumbnail(artifact)
            WarmActionButton("打开预览", {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(artifact.contentUri), artifact.mimeType)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply {
                        clipData = ClipData.newRawUri(artifact.displayName, Uri.parse(artifact.contentUri))
                    })
            } catch (_: ActivityNotFoundException) { message = "当前设备没有可打开此文件的应用" }
            }, Modifier.fillMaxWidth())
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}

private fun nativeTitle(kind: AgentSystemKind) = when (kind) {
    AgentSystemKind.confirmation -> "确认操作"
    AgentSystemKind.configuration -> "配置服务"
    AgentSystemKind.place -> "选择地点"
    AgentSystemKind.road -> "查询交通"
    AgentSystemKind.navigation -> "高德路线"
    AgentSystemKind.artifact -> "文件操作"
    AgentSystemKind.backupExport -> "导出完整备份"
    else -> "打开本机页面"
}

private fun confirmationLabel(action: String) = when (action) {
    "deleteTrip" -> "删除这个行程？"
    "removeDay" -> "删除这一天？"
    "removeEvent" -> "删除这个活动？"
    "removeCustomInfo" -> "删除这项详情？"
    "startDayJourney" -> "重新开始当天逐站行程？"
    "markStopVisited" -> "确认已到达当前站？"
    "skipStop" -> "跳过当前站？"
    "endDayJourney" -> "结束当天逐站行程？"
    else -> error("Unknown confirmation action")
}

private fun handoffLabel(request: AgentSystemRequest, args: JSONObject) = when (request.kind) {
    AgentSystemKind.workspace -> "打开工作区导入或恢复页面；选择文件后由你确认替换"
    AgentSystemKind.connectionTest -> "打开连接测试；在服务页面明确开始测试"
    else -> when (args.getString("action")) {
        "map" -> "查看这次请求的地图"
        "trip", "day" -> "查看这次请求的行程安排"
        "conversations" -> "打开会话历史"
        "display" -> "打开显示设置"
        "artifactPreview" -> "打开这次结果的文件预览"
        else -> error("Unknown page action")
    }
}

private fun amapMessage(result: AmapResult<*>) = when (result) {
    AmapResult.NotConfigured -> "请先配置高德 Web 服务"
    AmapResult.Cancelled -> "查询已取消"
    AmapResult.Pending -> "正在查询"
    is AmapResult.NeedsInput -> "请补齐" + result.fields.joinToString("、")
    is AmapResult.Unsupported -> result.reason
    is AmapResult.Failed -> result.reason
    is AmapResult.Ready -> ""
}

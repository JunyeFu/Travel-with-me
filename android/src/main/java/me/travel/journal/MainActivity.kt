package me.travel.journal

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.ui.dayplan.resetDayPlanDrafts
import me.travel.journal.ui.itinerary.ItineraryViewModel
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.data.AppPrivacyMode
import me.travel.journal.ui.settings.AppPrivacyPage
import me.travel.journal.ui.settings.AppPrivacySettings
import me.travel.journal.ui.settings.AppPrivacyUi
import me.travel.journal.ui.settings.LocalAppPrivacyUi
import me.travel.journal.ui.theme.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.backup.BackupPage
import me.travel.journal.ui.backup.BackupRestoreSource
import me.travel.journal.ui.backup.FullBackupRecoveryPage
import me.travel.journal.ui.theme.JournalLaunchScreen
import me.travel.journal.application.BackupPhase
import me.travel.journal.agent.AgentSystemRequest
import me.travel.journal.agent.AgentWorkspaceOperation
import me.travel.journal.agent.AgentWorkspaceOutcome
import me.travel.journal.ui.navigation.workspaceOperation
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.*
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import org.json.*

val ink = WarmColors.text
val clay = WarmColors.primary
val paper = WarmColors.background
val surface = WarmColors.card

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_TravelJournal)
        super.onCreate(savedInstanceState)
        val app = application as JournalApplication
        setContent {
            val recovery by app.startupRecovery.collectAsStateWithLifecycle()
            val currentRecovery = recovery
            var showLaunchArtwork by remember { mutableStateOf(savedInstanceState == null) }
            if (showLaunchArtwork) {
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    delay(450)
                    showLaunchArtwork = false
                }
            }
            when {
                showLaunchArtwork || currentRecovery == null -> JournalLaunchScreen(window)
                !currentRecovery.ready -> WarmTheme(DisplayPreferences()) {
                    FullBackupRecoveryPage(filesDir, currentRecovery.message, app::recoveryCompleted)
                }
                else -> ReadyJournal(this@MainActivity)
            }
        }
    }
}

@Composable
private fun ReadyJournal(ctx: ComponentActivity) {
    val model = remember(ctx.application) { (ctx.application as JournalApplication).journalModel }
    val preferences by remember(model) {
        model.preferences.display.map { Result.success(it) }.catch { error ->
            if (error is IOException) emit(Result.failure(error)) else throw error
        }
    }.collectAsStateWithLifecycle(initialValue = Result.success(DisplayPreferences()))
    val display = preferences.getOrNull()
    val privacyMode by model.appPrivacy.mode.collectAsStateWithLifecycle()
    var openPrivacy by rememberSaveable { mutableStateOf(false) }
    if (display == null) {
        MaterialTheme {
            Box(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("显示设置无法读取，原设置已保留。请重新打开应用。")
            }
        }
    } else WarmTheme(display) {
        when (privacyMode) {
            AppPrivacyMode.Loading -> JournalLaunchScreen(ctx.window)
            AppPrivacyMode.Pending, AppPrivacyMode.Updated -> AppPrivacyPage(true, privacyMode, model.appPrivacy.policy, model::saveAppPrivacy)
            AppPrivacyMode.Development -> BackupJournal(ctx, model)
            else -> CompositionLocalProvider(LocalAppPrivacyUi provides AppPrivacyUi(privacyMode) { openPrivacy = true }) {
                BackupJournal(ctx, model)
                if (openPrivacy) AppPrivacySettings(privacyMode, model.appPrivacy.policy, model::saveAppPrivacy) { openPrivacy = false }
            }
        }
    }
}

@Composable
private fun BackupJournal(ctx: ComponentActivity, model: JournalModel) {
    val phase by model.backup.phase.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    var coreImport by rememberSaveable { mutableStateOf(false) }
    var backupEntryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var backupRestoreSource by rememberSaveable { mutableStateOf<BackupRestoreSource?>(null) }
    var workspaceKey by rememberSaveable { mutableIntStateOf(0) }
    var artifactEntryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var mediaSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    val replacement = model.replacements
    val operation by replacement.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val normalState = rememberSaveableStateHolder()
    fun finishBackupHandoff(outcome: AgentWorkspaceOutcome) {
        backupEntryKey?.let { replacement.finishWorkspaceHandoff(model, it, outcome) }
    }
    fun clearBackupEntry() {
        backupEntryKey?.let(replacement::releaseHandoff)
        backupEntryKey = null
        backupRestoreSource = null
    }
    LaunchedEffect(operation.completionId, operation.result) {
        val result = operation.result
        if (result != null && result.accepted) {
            mediaSessionId = null
            artifactEntryKey?.let { me.travel.journal.ui.export.invalidateArtifactEntry(ctx, it) }
            artifactEntryKey = null
            resetDayPlanDrafts(ctx)
            me.travel.journal.ui.navigation.resetJournalAgentUi(ctx, model)
            ViewModelProvider(ctx, ItineraryViewModel.factory(model.actions, model.presentation, model.amap))[ItineraryViewModel::class.java].workspaceReplaced()
            ViewModelProvider(ctx)[JournalDrafts::class.java].clear()
            normalState.removeState(workspaceKey)
            workspaceKey++
            coreImport = false
            open = false
            clearBackupEntry()
            replacement.consume(operation.completionId)
        } else if (result != null) {
            snackbar.showSnackbar(listOfNotNull(result.message, operation.notice).filter { it.isNotEmpty() }.joinToString("；"))
            replacement.consume(operation.completionId)
        }
    }
    LaunchedEffect(operation.notice) {
        if (operation.result == null || operation.result?.accepted == true) operation.notice?.let { snackbar.showSnackbar(it) }
    }
    val receiptFailure = replacement.receiptSaveFailure
    LaunchedEffect(receiptFailure, operation.result, open, operation.busy) {
        if (receiptFailure != null && operation.result == null && !open && !operation.busy &&
            snackbar.showSnackbar(receiptFailure.message, actionLabel = "重试登记", withDismissAction = true,
                duration = SnackbarDuration.Indefinite) == SnackbarResult.ActionPerformed) {
            replacement.retryHandoffReceipt(model, receiptFailure)
        }
    }
    LaunchedEffect(phase, operation.fullRestorePaused) { if (phase != BackupPhase.idle || operation.fullRestorePaused) open = true }
    Box(Modifier.fillMaxSize()) {
        if (phase == BackupPhase.idle && !open) normalState.SaveableStateProvider(workspaceKey) {
            Journal(ctx, { open = true }, coreImport, { coreImport = false }, { artifactEntryKey = it }, { mediaSessionId = it },
                replaceCore = { candidate, savePoint -> replacement.replaceCore(model, candidate, savePoint) }, workspaceBusy = operation.busy,
                openAgentBackup = { request ->
                    val entryKey = "backup:${request.effectId}"
                    backupRestoreSource = when (request.workspaceOperation()) {
                        AgentWorkspaceOperation.fullRestore -> BackupRestoreSource.file
                        AgentWorkspaceOperation.recoverFull -> BackupRestoreSource.recoveryPoint
                        else -> error("Not a full restore handoff")
                    }
                    replacement.bindHandoff(entryKey, request)
                    backupEntryKey = entryKey
                    open = true
                })
        } else Box(Modifier.fillMaxSize().background(paper))
        if (open || phase != BackupPhase.idle) BackupPage(
            ctx, model.backup, LocalDisplayPreferences.current,
            beforeRestore = { replacement.beforeFullRestore(model) },
            importCore = { replacement.finishFullRestore(model); open = false; coreImport = true },
            close = close@{
                if (replacement.state.value.confirmingFullRestore) return@close
                finishBackupHandoff(AgentWorkspaceOutcome.cancelled)
                clearBackupEntry()
                replacement.finishFullRestore(model)
                open = false
            },
            restored = { replacement.fullRestoreCompleted(model) },
            restoreSource = backupRestoreSource,
            confirmingRestore = operation.confirmingFullRestore,
            confirmRestore = backupEntryKey?.let { entryKey -> { previewId -> replacement.confirmFullHandoff(model, entryKey, previewId) } },
            onRestoreCancelled = { finishBackupHandoff(AgentWorkspaceOutcome.cancelled) },
            onRestoreFailed = { finishBackupHandoff(AgentWorkspaceOutcome.failed) },
        )
        if (operation.replacing) DialogPage("正在替换工作区", {}) { CircularProgressIndicator() }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding())
    }
}

@Composable
fun Strip(modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).background(surface, RoundedCornerShape(10.dp)).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun Action(text: String, click: () -> Unit) {
    WarmActionButton(text, click, style = WarmActionStyle.tonal)
}

@Composable
fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
}

@Composable
fun DialogPage(title: String, close: () -> Unit, actions: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = close,
        properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.systemBarsPadding().imePadding(), shape = RoundedCornerShape(18.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
                    TextButton(onClick = close) { Text("关闭") }
                }
                HorizontalDivider()
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { body() }
                if (actions != null) {
                    HorizontalDivider()
                    actions()
                }
            }
        }
    }
}

@Composable
fun Field(value: String, label: String, minLines: Int = 1, maxLines: Int = 1, set: (String) -> Unit) {
    WarmInput(value, set, label, minLines = minLines, maxLines = maxLines, singleLine = maxLines == 1)
}

@Composable
fun Journal(ctx: ComponentActivity, openBackup: () -> Unit, coreImportRequested: Boolean, importPickerOpened: () -> Unit,
    artifactEntryChanged: (String?) -> Unit, mediaSessionChanged: (String?) -> Unit,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult, workspaceBusy: Boolean,
    openAgentBackup: (AgentSystemRequest) -> Unit) {
    val model = remember(ctx.application) { (ctx.application as JournalApplication).journalModel }
    val drafts = remember(ctx) { ViewModelProvider(ctx)[JournalDrafts::class.java] }
    me.travel.journal.ui.navigation.JournalNavigationHost(ctx, model, drafts, openBackup, coreImportRequested, importPickerOpened,
        artifactEntryChanged, mediaSessionChanged, replaceCore, workspaceBusy, openAgentBackup)
}

@Composable
fun GuideDialog(currentCity: String, close: () -> Unit, saveError: String = "", save: (JSONObject) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf(currentCity) }
    var draftJson by rememberSaveable { mutableStateOf<String?>(null) }
    val draft = remember(draftJson) { draftJson?.let(::JSONObject) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DialogPage("AI 攻略", close, actions = if (draft != null) {
        { draft?.let { r -> Action("确认创建行程") { save(confirmGuideDraft(r)) } } }
    } else null) {
        if (saveError.startsWith("保存失败")) Text(saveError, color = clay)
        if (draft == null) {
            Field(city, "目标城市") { city = it }
            Field(text, "攻略文字（50–5000 字）", minLines = 4, maxLines = 7) { text = it }
            Button(
                enabled = !busy && text.trim().length in 50..5000,
                onClick = {
                    busy = true
                    status = "正在提取攻略…"
                    scope.launch {
                        runCatching {
                                withContext(Dispatchers.IO) {
                                    guideDraft(
                                        request(
                                            "/_ai/extract-guide",
                                            post = obj("text" to text, "cityHint" to city),
                                        ),
                                        city,
                                    )
                                }
                            }
                            .onSuccess {
                                draftJson = it.toString()
                                status = ""
                            }
                            .onFailure { status = it.localizedMessage ?: "提取失败" }
                        busy = false
                    }
                },
            ) {
                Text("提取并预览")
            }
        }
        if (status.isNotBlank()) Text(status)
        draft?.let { r ->
            Heading(r.title())
            objects(r.getJSONArray("days")).forEach { d ->
                Text(d.title(), color = clay)
                objects(d.getJSONArray("events")).forEach { event ->
                    Text("· " + event.title())
                    event.optJSONObject("sourceFacts")?.let { facts ->
                        val duration = facts.optJSONObject("duration")
                        val details = listOfNotNull(
                            jsonNumber(facts.opt("arrival"))?.let { dayClock(it * 60) },
                            duration?.let { numberText(it.opt("min")) + "–" + numberText(it.opt("max")) + " 分钟" },
                            facts.optJSONObject("transport")?.optString("mode")?.let { modes[it] }
                        )
                        if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val unplanned = objects(r.getJSONArray("unscheduled"))
            if (unplanned.isNotEmpty()) {
                Text("未排期", color = clay)
                unplanned.forEach { Text("· " + it.title()) }
            }
            var matching by remember { mutableStateOf(false) }
            Action("逐点核对候选地址") { matching = !matching }
            if (matching) {
                val locations = r.getJSONObject("locations")
                objects(r.getJSONArray("days"))
                    .flatMap { objects(it.getJSONArray("events")) }
                    .forEach { event ->
                        val loc = locations.getJSONObject(event.getString("locationId"))
                        var confirmed by remember { mutableStateOf(loc.optString("addr")) }
                        var candidates by remember { mutableStateOf(emptyList<JSONObject>()) }
                        Action(event.title()) {
                            scope.launch {
                                runCatching {
                                        withContext(Dispatchers.IO) {
                                            places(loc.optString("query"), r.optString("city"))
                                        }
                                    }
                                    .onSuccess {
                                        candidates = it
                                        if (it.isEmpty()) confirmed = "无匹配，可保留待定位地点"
                                    }
                                    .onFailure { confirmed = it.localizedMessage.orEmpty() }
                            }
                        }
                        if (confirmed.isNotBlank()) Text(confirmed)
                        candidates.forEach { p ->
                            TextButton(
                                onClick = {
                                    applyPlace(loc, p)
                                    draftJson = r.toString()
                                    confirmed = p.optString("name") + " · " + p.optString("address")
                                    candidates = emptyList()
                                }
                            ) {
                                Text(p.optString("name") + " · " + p.optString("address"))
                            }
                        }
                    }
            }
        }
    }
}

@Composable
fun ShareDialog(ctx: ComponentActivity, t: JSONObject, close: () -> Unit) {
    var notes by rememberSaveable { mutableStateOf(true) }
    var traffic by rememberSaveable { mutableStateOf(false) }
    var unplanned by rememberSaveable { mutableStateOf(false) }
    val snapshot = t.toString()
    var result by remember(snapshot, notes, traffic, unplanned) { mutableStateOf<Result<android.graphics.Bitmap>?>(null) }
    LaunchedEffect(snapshot, notes, traffic, unplanned) {
        val includeNotes = notes
        val includeTraffic = traffic
        val includeUnplanned = unplanned
        result = withContext(Dispatchers.Default) { runCatching { renderImage(JSONObject(snapshot), includeNotes, includeTraffic, includeUnplanned) } }
    }
    val image = result?.getOrNull()
    var message by remember { mutableStateOf("") }
    val download =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri
            ->
            if (uri != null && image != null)
                runCatching {
                        ctx.contentResolver.openOutputStream(uri, "wt")!!.use {
                            check(
                                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                            )
                        }
                    }
                    .onSuccess { message = "已保存 PNG" }
                    .onFailure { message = "保存失败" }
        }
    DialogPage("分享长图", close, actions = {
        Strip {
            FilterChip(selected = notes, onClick = { notes = !notes }, label = { Text("备注") })
            FilterChip(selected = traffic, onClick = { traffic = !traffic }, label = { Text("交通") })
            FilterChip(selected = unplanned, onClick = { unplanned = !unplanned }, label = { Text("未排期") })
        }
        if (image != null) Strip {
            Action("保存 PNG") { download.launch(t.title() + ".png") }
            Action("系统分享") { ctx.startActivity(shareImage(ctx, image)) }
        }
        if (message.isNotBlank()) Text(message)
    }) {
        if (image != null) Image(
            image.asImageBitmap(), "行程手账长图预览",
            Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height),
        ) else Text(if (result == null) "正在生成长图…" else result?.exceptionOrNull()?.localizedMessage ?: "无法生成长图")
    }
}

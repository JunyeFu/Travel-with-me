package me.travel.journal.ui.backup

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.DisplayPreferences

enum class BackupRestoreSource { file, recoveryPoint }

@Composable
fun BackupPage(
    ctx: ComponentActivity,
    actions: BackupActions,
    display: DisplayPreferences,
    beforeRestore: suspend () -> Unit,
    importCore: () -> Unit,
    close: () -> Unit,
    restored: () -> Unit,
    restoreSource: BackupRestoreSource? = null,
    confirmingRestore: Boolean = false,
    confirmRestore: (suspend (String) -> RestoreResult)? = null,
    onRestoreCancelled: () -> Unit = {},
    onRestoreFailed: () -> Unit = {},
) {
    val phase by actions.phase.collectAsStateWithLifecycle()
    val result by actions.result.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var full by rememberSaveable { mutableStateOf(true) }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    var pointId by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<RestorePreview?>(null) }
    var point by remember { mutableStateOf<RestorePreview?>(null) }
    var message by rememberSaveable { mutableStateOf("") }
    var importError by rememberSaveable { mutableStateOf(false) }
    var awaitingFullFile by rememberSaveable(restoreSource) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val restoring = confirmingRestore || phase == BackupPhase.restoring
    val locked = busy || confirmingRestore || phase != BackupPhase.idle

    suspend fun discardPreview() {
        val id = previewId
        previewId = null; preview = null
        if (id != null) withContext(NonCancellable + Dispatchers.IO) { actions.cancelPreview(id) }
    }
    suspend fun discardPoint() {
        val id = pointId
        point = null; pointId = null
        if (id != null) withContext(NonCancellable + Dispatchers.IO) { actions.cancelPreview(id) }
    }
    fun leave() {
        if (busy || confirmingRestore || actions.phase.value != BackupPhase.idle) return
        awaitingFullFile = false
        busy = true
        scope.launch {
            try {
                discardPreview(); discardPoint()
                val wasRestored = actions.result.value?.restored == true
                actions.dismissResult()
                if (wasRestored) restored() else close()
            } finally { busy = false }
        }
    }
    suspend fun preparePreview(load: () -> RestorePreview?): RestorePreview? {
        var prepared: RestorePreview? = null
        try { return withContext(Dispatchers.IO) { load().also { prepared = it } } }
        catch (cancelled: CancellationException) {
            // Blocking unzip may finish after the UI coroutine was cancelled, before it could save the ID.
            withContext(NonCancellable + Dispatchers.IO) { prepared?.let { actions.cancelPreview(it.id) } }
            throw cancelled
        }
    }
    suspend fun loadPoint() {
        if (restoreSource == BackupRestoreSource.file) return
        val wasBusy = busy
        busy = true
        try {
            discardPoint()
            point = preparePreview { actions.previewRecoveryPoint() }
            pointId = point?.id
            if (restoreSource == BackupRestoreSource.recoveryPoint && point == null) {
                message = "没有可用的完整恢复点。"
                onRestoreFailed()
            }
        } catch (_: IOException) {
            point = null; pointId = null; message = "恢复点暂时无法读取，现有数据未修改，请重试。"
            if (restoreSource == BackupRestoreSource.recoveryPoint) onRestoreFailed()
        }
        finally { busy = wasBusy }
    }
    suspend fun save(uri: android.net.Uri?, selectedFull: Boolean) {
        if (uri == null) { message = "已取消文件选择"; return }
        busy = true
        try {
            withContext(Dispatchers.IO) {
                val output = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("文件位置无法写入")
                output.use { if (selectedFull) actions.exportFullBackup(it) else actions.exportCore(it) }
            }
            message = "已保存文件"
        } catch (_: IOException) { message = "文件保存失败，请检查所选位置后重试。" }
          catch (_: SecurityException) { message = "所选位置没有写入权限，请重新选择" }
        finally { busy = false }
    }
    val saveFull = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> scope.launch { save(uri, true) } }
    val saveCore = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> scope.launch { save(uri, false) } }
    val openFull = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (!awaitingFullFile) return@rememberLauncherForActivityResult
        awaitingFullFile = false
        if (uri == null) onRestoreCancelled() else scope.launch {
            busy = true; actions.dismissResult(); importError = false
            try {
                discardPreview()
                preview = preparePreview {
                    val name = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null).use { cursor ->
                        if (cursor != null && cursor.moveToFirst()) cursor.getString(0) else "所选完整备份"
                    }
                    val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("所选文件无法读取")
                    input.use { actions.previewFullRestore(it, name) }
                }
                previewId = preview!!.id; message = ""
            } catch (_: IOException) {
                importError = true; message = "备份无法读取或格式不受支持，请重新选择完整备份文件。"
                onRestoreFailed()
            } catch (_: SecurityException) {
                importError = true; message = "所选文件没有读取权限，请重新选择"
                onRestoreFailed()
            }
            finally { busy = false }
        }
    }
    fun selectFullFile() {
        if (locked || awaitingFullFile) return
        awaitingFullFile = true
        try {
            openFull.launch(arrayOf("application/zip", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            awaitingFullFile = false
            importError = true
            message = "当前设备无法选择完整备份文件。"
            onRestoreFailed()
        }
    }

    LaunchedEffect(actions) {
        if (phase == BackupPhase.idle) {
            val saved = pointId
            if (saved == null) loadPoint() else {
                busy = true
                try { point = withContext(Dispatchers.IO) { actions.restorePreview(saved) } }
                catch (_: IOException) { pointId = null; loadPoint() }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(previewId) {
        val id = previewId
        if (id != null && preview?.id != id) {
            try { preview = withContext(Dispatchers.IO) { actions.restorePreview(id) } }
            catch (_: IOException) { previewId = null; message = "恢复预览已失效，请重新选择文件"; onRestoreFailed() }
        }
    }
    val title = when {
        restoring -> "正在恢复"
        phase == BackupPhase.recoveryRequired -> "恢复需要处理"
        preview != null || importError -> "恢复预览"
        result?.restored == true -> "恢复完成"
        else -> "备份与恢复"
    }
    Dialog(onDismissRequest = ::leave, properties = DialogProperties(
        dismissOnBackPress = !locked, dismissOnClickOutside = !locked,
    )) {
        Surface(Modifier.fillMaxWidth().systemBarsPadding().heightIn(max = 680.dp), shape = RoundedCornerShape(18.dp), color = paper) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(display.verticalGapDp.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), fontSize = (20 * display.fontScale).sp, fontWeight = FontWeight.Bold, color = ink)
                    if (!locked) TextButton(onClick = ::leave, modifier = Modifier.heightIn(min = 48.dp)) { BackupText("返回", display) }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(display.verticalGapDp.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        restoring -> {
                            CircularProgressIndicator(Modifier.padding(24.dp))
                            BackupCard(display) { BackupText("正在安装行程与图片", display) }
                            BackupText("完成前请停留在此页。", display, small = true)
                        }
                        phase == BackupPhase.recoveryRequired -> {
                            BackupCard(display) { BackupText("旧数据暂未恢复成功", display) }
                            BackupText(result?.message ?: "当前行程暂不可编辑，请重试恢复旧数据。", display)
                            BackupButton("重试恢复旧数据", display, !busy) {
                                scope.launch {
                                    busy = true
                                    val recovery = withContext(NonCancellable + Dispatchers.IO) { actions.retryRecovery() }
                                    message = recovery.message
                                    if (recovery.ready) { actions.dismissResult(); discardPreview(); loadPoint() }
                                    busy = false
                                }
                            }
                        }
                        importError -> {
                            BackupCard(display) { BackupText("备份无法恢复", display) }
                            BackupText(message, display)
                            BackupButton("重新选择文件", display, !busy && !awaitingFullFile, ::selectFullFile)
                            TextButton(enabled = !busy, onClick = { importError = false; message = "" }, modifier = Modifier.heightIn(min = 48.dp)) { BackupText("取消", display) }
                        }
                        preview != null -> {
                            val data = preview!!
                            BackupCard(display) {
                                BackupText(data.displayName, display)
                                BackupText("${data.tripTitles.size} 条行程 · ${data.assetCount} 张引用图片 · ${data.detailCount} 项详情", display, small = true)
                                data.tripTitles.forEach { BackupText(it, display) }
                            }
                            if (data.canConfirm) {
                                BackupText("将替换", display)
                                BackupCard(display) { BackupText("本机全部行程、封面与详情", display) }
                                BackupText("保留", display)
                                BackupCard(display) { BackupText("个人资料、服务配置、会话和本机设置", display) }
                                BackupButton("确认替换", display, !busy) {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val outcome = if (confirmRestore != null) confirmRestore(data.id) else {
                                                beforeRestore()
                                                withContext(NonCancellable + Dispatchers.IO) { actions.confirmFullRestore(data.id) }
                                            }
                                            message = if (outcome.restored) "" else outcome.message
                                            if (!outcome.recoveryRequired) {
                                                if (!outcome.restored) withContext(Dispatchers.IO) { actions.cancelPreview(data.id) }
                                                previewId = null; preview = null; loadPoint()
                                            }
                                        } catch (_: IOException) { message = "恢复未开始，预览文件暂时无法读取，请重新选择完整备份。" }
                                        finally { busy = false }
                                    }
                                }
                            } else {
                                BackupCard(display) { BackupText("备份不完整：缺少 ${data.missingAssets.size} 个引用图片", display) }
                                if (restoreSource != BackupRestoreSource.recoveryPoint)
                                    BackupButton("重新选择文件", display, !busy && !awaitingFullFile, ::selectFullFile)
                            }
                            TextButton(enabled = !busy, onClick = {
                                if (!busy) {
                                    busy = true
                                    scope.launch {
                                        try {
                                            discardPreview(); onRestoreCancelled(); loadPoint()
                                            message = "已取消恢复，原数据未替换"
                                        }
                                        finally { busy = false }
                                    }
                                }
                            }, modifier = Modifier.heightIn(min = 48.dp)) { BackupText("取消", display) }
                        }
                        result?.restored == true -> {
                            BackupCard(display) { BackupText(result!!.message, display) }
                            BackupText("已保留恢复前的数据。", display, small = true)
                            BackupButton("返回行程", display, !busy, ::leave)
                            if (restoreSource == null) point?.let { data -> OutlinedButton(enabled = !busy, onClick = { preview = data; previewId = data.id; point = null; pointId = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { BackupText("查看恢复点", display) } }
                        }
                        else -> {
                            if (restoreSource == null) {
                                BackupText("导出", display)
                                for (selectedFull in listOf(false, true)) BackupCard(display) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(display.horizontalGapDp.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            BackupText(if (selectedFull) "完整备份" else "核心 JSON", display)
                                            BackupText(if (selectedFull) "另含封面与自定义详情" else "行程、地点与日计划", display, small = true)
                                        }
                                        RadioButton(selected = full == selectedFull, enabled = !busy, onClick = { full = selectedFull })
                                    }
                                }
                                BackupButton("导出所选文件", display, !busy) {
                                    if (full) saveFull.launch("随行手账-完整备份.zip") else saveCore.launch("随行手账-核心.json")
                                }
                                OutlinedButton(enabled = !busy, onClick = {
                                    val selectedFull = full
                                    scope.launch {
                                        busy = true
                                        try {
                                            val file = withContext(Dispatchers.IO) {
                                                val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                                                File(dir, "随行手账-${uid()}." + if (selectedFull) "zip" else "json").also { target ->
                                                    target.outputStream().use { if (selectedFull) actions.exportFullBackup(it) else actions.exportCore(it) }
                                                }
                                            }
                                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
                                                .setType(if (selectedFull) "application/zip" else "application/json")
                                                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "分享行程文件"))
                                            message = "已打开系统分享"
                                        } catch (_: IOException) { message = "文件生成失败，现有数据未修改，请重试。" }
                                          catch (_: ActivityNotFoundException) { message = "没有可用的分享应用" }
                                          catch (_: SecurityException) { message = "无法授权读取分享文件，请重新导出" }
                                        finally { busy = false }
                                    }
                                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { BackupText("分享所选文件", display) }
                            }
                            if (restoreSource != BackupRestoreSource.recoveryPoint)
                                BackupButton("选择完整恢复文件", display, !busy && !awaitingFullFile, ::selectFullFile)
                            if (restoreSource == null) TextButton(enabled = !busy, onClick = { busy = true; scope.launch {
                                try { discardPoint(); importCore() } finally { busy = false }
                            } }, modifier = Modifier.heightIn(min = 48.dp)) { BackupText("导入核心 JSON", display) }
                            if (restoreSource != BackupRestoreSource.file) point?.let { data ->
                                BackupText("恢复点", display)
                                OutlinedButton(enabled = !busy, onClick = { preview = data; previewId = data.id; point = null; pointId = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { BackupText("查看上次恢复前的数据", display) }
                            }
                        }
                    }
                    val feedback = message.ifEmpty { result?.takeIf { !it.restored }?.message.orEmpty() }
                    if (feedback.isNotEmpty() && phase == BackupPhase.idle && !importError) BackupText(feedback, display, small = true)
                }
            }
        }
    }
}

@Composable
private fun BackupText(text: String, display: DisplayPreferences, small: Boolean = false) {
    Text(text, fontSize = ((if (small) 14 else 16) * display.fontScale).sp, color = ink)
}

@Composable
private fun BackupCard(display: DisplayPreferences, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(display.cardWidthRatio).heightIn(min = display.cardDensity.minHeightDp.dp),
        color = surface, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(display.cardDensity.paddingDp.dp), verticalArrangement = Arrangement.spacedBy(display.verticalGapDp.dp), content = content)
    }
}

@Composable
private fun BackupButton(text: String, display: DisplayPreferences, enabled: Boolean, onClick: () -> Unit) {
    Button(enabled = enabled, onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(text, fontSize = (16 * display.fontScale).sp)
    }
}

/** Startup failure has no path back into a half-restored editable workspace. */
@Composable
fun FullBackupRecoveryPage(directory: File, initialMessage: String, recovered: () -> Unit) {
    var message by remember { mutableStateOf(initialMessage) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(paper).padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Text("恢复需要处理", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
        Text(message, fontSize = 16.sp, color = ink)
        Text("当前行程暂不可编辑，请重试恢复旧数据。", fontSize = 14.sp, color = ink)
        if (busy) CircularProgressIndicator()
        Button(enabled = !busy, onClick = {
            scope.launch {
                busy = true
                val result = withContext(NonCancellable + Dispatchers.IO) { BackupActions.recoverIfInterrupted(directory) }
                message = result.message
                busy = false
                if (result.ready) recovered()
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("重试恢复旧数据") }
    }
}

package me.travel.journal

import android.net.Uri
import android.util.AtomicFile
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import org.json.JSONException
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.data.MutationResult
import org.json.JSONObject
import kotlinx.coroutines.launch

@Composable
fun RecoveryPage(ctx: ComponentActivity, store: WorkspaceStore, raw: String,
    openBackup: () -> Unit, coreImportRequested: Boolean, importPickerOpened: () -> Unit,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult) {
    val backup = store.restoreFile
    var message by remember { mutableStateOf("工作区无法读取，原文件已保留。") }
    var incoming by remember { mutableStateOf<String?>(null) }
    var importUri by rememberSaveable { mutableStateOf<String?>(null) }
    var replacing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun fileAction(action: () -> Unit) {
        try { action() } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException && error !is SecurityException) throw error
            message = "操作失败，原文件已保留，请重试"
        }
    }
    fun replace(next: JSONObject, saveRestorePoint: Boolean) {
        if (replacing) return
        replacing = true
        scope.launch {
            try {
                val result = replaceCore(next, saveRestorePoint)
                if (!result.accepted) message = result.message
            } catch (_: IOException) { message = "操作失败，原文件已保留，请重试" }
            finally { replacing = false }
        }
    }
    val exportRaw = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) fileAction {
            val output = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("所选位置无法写入")
            output.bufferedWriter().use { it.write(raw) }
            message = "已导出原文件"
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            incoming = null
            importUri = null
            fileAction {
                val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("所选文件无法读取")
                val text = input.bufferedReader().use { it.readText() }
                val candidate = export(parse(text))
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                incoming = candidate
                importUri = uri.toString()
                message = "文件可用，确认后替换；原文件将保留为恢复点。"
            }
        }
    }
    LaunchedEffect(importUri) {
        if (incoming == null && importUri != null) fileAction {
            val input = ctx.contentResolver.openInputStream(Uri.parse(importUri)) ?: throw IOException("所选文件无法读取")
            incoming = input.bufferedReader().use { export(parse(it.readText())) }
            message = "文件可用，确认后替换；原文件将保留为恢复点。"
        }
    }
    LaunchedEffect(coreImportRequested) {
        if (coreImportRequested) { importPickerOpened(); importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
    }
    Column(Modifier.fillMaxSize().background(paper).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("工作区恢复")
        Text(message)
        if (raw.isNotEmpty()) Action("导出原文件") { exportRaw.launch("随行手账-原文件.json") }
        if (backup.exists()) Action("恢复上次导入前的工作区") {
            fileAction {
                val text = AtomicFile(backup).openRead().bufferedReader().use { it.readText() }
                replace(parse(text), false)
            }
        }
        Action("导入工作区 JSON") { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        Action("完整备份与恢复") { openBackup() }
        incoming?.let { next ->
            Action("保存恢复点并导入") {
                fileAction {
                    replace(parse(next), true)
                }
            }
        }
    }
}

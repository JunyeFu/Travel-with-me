package me.travel.journal

import android.util.AtomicFile
import android.content.Intent
import android.net.Uri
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
import org.json.*
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import me.travel.journal.application.WorkspaceActions
import kotlinx.coroutines.launch

@Composable
fun EmptyJournal(ctx: ComponentActivity, store: WorkspaceStore, actions: WorkspaceActions, saveError: String, report: (MutationResult) -> Boolean,
    openBackup: () -> Unit, coreImportRequested: Boolean, importPickerOpened: () -> Unit,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult) {
    val backup = store.restoreFile
    var modal by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var incoming by remember { mutableStateOf<JSONObject?>(null) }
    var restoring by rememberSaveable { mutableStateOf(false) }
    var importUri by rememberSaveable { mutableStateOf<String?>(null) }
    var replacing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun fileAction(action: () -> Unit) {
        try { action() } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException && error !is SecurityException) throw error
            message = "文件操作失败，原工作区未替换"
        }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("所选文件无法读取")
            val candidate = input.bufferedReader().use { parse(it.readText()) }
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            incoming = candidate
            importUri = uri.toString()
            restoring = false
            modal = "导入确认"
        }
    }
    LaunchedEffect(modal, importUri, restoring) {
        if (modal == "导入确认" && incoming == null) fileAction {
            val input = if (restoring) AtomicFile(backup).openRead()
                else ctx.contentResolver.openInputStream(Uri.parse(importUri!!)) ?: throw IOException("所选文件无法读取")
            incoming = input.bufferedReader().use { parse(it.readText()) }
        }
    }
    LaunchedEffect(coreImportRequested) {
        if (coreImportRequested) { importPickerOpened(); read.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
    }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) fileAction {
            val output = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("所选位置无法写入")
            output.bufferedWriter().use { it.write(store.raw.value) }
            message = "已导出工作区 JSON"
        }
    }
    fun create(candidate: JSONObject) {
        if (report(actions.adoptTrip(candidate))) modal = ""
    }
    Column(Modifier.fillMaxSize().background(paper).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("随行手账")
        Text("还没有旅行路线")
        if (saveError.isNotEmpty()) Text(saveError, color = clay)
        if (message.isNotEmpty()) Text(message, color = clay)
        Action("新建路线") { modal = "新建路线" }
        Action("AI 攻略") { modal = "AI 攻略" }
        Action("导入工作区 JSON") { read.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        Action("导出工作区 JSON") { write.launch("随行手账.json") }
        Action("备份与恢复") { openBackup() }
        if (backup.exists()) Action("恢复上次导入前的工作区") {
            fileAction {
                incoming = AtomicFile(backup).openRead().bufferedReader().use { parse(it.readText()) }
                restoring = true
                modal = "导入确认"
            }
        }
    }
    val close = { if (!replacing) modal = "" }
    when (modal) {
        "新建路线" -> DialogPage("新建路线", close) {
            if (saveError.isNotEmpty()) Text(saveError, color = clay)
            Field(name, "路线名称") { name = it }
            Field(city, "城市") { city = it }
            Action("保存路线") { if (name.isNotBlank()) create(trip(name, city)) }
        }
        "AI 攻略" -> GuideDialog("", close, saveError, ::create)
        "导入确认" -> DialogPage("替换当前工作区？", close) {
            if (saveError.isNotEmpty()) Text(saveError, color = clay)
            if (message.isNotEmpty()) Text(message, color = clay)
            incoming?.let { next ->
                Text("${next.getJSONArray("trips").length()} 条路线")
                Action("保存恢复点并导入") {
                    if (!replacing) {
                        replacing = true
                        scope.launch {
                            try {
                                if (report(replaceCore(next, !restoring))) modal = ""
                            } catch (_: IOException) { message = "导入无法完成，请重试" }
                            finally { replacing = false }
                        }
                    }
                }
            }
        }
    }
}

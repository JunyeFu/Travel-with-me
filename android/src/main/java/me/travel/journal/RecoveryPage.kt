package me.travel.journal

import android.net.Uri
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import org.json.JSONException

@Composable
fun RecoveryPage(ctx: ComponentActivity, store: File, backup: File, raw: String, saved: (String) -> Unit) {
    var message by remember { mutableStateOf("工作区无法读取，原文件已保留。") }
    var incoming by remember { mutableStateOf<String?>(null) }
    fun fileAction(action: () -> Unit) {
        try { action() } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException && error !is SecurityException) throw error
            message = "操作失败，原文件已保留，请重试"
        }
    }
    val exportRaw = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) fileAction {
            ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(raw) }
            message = "已导出原文件"
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) fileAction {
            val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            incoming = export(parse(text))
            message = "文件可用，确认后替换；原文件将保留为恢复点。"
        }
    }
    Column(Modifier.fillMaxSize().background(paper).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("工作区恢复")
        Text(message)
        if (raw.isNotEmpty()) Action("导出原文件") { exportRaw.launch("随行手账-原文件.json") }
        if (backup.exists()) Action("恢复上次导入前的工作区") {
            fileAction {
                val text = AtomicFile(backup).openRead().bufferedReader().use { it.readText() }
                val next = export(parse(text))
                writeAtomic(store, next)
                saved(next)
            }
        }
        Action("导入工作区 JSON") { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        incoming?.let { next ->
            Action("保存恢复点并导入") {
                fileAction {
                    val hasOriginal = store.exists() || File(store.path + ".bak").exists()
                    val original = if (raw.isNotEmpty()) raw else if (hasOriginal)
                        AtomicFile(store).openRead().bufferedReader().use { it.readText() }
                    else ""
                    if (hasOriginal) writeAtomic(backup, original)
                    writeAtomic(store, next)
                    saved(next)
                }
            }
        }
    }
}

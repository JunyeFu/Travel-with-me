package me.travel.journal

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
import org.json.*

@Composable
fun EmptyJournal(ctx: ComponentActivity, workspace: JSONObject, raw: String, backup: File, saveError: String, commit: (JSONObject) -> Boolean) {
    var modal by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var incoming by remember { mutableStateOf<JSONObject?>(null) }
    var restoring by remember { mutableStateOf(false) }
    fun fileAction(action: () -> Unit) {
        try { action() } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException && error !is SecurityException) throw error
            message = "文件操作失败，原工作区未替换"
        }
    }
    val read = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            incoming = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { parse(it.readText()) }
            restoring = false
            modal = "导入确认"
        }
    }
    val write = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) fileAction {
            ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(export(workspace)) }
            message = "已导出工作区 JSON"
        }
    }
    fun create(candidate: JSONObject) {
        val next = JSONObject(workspace.toString())
        next.getJSONArray("trips").put(candidate)
        next.put("activeTripId", candidate.getString("id"))
        if (commit(next)) modal = ""
    }
    Column(Modifier.fillMaxSize().background(paper).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Heading("随行手账")
        Text("还没有旅行路线")
        if (saveError.isNotEmpty()) Text(saveError, color = clay)
        if (message.isNotEmpty()) Text(message, color = clay)
        Action("新建路线") { modal = "新建路线" }
        Action("AI 攻略") { modal = "AI 攻略" }
        Action("导入工作区 JSON") { read.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        Action("导出工作区 JSON") { write.launch("随行手账.json") }
        if (backup.exists()) Action("恢复上次导入前的工作区") {
            fileAction {
                incoming = AtomicFile(backup).openRead().bufferedReader().use { parse(it.readText()) }
                restoring = true
                modal = "导入确认"
            }
        }
    }
    val close = { modal = "" }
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
                    fileAction {
                        if (!restoring) writeAtomic(backup, raw)
                        if (commit(next)) close()
                    }
                }
            }
        }
    }
}

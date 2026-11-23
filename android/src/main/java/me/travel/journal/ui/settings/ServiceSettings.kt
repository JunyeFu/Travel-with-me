package me.travel.journal.ui.settings

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.data.*
import me.travel.journal.ui.components.*

@Composable
fun ServiceSettings(ctx: ComponentActivity, credentials: CredentialStore, close: () -> Unit, provider: Provider? = null) {
    val states by credentials.states.collectAsStateWithLifecycle()
    var editing by remember(provider) { mutableStateOf(provider) }
    var secret by remember(provider) { mutableStateOf("") }
    var visible by remember(provider) { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun leave() { if (!busy) { secret = ""; visible = false; close() } }
    BackHandler { leave() }
    DisposableEffect(ctx) {
        val wasSecure = ctx.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        ctx.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (!wasSecure) ctx.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    WarmFormPage(if (provider == null) "服务凭据" else "API Key", onBack = ::leave, actions = {
        editing?.let { target -> WarmActionButton("保存凭据", enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            val submitted = secret
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { credentials.writeCredential(target, submitted) }
                message = if (result.accepted) "凭据已保存" else result.message
                if (result.accepted) { secret = ""; editing = null; visible = false }
                busy = false
                if (result.accepted && provider != null) close()
            }
        }) }
    }) {
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
        (provider?.let(::listOf) ?: Provider.entries).forEach { target ->
            Text(providerLabel(target), style = MaterialTheme.typography.titleSmall)
            Text(when (states[target]) {
                CredentialState.Configured -> "已配置，连接由你手动测试"
                CredentialState.RequiresConfiguration -> "配置无法读取，请重新填写或重置"
                else -> "未配置"
            })
            if (editing == target) {
                WarmInput(secret, { secret = it }, "API Key", enabled = !busy, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation())
                WarmActionButton(if (visible) "隐藏" else "显示", { visible = !visible }, enabled = !busy, style = WarmActionStyle.text)
                WarmActionButton("取消输入", { secret = ""; visible = false; if (provider != null) close() else editing = null }, enabled = !busy, style = WarmActionStyle.text)
            } else WarmActionButton("填写或替换", { editing = target; secret = ""; visible = false }, enabled = !busy)
            if (states[target] != CredentialState.NotConfigured) WarmActionButton("清除${providerLabel(target)}凭据", enabled = !busy, style = WarmActionStyle.text, onClick = {
                busy = true
                scope.launch {
                val result = withContext(Dispatchers.IO) { credentials.clearCredential(target) }
                message = if (result.accepted) "已清除该服务凭据" else result.message
                busy = false
            } })
            HorizontalDivider()
        }
        if (provider == null) WarmActionButton("重置全部服务凭据", { confirmReset = true }, enabled = !busy, style = WarmActionStyle.text)
        if (confirmReset) {
            Text("将清除以上三项服务凭据，需要你重新填写。")
            WarmActionButton("确认重置全部", enabled = !busy, style = WarmActionStyle.destructive, onClick = {
                busy = true
                scope.launch {
                val result = withContext(Dispatchers.IO) { credentials.resetAllCredentials() }
                message = if (result.accepted) "全部服务凭据已重置" else result.message
                if (result.accepted) { confirmReset = false; editing = null; secret = "" }
                busy = false
            } })
            WarmActionButton("取消重置", { confirmReset = false }, enabled = !busy, style = WarmActionStyle.text)
        }
    }
}

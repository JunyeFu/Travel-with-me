package me.travel.journal.ui.settings

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.data.*
import me.travel.journal.ui.components.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ServiceSettings(ctx: ComponentActivity, credentials: CredentialStore, close: () -> Unit, provider: Provider? = null) {
    val states by credentials.states.collectAsStateWithLifecycle()
    var editing by remember(provider) { mutableStateOf(provider) }
    var secret by remember(provider) { mutableStateOf("") }
    var visible by remember(provider) { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(false) }
    var inputError by remember(provider) { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmingClear by remember { mutableStateOf<Provider?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val imeVisible = WindowInsets.isImeVisible
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    fun clearDraft() {
        keyboard?.hide()
        focus.clearFocus()
        secret = ""
        visible = false
        inputError = null
    }
    fun back() {
        if (busy) return
        when {
            confirmingClear != null -> confirmingClear = null
            confirmReset -> confirmReset = false
            provider == null && editing != null -> {
                clearDraft()
                editing = null
            }
            else -> {
                clearDraft()
                close()
            }
        }
    }
    BackHandler {
        val keyboardShowing = ViewCompat.getRootWindowInsets(ctx.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) ?: imeVisible
        if (editing != null && confirmingClear == null && keyboardShowing) {
            keyboard?.hide()
            focus.clearFocus()
        } else back()
    }
    DisposableEffect(ctx) {
        val wasSecure = ctx.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        ctx.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (!wasSecure) ctx.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    confirmingClear?.let { target ->
        WarmFormPage("清除凭据", onBack = ::back, centerTitle = true) {
            WarmCard {
                Text("清除${providerLabel(target)}凭据？", style = MaterialTheme.typography.titleSmall)
                Text("清除后需要重新填写才能连接。", style = MaterialTheme.typography.bodySmall)
            }
            WarmActionButton("确认清除", {
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) { credentials.clearCredential(target) }
                    message = if (result.accepted) "已清除该服务凭据" else result.message
                    messageIsError = !result.accepted
                    confirmingClear = null
                    busy = false
                }
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy, style = WarmActionStyle.destructive)
            WarmActionButton("取消清除", ::back, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !busy, style = WarmActionStyle.tonal)
        }
        return
    }
    WarmFormPage(if (provider == null) "服务凭据" else "API Key", onBack = ::back, actions = {
        editing?.let { target -> WarmActionButton("保存凭据", enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            val submitted = secret
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { credentials.writeCredential(target, submitted) }
                inputError = result.message.takeIf { result.status == MutationStatus.invalid_input }
                message = if (result.accepted) "凭据已保存" else if (inputError == null) result.message else ""
                messageIsError = !result.accepted
                if (result.accepted) { clearDraft(); editing = null }
                busy = false
                if (result.accepted && provider != null) close()
            }
        }) }
    }) {
        if (message.isNotEmpty()) Text(message, color =
            if (messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        (provider?.let(::listOf) ?: Provider.entries).forEach { target ->
            Text(providerLabel(target), style = MaterialTheme.typography.titleSmall)
            Text(when (states[target]) {
                CredentialState.Configured -> if (provider == null) "已配置" else "已配置，连接由你手动测试"
                CredentialState.RequiresConfiguration -> "配置无法读取，请重新填写或重置"
                else -> "未配置"
            })
            if (editing == target) {
                val editor = remember(target) { BringIntoViewRequester() }
                LaunchedEffect(target, imeVisible) {
                    if (provider == null) editor.bringIntoView()
                }
                Column(Modifier.bringIntoViewRequester(editor), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WarmInput(secret, { secret = it; inputError = null }, "API Key", enabled = !busy, singleLine = true,
                        isError = inputError != null, supportingText = inputError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation())
                    WarmActionButton(if (visible) "隐藏" else "显示", { visible = !visible }, enabled = !busy, style = WarmActionStyle.text)
                    WarmActionButton("取消输入", {
                        clearDraft()
                        if (provider != null) close() else editing = null
                    }, enabled = !busy, style = WarmActionStyle.text)
                }
            } else WarmActionButton("填写或替换", {
                clearDraft()
                editing = target
            }, Modifier.semantics { contentDescription = "填写或替换${providerLabel(target)}" }, enabled = !busy)
            if (states[target] != CredentialState.NotConfigured) {
                WarmActionButton("清除${providerLabel(target)}凭据", { confirmingClear = target },
                    enabled = !busy, style = WarmActionStyle.text)
            }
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
                    messageIsError = !result.accepted
                    if (result.accepted) { confirmReset = false; editing = null; clearDraft() }
                    busy = false
                }
            })
            WarmActionButton("取消重置", { confirmReset = false }, enabled = !busy, style = WarmActionStyle.text)
        }
    }
}

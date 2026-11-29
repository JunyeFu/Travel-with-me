package me.travel.journal.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import me.travel.journal.ui.map.AmapPrivacyPolicy
import me.travel.journal.ui.map.AmapPrivacyPolicyLabel
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import me.travel.journal.data.AppPrivacyChoice
import me.travel.journal.data.AppPrivacyMode
import me.travel.journal.data.AppPrivacyPolicy
import me.travel.journal.data.MutationResult
import me.travel.journal.ui.components.WarmActionButton
import me.travel.journal.ui.components.WarmActionStyle
import me.travel.journal.ui.components.WarmCard
import me.travel.journal.ui.components.WarmFormPage

internal data class AppPrivacyUi(val mode: AppPrivacyMode, val open: () -> Unit)
internal val LocalAppPrivacyUi = staticCompositionLocalOf<AppPrivacyUi?> { null }

@Composable
internal fun AppPrivacySettings(mode: AppPrivacyMode, policy: AppPrivacyPolicy?,
    save: suspend (AppPrivacyChoice) -> MutationResult, close: () -> Unit) {
    Dialog(onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            dismissOnBackPress = false, dismissOnClickOutside = false)) {
        AppPrivacyPage(false, mode, policy, save, close)
    }
}

@Composable
internal fun AppPrivacyPage(firstLaunch: Boolean, mode: AppPrivacyMode, policy: AppPrivacyPolicy?,
    save: suspend (AppPrivacyChoice) -> MutationResult, close: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var choosingAgain by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf(false) }
    var withdrawing by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun applyChoice(choice: AppPrivacyChoice) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                val result = save(choice)
                if (result.accepted) {
                    withdrawing = false
                    choosingAgain = false
                } else message = result.message
            } finally {
                busy = false
            }
        }
    }
    val back: (() -> Unit)? = when {
        busy -> null
        reading -> ({ reading = false })
        choosingAgain -> ({ choosingAgain = false })
        else -> close
    }
    BackHandler(enabled = reading || choosingAgain || busy || close != null) { if (!busy) back?.invoke() }
    if (reading && policy != null) {
        val uriHandler = LocalUriHandler.current
        WarmFormPage("隐私政策", onBack = back, centerTitle = true) {
            Text("版本 " + policy.version, style = MaterialTheme.typography.bodyMedium)
            Text(policy.text, style = MaterialTheme.typography.bodyLarge)
            WarmActionButton(AmapPrivacyPolicyLabel, {
                try { uriHandler.openUri(AmapPrivacyPolicy) }
                catch (_: IllegalArgumentException) { message = "当前设备无法打开高德隐私政策" }
            }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        }
        return
    }
    val granted = mode == AppPrivacyMode.Granted
    val selecting = firstLaunch || choosingAgain
    WarmFormPage(if (selecting) "应用隐私政策" else "隐私与授权", onBack = back, centerTitle = true, actions = {
        if (selecting && policy != null) {
            WarmActionButton("阅读隐私政策", { reading = true }, Modifier.fillMaxWidth(),
                enabled = !busy, style = WarmActionStyle.tonal)
            WarmActionButton("同意并继续", { applyChoice(AppPrivacyChoice.Granted) }, Modifier.fillMaxWidth(), enabled = !busy)
            WarmActionButton("仅离线使用", { applyChoice(AppPrivacyChoice.Offline) }, Modifier.fillMaxWidth(),
                enabled = !busy, style = WarmActionStyle.tonal)
        }
    }) {
        WarmCard(Modifier.fillMaxWidth()) {
            val title = when {
                mode == AppPrivacyMode.Updated -> "隐私政策已更新"
                selecting -> "请选择使用方式"
                granted -> "已同意应用隐私政策"
                else -> "仅离线使用"
            }
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(when {
                policy == null || mode == AppPrivacyMode.Unavailable -> "应用隐私政策暂不可用。可继续编辑本机行程和生成长图。"
                selecting -> "请阅读隐私政策，再决定是否启用联网功能。高德地图 SDK 仍需单独确认。"
                granted -> "高德地图 SDK 授权由对应服务单独管理。"
                else -> "高德和探索的联网功能已暂停。本机行程、编辑和长图导出仍可使用。"
            }, style = MaterialTheme.typography.bodyLarge)
        }
        if (!selecting && policy != null && mode != AppPrivacyMode.Unavailable) {
            WarmActionButton("阅读隐私政策", { reading = true }, Modifier.fillMaxWidth(),
                enabled = !busy, style = WarmActionStyle.tonal)
            if (granted) {
                WarmActionButton("撤回对联网功能的同意", { withdrawing = true }, Modifier.fillMaxWidth(),
                    enabled = !busy, style = WarmActionStyle.tonal)
            } else {
                WarmActionButton("查看政策并重新选择", { choosingAgain = true }, Modifier.fillMaxWidth(), enabled = !busy)
            }
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
    }
    if (withdrawing) {
        AlertDialog(onDismissRequest = { if (!busy) withdrawing = false }, title = { Text("撤回同意？") },
            text = {
                Text(message.ifBlank { "高德和探索的联网功能将暂停。已保存的本机行程仍可使用。" })
            },
            confirmButton = { TextButton({ applyChoice(AppPrivacyChoice.Offline) }, enabled = !busy) { Text("撤回并仅离线使用") } },
            dismissButton = { TextButton({ withdrawing = false }, enabled = !busy) { Text("取消") } })
    }
}

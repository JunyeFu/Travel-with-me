package me.travel.journal.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.travel.journal.application.SingleNavigation
import me.travel.journal.data.PreferencesStore
import me.travel.journal.platform.PreparedNavigation
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences

enum class SingleNavigationLaunch { Launched, AppUnavailable, NotReady }

/** A user action calls this once. Returning from ACTION_VIEW supplies no arrival/cancel result. */
fun launchSingleNavigation(context: Context, navigation: SingleNavigation): SingleNavigationLaunch {
    val ready = navigation.prepared as? PreparedNavigation.Ready ?: return SingleNavigationLaunch.NotReady
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ready.request.uri)).setPackage(ready.request.packageName))
        SingleNavigationLaunch.Launched
    } catch (_: ActivityNotFoundException) { SingleNavigationLaunch.AppUnavailable }
}

fun navigationModeLabel(mode: String) = when (mode) {
    "driving" -> "驾车"
    "walking" -> "步行"
    "riding" -> "骑行"
    "transit" -> "公交"
    else -> "出行方式不可用"
}

@Composable
fun SingleHandoffPage(destination: String, mode: String, onBack: () -> Unit, onReturnMap: () -> Unit,
    modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var message by rememberSaveable { mutableStateOf("") }
    BackHandler { onBack() }
    WarmFormPage("打开高德地图", modifier, onBack = onBack, actions = {
        WarmActionButton("安装高德地图", {
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://mobile.amap.com/"))) }
            catch (_: ActivityNotFoundException) { message = "当前设备无法打开安装页面，请返回地图。" }
        }, Modifier.fillMaxWidth())
        WarmActionButton("返回地图", onReturnMap, Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
    }) {
        Icon(WarmIcons.map, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text("未安装高德地图或当前版本无法处理此请求", style = MaterialTheme.typography.bodyLarge)
        WarmCard { Text(destination, style = MaterialTheme.typography.bodyLarge)
            Text(navigationModeLabel(mode), style = MaterialTheme.typography.bodySmall) }
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}

/** Writes only an explicitly selected default; transient navigation never calls this writer. */
@Composable
fun DefaultNavigationPage(preferences: PreferencesStore, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val selected by preferences.navigationMode.collectAsStateWithLifecycle(initialValue = "")
    val scope = rememberCoroutineScope()
    val gaps = LocalDisplayPreferences.current
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    BackHandler { onBack() }
    WarmFormPage("高德导航设置", modifier, onBack = onBack) {
        WarmCard { WarmInfoRow("导航应用", "高德地图") }
        Text("默认出行方式", style = MaterialTheme.typography.bodyLarge)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
            listOf("driving", "walking", "riding").forEach { mode ->
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected == mode,
                    enabled = !saving && selected.isNotEmpty(), role = Role.RadioButton, onClick = {
                        if (selected != mode) {
                            saving = true
                            scope.launch {
                                try { message = preferences.setNavigationMode(mode).message }
                                finally { saving = false }
                            }
                        }
                    }), verticalAlignment = Alignment.CenterVertically) {
                    Text(navigationModeLabel(mode), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    RadioButton(selected == mode, onClick = null, enabled = !saving && selected.isNotEmpty())
                }
            }
        }
        if (saving || selected.isEmpty()) CircularProgressIndicator(Modifier.size(24.dp))
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}

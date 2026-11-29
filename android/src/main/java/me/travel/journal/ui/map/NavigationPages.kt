package me.travel.journal.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.travel.journal.application.SingleNavigation
import me.travel.journal.data.PreferencesStore
import me.travel.journal.platform.PreparedNavigation
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import me.travel.journal.ui.settings.LocalAppPrivacyUi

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
    val gaps = LocalDisplayPreferences.current
    val networkAllowed = LocalAppPrivacyUi.current?.mode?.allowsNetwork != false
    val amapInstalled = remember(context) {
        try {
            val manager = context.packageManager
            if (Build.VERSION.SDK_INT >= 33) {
                manager.getApplicationInfo("com.autonavi.minimap", PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                manager.getApplicationInfo("com.autonavi.minimap", 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) { false }
    }
    var message by rememberSaveable { mutableStateOf("") }
    NavigationForm("打开高德地图", onBack, modifier, actions = {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
            WarmActionButton("返回地图", onReturnMap, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                style = WarmActionStyle.tonal)
            WarmActionButton("安装高德地图", {
                try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wap.amap.com/"))) }
                catch (_: ActivityNotFoundException) { message = "当前设备无法打开安装页面，请返回地图。" }
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = networkAllowed)
        }
    }) {
        Column(Modifier.fillMaxWidth().padding(top = 52.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
            Icon(WarmIcons.map, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text(if (amapInstalled) "高德地图无法打开此路线" else "未安装高德地图",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            Text(destination, Modifier.semantics { stateDescription = navigationModeLabel(mode) },
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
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
    NavigationForm("高德导航设置", onBack, modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(Modifier.width((maxWidth * gaps.cardWidthRatio).coerceAtMost(336.dp))
                .heightIn(min = gaps.cardDensity.minHeightDp.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = gaps.cardDensity.paddingDp.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                Text("导航应用", Modifier.widthIn(min = 120.dp), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("高德地图", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
        }
        Text("默认出行方式", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
            listOf("driving", "walking", "riding").forEach { mode ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected == mode,
                    enabled = !saving && selected.isNotEmpty(), role = Role.RadioButton, onClick = {
                        if (selected != mode) {
                            saving = true
                            scope.launch {
                                try { message = preferences.setNavigationMode(mode).message }
                                finally { saving = false }
                            }
                        }
                    }).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RadioButton(selected == mode, onClick = null, modifier = Modifier.size(24.dp),
                        enabled = !saving && selected.isNotEmpty())
                    Text(navigationModeLabel(mode), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(thickness = .6.dp)
            }
        }
        if (saving || selected.isEmpty()) CircularProgressIndicator(Modifier.size(24.dp))
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun NavigationForm(title: String, onBack: () -> Unit, modifier: Modifier,
    actions: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val gaps = LocalDisplayPreferences.current
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        WarmCenteredTopBar(title, onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp), content = content)
        Column(Modifier.padding(horizontal = 12.dp), content = actions)
    }
}

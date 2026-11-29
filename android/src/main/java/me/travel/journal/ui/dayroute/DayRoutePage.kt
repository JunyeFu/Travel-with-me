package me.travel.journal.ui.dayroute

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import me.travel.journal.ui.settings.LocalAppPrivacyUi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.travel.journal.application.DayRouteActions
import me.travel.journal.application.DayRoutePreview
import me.travel.journal.platform.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.map.navigationModeLabel
import me.travel.journal.ui.theme.LocalDisplayPreferences

enum class DayRouteLaunch { Launched, AppUnavailable, NotReady }

/** Explicit user action only; re-read current facts before using a launchable Ready request. */
fun launchDayRoute(context: Context, actions: DayRouteActions, preview: DayRoutePreview): DayRouteLaunch {
    val current = actions.prepareDayRoute(preview.key.tripId, preview.key.dayId, preview, preview.drivingOverride)
    val ready = current?.prepared as? PreparedNavigation.Ready ?: return DayRouteLaunch.NotReady
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ready.request.uri)).setPackage(ready.request.packageName))
        DayRouteLaunch.Launched
    } catch (_: ActivityNotFoundException) { DayRouteLaunch.AppUnavailable }
}

fun dayRouteStatus(preview: DayRoutePreview): String = when (val state = preview.prepared) {
    is PreparedNavigation.Ready -> "路线已就绪"
    is PreparedNavigation.NeedsCoordinates -> "首尾路线待更新：" + state.stops.joinToString("、") { "${it.name}需核实坐标" }
    is PreparedNavigation.Stale -> "路线已变更，请更新当天路线"
    is PreparedNavigation.Unsupported -> when (state.reason) {
        NavigationLimitation.MissingEndpoints -> "请补齐当天起点和终点"
        NavigationLimitation.MissingLegModes -> "请补齐与当前点序对应的交通方式"
        NavigationLimitation.UnsupportedMode -> "当前出行方式无法整天预填，请逐站准备"
        NavigationLimitation.UnsupportedTransitPreference -> "当前公交偏好尚无整天预填支持，请逐站准备"
        NavigationLimitation.MixedModes -> "混合交通请按当天顺序逐站准备"
        NavigationLimitation.AmbiguousViaName -> "途经地点名称含分隔符，请逐站准备"
        NavigationLimitation.ViaPointsNotVerified -> "当前方式与途经点数的组合尚未验证，可按当天顺序逐站准备"
    }
}

@Composable
fun DayRoutePage(actions: DayRouteActions, tripId: String, dayId: String?, sourceRoute: String,
    onBack: () -> Unit, onArrange: (String, String) -> Unit,
    onAppUnavailable: (destination: String, mode: String) -> Unit,
    onDayNavigation: ((tripId: String, dayId: String, sourceRoute: String) -> Unit)? = null,
    modifier: Modifier = Modifier) {
    val raw by actions.workspace.collectAsState()
    var driving by rememberSaveable(tripId, dayId) { mutableStateOf(false) }
    var preview by remember(actions, tripId, dayId, driving) {
        mutableStateOf(actions.prepareDayRoute(tripId, dayId, drivingOverride = driving))
    }
    val current = remember(raw, preview, driving) { actions.prepareDayRoute(tripId, dayId, preview, driving) }
    var message by rememberSaveable(tripId, dayId) { mutableStateOf("") }
    val context = LocalContext.current
    val networkAllowed = LocalAppPrivacyUi.current?.mode?.allowsNetwork != false
    BackHandler(onBack = onBack)
    val buttons: @Composable () -> Unit = {
        val route = current
        if (route != null) {
            val mode = route.input.legs.firstOrNull()?.mode.orEmpty()
            val label = if (route.input.legs.map { it.mode }.distinct().size == 1)
                "预填高德${navigationModeLabel(mode)}路线" else "预填高德路线"
            WarmActionButton(label, {
                if (!networkAllowed) {
                    message = "仅离线使用，高德导航已暂停"
                    return@WarmActionButton
                }
                when (launchDayRoute(context, actions, preview ?: route)) {
                    DayRouteLaunch.Launched -> message = "已打开高德路线规划"
                    DayRouteLaunch.AppUnavailable -> onAppUnavailable(route.input.orderedStops.last().name, mode)
                    DayRouteLaunch.NotReady -> message = "路线尚未就绪，请更新当天路线"
                }
            }, Modifier.fillMaxWidth(), enabled = route.prepared is PreparedNavigation.Ready)
            if (route.prepared is PreparedNavigation.Stale) WarmActionButton("更新当天路线", {
                preview = actions.prepareDayRoute(tripId, dayId, drivingOverride = driving); message = ""
            }, Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
            WarmActionButton("返回停留与交通", { onArrange(route.key.tripId, route.key.dayId) },
                Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
            WarmActionButton("当天逐站导航", { onDayNavigation?.invoke(route.key.tripId, route.key.dayId, sourceRoute) },
                Modifier.fillMaxWidth(), enabled = onDayNavigation != null, style = WarmActionStyle.tonal)
        }
        WarmActionButton("取消", onBack, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
    }
    val preferences = LocalDisplayPreferences.current
    Column(modifier.fillMaxWidth().heightIn(max = 720.dp).background(MaterialTheme.colorScheme.background)
        .navigationBarsPadding().testTag("day-route-page")) {
        WarmTopBar("高德路线", onBack = onBack)
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
            val route = current
            if (route == null) Text(if (dayId.isNullOrEmpty()) "请选择具体日期准备当天路线" else "当前行程或日期已不存在", style = MaterialTheme.typography.bodyLarge)
            else {
                val dayLabel = if (route.dayTitle.isBlank()) "Day ${route.dayNumber}" else "Day ${route.dayNumber} · ${route.dayTitle}"
                Text(dayLabel, style = MaterialTheme.typography.bodyLarge)
                WarmCard {
                    route.input.orderedStops.forEachIndexed { index, stop ->
                        val label = when (index) { 0 -> "起点"; route.input.orderedStops.lastIndex -> "终点"; else -> "第${index}站" }
                        Text("$label · ${stop.name}", style = MaterialTheme.typography.bodyLarge)
                        if (stop.coordinate == null) Text("地点坐标待核实", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(dayRouteStatus(route), Modifier.testTag("day-route-status"), style = MaterialTheme.typography.bodyLarge)
                val formalModes = route.formalInput.legs.map { it.mode }.distinct()
                val mixed = formalModes.size > 1
                Text(if (formalModes.isEmpty()) "正式计划的交通方式待补" else
                    "正式计划：" + formalModes.joinToString("、", transform = ::navigationModeLabel), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(driving, enabled = !mixed, role = Role.Checkbox,
                    onValueChange = { driving = it; message = "" }), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(driving, null, enabled = !mixed)
                    Text("仅本次全程驾车", style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyLarge)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) { buttons() }
    }
}

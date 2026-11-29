package me.travel.journal.ui.dayjourney

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import me.travel.journal.ui.settings.LocalAppPrivacyUi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.map.navigationModeLabel
import me.travel.journal.ui.theme.LocalDisplayPreferences

enum class DayJourneyLaunchState { Launched, AppUnavailable, NotReady }
data class DayJourneyLaunch(val state: DayJourneyLaunchState, val leg: DayJourneyLeg?)

/** Called only by an explicit button/tool effect; re-read current formal facts before ACTION_VIEW. */
fun launchDayJourney(context: Context, actions: DayJourneyActions, tripId: String, dayId: String,
    journeyId: String, expectedStopId: String): DayJourneyLaunch {
    val leg = actions.nextLeg(tripId, dayId, journeyId, expectedStopId)
    val ready = leg?.prepared as? PreparedNavigation.Ready ?: return DayJourneyLaunch(DayJourneyLaunchState.NotReady, leg)
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ready.request.uri)).setPackage(ready.request.packageName))
        DayJourneyLaunch(DayJourneyLaunchState.Launched, leg)
    } catch (_: ActivityNotFoundException) { DayJourneyLaunch(DayJourneyLaunchState.AppUnavailable, leg) }
}

/** Root retains sourceRoute; back preserves progress, ending returns to the map only after saving. */
@Composable
fun DayJourneyPage(actions: DayJourneyActions, tripId: String, dayId: String?, onBack: () -> Unit,
    onMap: (String, String?) -> Unit, onArrange: (String, String) -> Unit,
    onAppUnavailable: (destination: String, mode: String) -> Unit, modifier: Modifier = Modifier) = key(tripId, dayId) {
    val raw by actions.workspace.collectAsStateWithLifecycle()
    val progress by actions.progress.collectAsStateWithLifecycle()
    val view = remember(raw, progress, tripId, dayId) { actions.current(tripId, dayId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gaps = LocalDisplayPreferences.current
    val appPrivacy = LocalAppPrivacyUi.current
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    val journey = view.journey?.takeIf { it.tripId == tripId && it.dayId == dayId }
    val active = view.availability == DayJourneyAvailability.Active
    val stop = journey?.currentStop
    val leg = if (active && journey != null && stop != null)
        actions.nextLeg(tripId, journey.dayId, journey.id, stop.stopId) else null
    val route = view.route
    val preparationIssue = view.preparationIssue.takeUnless { active }
    val displayedInput = if (view.availability in listOf(DayJourneyAvailability.Stale, DayJourneyAvailability.Missing)) journey?.input
        else route?.formalInput
    fun back() { if (!busy) onBack() }
    fun arrange() { if (!busy && route != null) onArrange(tripId, route.key.dayId) }
    fun perform(operation: () -> MutationResult, after: () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { operation() }
                message = result.message
                if (result.accepted) after()
            } finally { busy = false }
        }
    }
    val canEnd = journey?.status == JourneyStatus.Active && stop != null
    fun end() {
        if (journey != null && stop != null)
            perform({ actions.endDayJourney(tripId, journey.dayId, journey.id, stop.stopId) }, { onMap(tripId, dayId) })
    }
    BackHandler { back() }
    WarmFormPage("当天导航", modifier.testTag("day-journey-page"), onBack = ::back, actions = {
        if (preparationIssue != null) return@WarmFormPage
        if (active && journey != null && stop != null) {
            WarmActionButton("开始导航", {
                if (appPrivacy?.mode?.allowsNetwork == false) {
                    message = "仅离线使用，高德导航已暂停"
                    return@WarmActionButton
                }
                val result = launchDayJourney(context, actions, tripId, journey.dayId, journey.id, stop.stopId)
                when (result.state) {
                    DayJourneyLaunchState.Launched -> message = "已发起当前目的地的高德路线请求"
                    DayJourneyLaunchState.AppUnavailable -> result.leg?.let { onAppUnavailable(it.destination.name, it.mode) }
                    DayJourneyLaunchState.NotReady -> message = "当前站或路线已变化，请检查后重新操作。"
                }
            }, Modifier.fillMaxWidth(), enabled = !busy && leg?.prepared is PreparedNavigation.Ready)
            WarmActionButton(if (journey.targetIndex == journey.input.orderedStops.lastIndex) "已到达，完成本日队列" else "已到达，下一站", {
                perform({ actions.markStopVisited(tripId, journey.dayId, journey.id, stop.stopId) })
            }, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.tonal)
        }
        if (!active && route != null) WarmActionButton(if (view.journey == null) "准备当天队列" else "重新准备当天队列", {
            perform({ actions.startDayJourney(tripId, route.key.dayId, view.journey?.id) })
        }, Modifier.fillMaxWidth(), enabled = !busy)
        if (canEnd) WarmActionButton("结束导航", ::end, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.text)
        else WarmActionButton("返回地图", { if (!busy) onMap(tripId, dayId) }, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.text)
    }) {
        if (preparationIssue != null) {
            WarmCard(Modifier.fillMaxWidth()) {
                Text("先补齐地点与交通", style = MaterialTheme.typography.titleSmall)
                Text(preparationIssue, style = MaterialTheme.typography.bodyLarge)
                if (canEnd) Text("已确认的导航进度保留。", style = MaterialTheme.typography.bodySmall)
            }
            WarmActionButton("补全地点与交通", ::arrange, Modifier.fillMaxWidth(), enabled = !busy)
            WarmActionButton("返回地图", { if (!busy) onMap(tripId, dayId) }, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.tonal)
            if (canEnd) WarmActionButton("结束导航", ::end, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.text)
            if (message.isNotEmpty()) Text(message, Modifier.testTag("day-journey-message"), style = MaterialTheme.typography.bodySmall)
            return@WarmFormPage
        }
        if (route != null) Text("${route.tripTitle} · ${route.dayTitle}", style = MaterialTheme.typography.bodyLarge)
        if (journey != null) {
            Text(if (journey.status == JourneyStatus.Active) "当前目的地 ${journey.targetIndex}/${journey.total}" else "已处理 ${journey.outcomes.size}/${journey.total}",
                Modifier.testTag("day-journey-progress"), style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(progress = { journey.outcomes.size.toFloat() / journey.total }, modifier = Modifier.fillMaxWidth())
        }
        if (view.message.isNotEmpty()) Text(view.message, style = MaterialTheme.typography.bodyLarge)
        if (leg != null) {
            Text("当前方式：${navigationModeLabel(leg.mode)}", style = MaterialTheme.typography.bodyLarge)
            when (val prepared = leg.prepared) {
                is PreparedNavigation.NeedsCoordinates -> Text("当前目的地坐标待补全：${prepared.stops.joinToString("、") { it.name }}", style = MaterialTheme.typography.bodySmall)
                is PreparedNavigation.Unsupported -> Text(if (prepared.reason == NavigationLimitation.UnsupportedTransitPreference)
                    "当前公交偏好尚不能交接，请调整或明确跳过当前站。" else "当前出行方式无法交接，请补全交通。", style = MaterialTheme.typography.bodySmall)
                else -> Unit
            }
        }
        if (active && journey != null && stop != null) WarmActionButton("跳过当前站", {
            perform({ actions.skipStop(tripId, journey.dayId, journey.id, stop.stopId) })
        }, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.text)
        if (route != null && (leg?.prepared is PreparedNavigation.NeedsCoordinates || leg?.prepared is PreparedNavigation.Unsupported || !active))
            WarmActionButton("补全地点与交通", ::arrange, Modifier.fillMaxWidth(), enabled = !busy, style = WarmActionStyle.tonal)
        displayedInput?.orderedStops?.forEachIndexed { index, node ->
            val current = active && index == journey?.targetIndex
            val outcome = if (index > 0) journey?.outcomes?.getOrNull(index - 1) else null
            val label = when {
                index == 0 -> "起点"
                current -> "当前目的地"
                outcome == JourneyStopOutcome.Visited -> "已确认到达"
                outcome == JourneyStopOutcome.Skipped -> "已跳过"
                index == displayedInput.orderedStops.lastIndex -> "终点"
                else -> "待前往"
            }
            val lineColor = MaterialTheme.colorScheme.outlineVariant
            Row(Modifier.fillMaxWidth().drawBehind {
                if (index < displayedInput.orderedStops.lastIndex) drawLine(lineColor, Offset(10.dp.toPx(), 30.dp.toPx()),
                    Offset(10.dp.toPx(), size.height + gaps.verticalGapDp.dp.toPx() + 30.dp.toPx()), 2.dp.toPx())
            }, horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                Box(Modifier.padding(top = 20.dp).size(20.dp).clip(CircleShape).background(
                    if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                WarmCard(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(node.name, style = MaterialTheme.typography.bodyLarge)
                    if (node.coordinate == null) Text("坐标待补全", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        if (message.isNotEmpty()) Text(message, Modifier.testTag("day-journey-message"), style = MaterialTheme.typography.bodySmall)
    }
}

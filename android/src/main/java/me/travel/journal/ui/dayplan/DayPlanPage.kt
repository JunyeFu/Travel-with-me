package me.travel.journal.ui.dayplan

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.services.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import java.io.File

/** Root-owned facts and navigation used by the assessment overview. */
data class DayPlanOverviewHost(
    val cover: File?,
    val onMap: () -> Unit,
    val onSettings: () -> Unit,
    val onSchedule: () -> Unit,
    val onSelectRoot: (WarmRootDestination) -> Unit,
)

/** Successful core import/full restore only; never call on generic composition disposal. */
fun resetDayPlanDrafts(ctx: ComponentActivity) {
    ViewModelProvider(ctx)[DayPlanDraftModel::class.java].resetForWorkspaceReplacement()
}

/** Five arrangements share one per-day draft. The assessment slot belongs to B04's real service. */
@Composable
fun DayPlanPage(
    ctx: ComponentActivity, actions: DayPlanActions, amap: AmapClient,
    tripId: String, dayId: String?, sourceRoute: String,
    onBack: (String) -> Unit, onSelectDay: (String?) -> Unit,
    onAssess: (String, String, String) -> Unit, onViewEvent: (String, String, String) -> Unit,
    onConfigureMap: () -> Unit,
    assessmentContent: @Composable (String, String?) -> Unit,
    entry: DayPlanPageKind = DayPlanPageKind.overview,
    focusFromEventId: String? = null,
    focusTransportLeg: DayLegKey? = null,
    overviewHost: DayPlanOverviewHost? = null,
    onSelectStayDay: ((String?) -> Unit)? = null,
) {
    val model = remember(ctx) { ViewModelProvider(ctx)[DayPlanDraftModel::class.java] }
    val raw by actions.workspace.raw.collectAsStateWithLifecycle()
    val key = dayId?.takeIf(String::isNotEmpty)?.let { DayPlanKey(tripId, it) }
    val recovering = entry == DayPlanPageKind.transport && focusTransportLeg != null
    val fromJourney = entry == DayPlanPageKind.stay && sourceRoute == "A_DAYNAV"
    val externalStay = fromJourney || (entry == DayPlanPageKind.stay && sourceRoute == "A_NAV")
    var focusApplied by rememberSaveable(tripId, dayId, entry, focusFromEventId, focusTransportLeg) { mutableStateOf(false) }
    LaunchedEffect(actions, key, entry, focusFromEventId, focusTransportLeg) {
        if (key == null) model.release() else {
            model.bind(actions, amap, key, entry)
            if (entry == DayPlanPageKind.transport && !focusApplied && (focusTransportLeg != null || focusFromEventId != null)) {
                if (focusTransportLeg != null) model.focusTransportLeg(focusTransportLeg)
                else model.focusTransportFromEvent(requireNotNull(focusFromEventId))
                focusApplied = true
            }
        }
    }
    DisposableEffect(model, key) { onDispose { model.stopQueries() } }
    val snapshot = model.snapshot?.takeIf { it.key == key }
    val trip = remember(raw, tripId) { actions.workspace.snapshot()?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == tripId } }
    val dayLabel = trip?.optJSONArray("days")?.let(::objects)?.indexOfFirst { it.optString("id") == dayId }
        ?.takeIf { it >= 0 }?.let { "Day ${it + 1}" }
    val display = LocalDisplayPreferences.current
    val pageInset = (display.horizontalGapDp + 4).dp
    fun closeRoot() { if (!model.busy) { model.release(); onBack(sourceRoute) } }
    fun back() {
        if (externalStay && model.page == DayPlanPageKind.transport) {
            if (!model.busy) model.navigate(DayPlanPageKind.stay)
            return
        }
        if ((externalStay && model.page == DayPlanPageKind.stay) || (recovering && model.page in setOf(
                DayPlanPageKind.stay, DayPlanPageKind.transport, DayPlanPageKind.overview))) {
            if (!model.busy) { model.navigate(DayPlanPageKind.overview); closeRoot() }
            return
        }
        if (key == null && entry == DayPlanPageKind.stay && onSelectStayDay != null) {
            model.release()
            onSelectDay(null)
            return
        }
        if (model.back() || (entry == DayPlanPageKind.boundaries && model.page == DayPlanPageKind.overview)) closeRoot()
    }
    fun assess() {
        if (key != null) { model.release(); onAssess(key.tripId, key.dayId, sourceRoute) }
    }
    val page = if (key != null) model.page else if (entry == DayPlanPageKind.stay) entry else DayPlanPageKind.overview
    var showBoundaryErrors by rememberSaveable(dayId) { mutableStateOf(false) }
    Dialog(onDismissRequest = ::back, properties = DialogProperties(
        dismissOnClickOutside = false, dismissOnBackPress = !model.busy, decorFitsSystemWindows = false)) {
        val dialogView = LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as DialogWindowProvider).window
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            onDispose { }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
                val title = when (page) {
                    DayPlanPageKind.overview -> "时间评估"
                    DayPlanPageKind.boundaries -> "当天设置"
                    DayPlanPageKind.place -> if (model.target == DayPointTarget.start) "选择起点" else "选择终点"
                    DayPlanPageKind.stay, DayPlanPageKind.transport -> "停留与交通"
                }
                fun overviewAction(action: () -> Unit) {
                    if (!model.busy) { model.release(); action() }
                }
                val topBack: () -> Unit = if (page == DayPlanPageKind.overview && overviewHost != null) {
                    { overviewAction { overviewHost.onSelectRoot(WarmRootDestination.library) } }
                } else ::back
                PlanTopBar(title, page == DayPlanPageKind.boundaries || page == DayPlanPageKind.place, !model.busy, topBack) {
                    if (page == DayPlanPageKind.overview && overviewHost != null) {
                        PlanIconButton(WarmIcons.map, "地图", !model.busy) { overviewAction(overviewHost.onMap) }
                        PlanIconButton(WarmIcons.settings, "设置", !model.busy) { overviewAction(overviewHost.onSettings) }
                    }
                }
                key(page, dayId) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = pageInset),
                        verticalArrangement = Arrangement.spacedBy(display.verticalGapDp.dp)) {
                        when (page) {
                            DayPlanPageKind.overview -> {
                                if (trip != null) {
                                    TripCover(trip, overviewHost?.cover, "日程安排".takeIf { overviewHost != null },
                                        onAction = overviewHost?.let { { overviewAction(it.onSchedule) } })
                                    DayPlanDates(trip, dayId, Modifier.padding(bottom = 4.dp)) {
                                        model.stopQueries()
                                        onSelectDay(it)
                                    }
                                }
                                val service = remember(actions) { DayPlanService(actions.workspace) }
                                val assessment = remember(raw, key) { key?.let { service.evaluateDay(it.tripId, it.dayId) } }
                                DayOverview(tripId, dayId == null, snapshot, assessment, model.hasEdits(), {
                                    showBoundaryErrors = false
                                    model.openBoundaries()
                                },
                                    { model.navigate(DayPlanPageKind.stay) }, ::assess, assessmentContent)
                            }
                            DayPlanPageKind.boundaries -> {
                                DayPlanDayLabel(dayLabel, 28.dp)
                                BoundaryFields(model, showBoundaryErrors)
                            }
                            DayPlanPageKind.place -> snapshot?.let { PlaceFields(it, actions, model, onConfigureMap) }
                            DayPlanPageKind.stay, DayPlanPageKind.transport -> {
                                if (page == DayPlanPageKind.stay && trip != null && !recovering && !fromJourney) {
                                    DayPlanDates(trip, dayId) { selected ->
                                        model.stopQueries()
                                        if (selected != null && selected != dayId && onSelectStayDay != null) {
                                            model.prepareStayDate(DayPlanKey(tripId, selected))
                                        }
                                        (onSelectStayDay ?: onSelectDay)(selected)
                                    }
                                } else DayPlanDayLabel(dayLabel)
                                DayPlanTabs(page, !model.busy && snapshot != null, model::navigate)
                                if (snapshot == null) {
                                    Text("请选择具体日期", style = MaterialTheme.typography.bodySmall)
                                } else if (page == DayPlanPageKind.stay) {
                                    StayFields(snapshot, model, onViewEvent)
                                } else {
                                    TransportFields(snapshot, actions, model, onConfigureMap)
                                }
                            }
                        }
                    }
                }
                if (model.message.isNotBlank()) Text(model.message, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.error)
                if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (page != DayPlanPageKind.place) Box(Modifier.fillMaxWidth().padding(
                    horizontal = pageInset + if (page == DayPlanPageKind.overview) 4.dp else 0.dp,
                    vertical = 8.dp)) {
                    when (page) {
                        DayPlanPageKind.boundaries -> WarmActionButton("确认安排", {
                            showBoundaryErrors = true
                            if (model.boundary()?.value?.issues()?.isEmpty() == true) {
                                model.saveBoundary {
                                    showBoundaryErrors = false
                                    if (entry == DayPlanPageKind.boundaries) closeRoot()
                                }
                            }
                        }, Modifier.fillMaxWidth(), enabled = !model.busy && snapshot != null)
                        DayPlanPageKind.stay -> WarmActionButton("继续确认交通", { model.navigate(DayPlanPageKind.transport) },
                            Modifier.fillMaxWidth(), enabled = !model.busy && snapshot != null)
                        DayPlanPageKind.transport -> WarmActionButton("确认安排", {
                            model.saveSchedule { if (recovering || externalStay) closeRoot() }
                        }, Modifier.fillMaxWidth(),
                            enabled = !model.busy && snapshot?.let { model.legIndex() in actions.legs(it).indices } == true)
                        DayPlanPageKind.overview -> WarmActionButton("重新评估", ::assess, Modifier.fillMaxWidth(), enabled = snapshot != null && !model.hasEdits())
                        DayPlanPageKind.place -> Unit
                    }
                }
                if (page == DayPlanPageKind.overview && overviewHost != null) {
                    WarmRootBar(WarmRootDestination.trip, { destination -> overviewAction { overviewHost.onSelectRoot(destination) } })
                }
            }
        }
    }
}

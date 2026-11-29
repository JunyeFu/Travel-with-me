package me.travel.journal.ui.map

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import me.travel.journal.ui.settings.LocalAppPrivacyUi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import me.travel.journal.application.*
import me.travel.journal.data.AmapSdkConsent
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.Provider
import me.travel.journal.platform.PreparedNavigation
import me.travel.journal.services.AmapClient
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.ui.components.*
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.ItineraryIcons
import me.travel.journal.ui.theme.LocalDisplayPreferences

/** Root owns these IDs and callbacks; this page never stores a second workspace or advances a journey. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapPage(
    ctx: ComponentActivity,
    actions: NavigationActions,
    sdkSession: AmapSdkSession,
    credentials: CredentialStore,
    selection: MapSelection,
    onSelectionChange: (MapSelection) -> Unit,
    onDetail: (ActivityRef) -> Unit,
    onCompleteCoordinates: (ActivityRef) -> Unit,
    onSettings: (String) -> Unit,
    onRoutes: (String, String?) -> Unit,
    onConfigureServices: () -> Unit,
    modifier: Modifier = Modifier,
    sourceRoute: String = "M02",
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    sdkConsent: AmapSdkConsent = AmapSdkConsent.Unanswered,
    sdkConsentBusy: Boolean = false,
    onSdkPrivacyDecision: (AmapSdkConsent) -> Unit = {},
    amap: AmapClient? = null,
) = key(selection.tripId) {
    val core by actions.workspace.collectAsStateWithLifecycle()
    val snapshot = remember(core, selection) { actions.map(selection) }
    // Observe successful SDK changes, including same-value replacement. Other provider revisions are not passed.
    val revisions by credentials.revisions.collectAsStateWithLifecycle()
    val sdkRevision = revisions.getValue(Provider.AMapSdk)
    val scope = rememberCoroutineScope()
    val gaps = LocalDisplayPreferences.current
    var busy by remember { mutableStateOf(false) }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    var message by rememberSaveable { mutableStateOf("") }
    var unavailableEvent by rememberSaveable { mutableStateOf<String?>(null) }
    var unavailableName by rememberSaveable { mutableStateOf("") }
    var unavailableMode by rememberSaveable { mutableStateOf("") }
    var requestPrivacy by rememberSaveable { mutableStateOf(false) }
    var sdkState by remember { mutableStateOf<AmapSdkState?>(null) }
    val privacy = sdkConsent.sdkPrivacy()
    val appPrivacy = LocalAppPrivacyUi.current
    DisposableEffect(selection) { onDispose { navigationJob?.cancel() } }
    fun leave(action: () -> Unit) { navigationJob?.cancel(); action() }
    val back: (() -> Unit)? = onBack?.let { callback -> { leave(callback) } }

    if (unavailableEvent != null) {
        SingleHandoffPage(unavailableName, unavailableMode,
            onBack = { unavailableEvent = null }, onReturnMap = { unavailableEvent = null }, modifier = modifier)
    } else if (snapshot == null) {
        WarmFormPage("地图无法打开", modifier, onBack = back) { Text("该行程或日期已不存在，请返回后重新选择。") }
    } else {
        val map = snapshot
        val previewSegments = map.content.paths.mapNotNull { it.preview }
        val webRevision = revisions.getValue(Provider.AMapWeb)
        val routePreviewsEnabled = sdkState == AmapSdkState.Initialized && privacy.accepted && !sdkConsentBusy &&
            appPrivacy?.mode?.allowsNetwork != false
        var previews by remember(previewSegments, webRevision, routePreviewsEnabled) {
            mutableStateOf<Map<MapPreviewSegment, List<List<AmapCoordinate>>>>(emptyMap())
        }
        LaunchedEffect(amap, previewSegments, webRevision, routePreviewsEnabled) {
            if (amap == null || !routePreviewsEnabled) return@LaunchedEffect
            for (segment in previewSegments) {
                val paths = queryMapPreview(segment.input, amap::queryRoad)
                if (paths.isNotEmpty()) previews = previews + (segment to paths)
            }
        }
        val renderedContent = map.content.copy(paths = map.content.paths.flatMap { segment ->
            val paths = previews[segment.preview].orEmpty()
            if (paths.isEmpty()) listOf(segment) else paths.map { AmapRoutePath(it, segment.color) }
        })
        var scheduleOpen by rememberSaveable { mutableStateOf(false) }
        fun changeSelection(next: MapSelection) {
            navigationJob?.cancel()
            message = ""
            onSelectionChange(next)
        }
        fun select(place: MapPlace) { changeSelection(selection.copy(eventId = place.ref.eventId)) }
        var sharedMarkerId by rememberSaveable(selection.dayId) { mutableStateOf<String?>(null) }
        val markerPlace = map.places.find { it.ref.eventId == sharedMarkerId }
        if (markerPlace != null) WarmSheet(onDismissRequest = { sharedMarkerId = null }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("选择活动",
                    Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleSmall)
                map.places.filter { it.coordinate == markerPlace.coordinate }.forEach { place ->
                    WarmSheetAction(place.title, ItineraryIcons.image(place.icon), {
                        sharedMarkerId = null
                        select(place)
                    })
                }
            }
        }
        fun navigate(place: MapPlace) {
            if (busy) return
            if (appPrivacy?.mode?.allowsNetwork == false) {
                message = "仅离线使用，高德导航已暂停"
                return
            }
            busy = true
            navigationJob = scope.launch {
                try {
                    val navigation = actions.prepareNavigation(place.ref, sourceRoute)
                    currentCoroutineContext().ensureActive()
                    when (val prepared = navigation?.prepared) {
                        null -> message = "该活动已不存在，请选择其他地点。"
                        is PreparedNavigation.NeedsCoordinates -> leave { onCompleteCoordinates(navigation.target) }
                        is PreparedNavigation.Ready -> when (launchSingleNavigation(ctx, navigation)) {
                            SingleNavigationLaunch.AppUnavailable -> {
                                unavailableEvent = navigation.target.eventId
                                unavailableName = place.title
                                unavailableMode = navigation.mode
                            }
                            SingleNavigationLaunch.Launched -> message = "已发起高德路线请求"
                            SingleNavigationLaunch.NotReady -> message = "当前地点无法交接，请重新选择。"
                        }
                        else -> message = "当前地点或出行方式无法交接，请检查导航设置。"
                    }
                } catch (_: IOException) { message = "默认出行方式暂时无法读取，请稍后重试。" }
                finally { busy = false }
            }
        }

        BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // Keep room for the map viewport when the large-text card needs to scroll.
            val needsSetup = sdkState == AmapSdkState.NotConfigured || sdkState == AmapSdkState.RequiresConfiguration ||
                sdkState == AmapSdkState.PrivacyRequired
            val compactSetup = needsSetup && (maxWidth <= 320.dp || LocalDensity.current.fontScale * gaps.fontScale >= 1.6f)
            val cardMaxHeight = maxHeight * if (compactSetup) .29f else .40f
            val dates = listOf(null to "全部") + map.days.map { it.id to it.label } +
                if (map.hasUnscheduled || selection.dayId == "") listOf("" to "未排期") else emptyList()
            Column(Modifier.fillMaxSize()) {
                WarmTopBar(map.title, onBack = back) {
                    WarmActionButton("路线", { leave { onRoutes(selection.tripId, selection.dayId) } }, style = WarmActionStyle.text)
                    WarmIconButton(WarmIcons.settings, "设置", { leave { onSettings(selection.tripId) } })
                }
                WarmDateStrip(dates, selection.dayId, Modifier.padding(horizontal = 12.dp)) { dayId ->
                    changeSelection(selection.copy(dayId = dayId, eventId = null))
                }
                HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                val selected = map.selected
                val cardOverlap = if (selected != null && sdkState == AmapSdkState.Initialized) 12.dp else 0.dp
                Column(Modifier.weight(1f), verticalArrangement =
                    Arrangement.spacedBy(-cardOverlap)) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer)) {
                        if (!sdkConsentBusy) AmapSdkView(sdkSession, sdkRevision, privacy, renderedContent, Modifier.fillMaxSize(),
                            onState = { state ->
                                sdkState = state
                            }, onPickEvent = { id ->
                                map.places.find { it.ref.eventId == id }?.let { place ->
                                    if (map.places.count { it.coordinate == place.coordinate } > 1) sharedMarkerId = id
                                    else select(place)
                                }
                            }, logoBottomInset = cardOverlap + 4.dp)
                        if (sdkConsentBusy) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp))
                        } else if (sdkState != AmapSdkState.Initialized) {
                            Column(Modifier.fillMaxSize().padding(bottom = 56.dp).verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = if (compactSetup) 8.dp else 16.dp),
                                verticalArrangement = Arrangement.spacedBy(
                                    if (compactSetup) 6.dp else gaps.verticalGapDp.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                if (!compactSetup) Icon(WarmIcons.map, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                                when (sdkState) {
                                    AmapSdkState.NotConfigured, AmapSdkState.RequiresConfiguration -> {
                                        Text("配置高德地图服务后显示地图",
                                            style = if (compactSetup) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                                            textAlign = TextAlign.Center)
                                        WarmActionButton("服务配置", { leave(onConfigureServices) })
                                    }
                                    AmapSdkState.Offline -> {
                                        Text("仅离线使用，高德地图已暂停", style = MaterialTheme.typography.bodyLarge)
                                        appPrivacy?.let { WarmActionButton("隐私与授权", it.open, style = WarmActionStyle.tonal) }
                                    }
                                    AmapSdkState.PrivacyRequired -> {
                                        if (sdkConsent == AmapSdkConsent.Declined && !requestPrivacy) {
                                            Text("高德地图已关闭", style = MaterialTheme.typography.titleSmall)
                                            WarmActionButton("启用高德地图", { requestPrivacy = true }, style = WarmActionStyle.tonal)
                                        } else {
                                            Text(AmapPrivacyTitle, style = MaterialTheme.typography.titleSmall)
                                            Text(AmapPrivacyExplanation, style = MaterialTheme.typography.bodySmall)
                                            WarmActionButton(AmapPrivacyPolicyLabel, {
                                                leave {
                                                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AmapPrivacyPolicy))) }
                                                    catch (_: ActivityNotFoundException) { message = "当前设备无法打开隐私政策链接。" }
                                                }
                                            }, style = WarmActionStyle.text)
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                WarmActionButton("同意并显示地图", {
                                                    requestPrivacy = false
                                                    onSdkPrivacyDecision(AmapSdkConsent.Granted)
                                                })
                                                WarmActionButton("暂不启用", {
                                                    requestPrivacy = false
                                                    onSdkPrivacyDecision(AmapSdkConsent.Declined)
                                                }, style = WarmActionStyle.tonal)
                                            }
                                        }
                                    }
                                    AmapSdkState.RestartRequired -> Text("地图配置已变更，请重新启动应用后查看地图。", style = MaterialTheme.typography.bodyLarge)
                                    AmapSdkState.InitializationFailed -> {
                                        Text("地图初始化失败，请检查服务配置。", style = MaterialTheme.typography.bodyLarge)
                                        WarmActionButton("服务配置", { leave(onConfigureServices) })
                                    }
                                    else -> CircularProgressIndicator(Modifier.size(24.dp))
                                }
                            }
                        } else if (map.content.markers.isEmpty() && map.places.isNotEmpty()) {
                            Text("当前日期还没有已核实坐标的地点", Modifier.align(Alignment.TopCenter).padding(12.dp), style = MaterialTheme.typography.bodySmall)
                        }
                        // The SDK attribution stays below the overlay and above the place card.
                        val scheduleInset = if (sdkState == AmapSdkState.Initialized) cardOverlap + 36.dp else 8.dp
                        MapScheduleButton(
                            count = map.places.size,
                            onClick = { leave { scheduleOpen = true } },
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = scheduleInset),
                        )
                    }
                    Column(Modifier.fillMaxWidth().heightIn(max = cardMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
                        if (selected == null) Text(if (map.places.isEmpty()) "当天没有活动" else "请选择地点", Modifier.padding(12.dp))
                        else MapPlaceCard(selected, map.next, busy, onNext = ::select, onNavigate = { navigate(selected) }, onDetail = { leave { onDetail(selected.ref) } })
                        if (message.isNotEmpty()) Text(message, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                    }
                }
                bottomBar()
            }
            if (scheduleOpen) {
                MapSchedulePage(
                    dateLabel = dates.first { it.first == selection.dayId }.second,
                    places = map.places,
                    onBack = { scheduleOpen = false },
                    onSelect = { place ->
                        scheduleOpen = false
                        if (map.selected != place) select(place)
                    },
                )
            }
        }
    }
}

@Composable
private fun MapPlaceCard(place: MapPlace, next: MapPlace?, busy: Boolean, onNext: (MapPlace) -> Unit,
    onNavigate: () -> Unit, onDetail: () -> Unit) {
    val gaps = LocalDisplayPreferences.current
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(Modifier.width((maxWidth * gaps.cardWidthRatio).coerceAtMost(336.dp))
            .heightIn(min = gaps.cardDensity.minHeightDp.dp)
            .warmPaperCardShadow(blurRadius = 2.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(WarmPaperCardRadius))
            .padding(horizontal = 12.dp, vertical = gaps.cardDensity.paddingDp.dp),
            verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                MapActivityIcon(place.icon)
                Text(place.title, style = MaterialTheme.typography.titleSmall)
            }
            Text(listOf("${place.time} · ${place.stay}", place.name).joinToString("  "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (next != null) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = { onNext(next) }),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                MapActivityIcon(next.icon)
                Text("下一站", Modifier.widthIn(min = 80.dp), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(next.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (fontScale > 1.3f || maxWidth < 260.dp) Column(verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
                    WarmActionButton("打开导航", onNavigate, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy)
                    WarmActionButton("详情", onDetail, Modifier.fillMaxWidth().heightIn(min = 48.dp), style = WarmActionStyle.tonal)
                } else Row(horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                    WarmActionButton("打开导航", onNavigate, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !busy)
                    WarmActionButton("详情", onDetail, Modifier.weight(1f).heightIn(min = 48.dp), style = WarmActionStyle.tonal)
                }
            }
        }
    }
}

@Composable
private fun MapActivityIcon(icon: String) {
    Box(Modifier.size(24.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center) {
        Icon(ItineraryIcons.image(icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

package me.travel.journal.ui.map

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import me.travel.journal.application.*
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.Provider
import me.travel.journal.platform.PreparedNavigation
import me.travel.journal.ui.components.*
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.ItineraryIcons
import me.travel.journal.ui.theme.LocalDisplayPreferences

/** Root owns these IDs and callbacks; this page never stores a second workspace or advances a journey. */
@Composable
internal fun MapPage(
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
    onSdkState: ((AmapSdkState) -> Unit)? = null,
    privacyAgreed: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) },
    offlineMap: (@Composable (AmapMapContent, Modifier, (String) -> Unit) -> Unit)? = null,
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
    var privacyShown by rememberSaveable { mutableStateOf(false) }
    var sdkState by remember { mutableStateOf<AmapSdkState?>(null) }
    val shown = privacyShown || privacyAgreed.value
    val privacy = AmapPrivacyConsent(shown, shown, privacyAgreed.value)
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
        fun changeSelection(next: MapSelection) {
            navigationJob?.cancel()
            message = ""
            onSelectionChange(next)
        }
        fun select(place: MapPlace) { changeSelection(selection.copy(eventId = place.ref.eventId)) }
        var sharedMarkerId by rememberSaveable(selection.dayId) { mutableStateOf<String?>(null) }
        val markerPlace = map.places.find { it.ref.eventId == sharedMarkerId }
        if (markerPlace != null) WarmSheet(onDismissRequest = { sharedMarkerId = null }) {
            Text("选择活动", style = MaterialTheme.typography.titleSmall)
            map.places.filter { it.coordinate == markerPlace.coordinate }.forEach { place ->
                WarmSheetAction(place.title, ItineraryIcons.image(place.icon), {
                    sharedMarkerId = null
                    select(place)
                })
            }
        }
        fun navigate(place: MapPlace) {
            if (busy) return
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
            val cardMaxHeight = maxHeight * .48f
            val dateFilters = rememberLazyListState()
            val dates = buildList<Pair<String?, String>> {
                add(null to "全部")
                map.days.forEach { add(it.id to it.label) }
                if (map.hasUnscheduled) add("" to "未排期")
            }
            val activeFilter = dates.indexOfFirst { it.first == selection.dayId }
            val fontScale = LocalDensity.current.fontScale
            val density = LocalDensity.current
            val dateStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
            val textMeasurer = rememberTextMeasurer()
            val dateCellWidth = (maxWidth - 24.dp) / minOf(dates.size, 5)
            LaunchedEffect(activeFilter, maxWidth, fontScale, gaps.fontScale, gaps.horizontalGapDp) {
                if (activeFilter >= 0) {
                    val layout = snapshotFlow { dateFilters.layoutInfo }.first { it.totalItemsCount > activeFilter }
                    val item = layout.visibleItemsInfo.firstOrNull { it.index == activeFilter }
                    if (item == null || item.offset < layout.viewportStartOffset ||
                        item.offset + item.size > layout.viewportEndOffset) {
                        dateFilters.scrollToItem(activeFilter)
                    }
                }
            }
            Column(Modifier.fillMaxSize()) {
                WarmTopBar(map.title, onBack = back) {
                    WarmActionButton("路线", { leave { onRoutes(selection.tripId, selection.dayId) } },
                        Modifier.heightIn(min = 48.dp), style = WarmActionStyle.text)
                    WarmIconButton(WarmIcons.settings, "设置", { leave { onSettings(selection.tripId) } })
                }
                LazyRow(Modifier.fillMaxWidth().selectableGroup(), state = dateFilters,
                    contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(dates) { (dayId, label) ->
                        val selected = selection.dayId == dayId
                        val labelWidth = with(density) { textMeasurer.measure(label, dateStyle, softWrap = false).size.width.toDp() }
                        Box(Modifier.width(maxOf(dateCellWidth, labelWidth + 26.dp)).heightIn(min = 48.dp)
                            .clip(CircleShape).selectable(selected, role = Role.Tab,
                                onClick = { if (!selected) changeSelection(selection.copy(dayId = dayId, eventId = null)) }),
                            contentAlignment = Alignment.Center) {
                            Text(label, Modifier.widthIn(min = 63.dp)
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp), style = dateStyle,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                val selected = map.selected
                val mapReady = offlineMap != null || sdkState == AmapSdkState.Initialized
                val needsPlaceList = !mapReady || map.places.any { it.coordinate == null }
                val cardOverlap = if (selected != null && !needsPlaceList) 12.dp else 0.dp
                Column(Modifier.weight(1f), verticalArrangement =
                    Arrangement.spacedBy(-cardOverlap)) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer)) {
                        val pickEvent: (String) -> Unit = { id ->
                            map.places.find { it.ref.eventId == id }?.let { place ->
                                if (map.places.count { it.coordinate == place.coordinate } > 1) sharedMarkerId = id
                                else select(place)
                            }
                        }
                        if (offlineMap != null) {
                            offlineMap(map.content, Modifier.fillMaxSize(), pickEvent)
                        } else {
                            AmapSdkView(sdkSession, sdkRevision, privacy, map.content, Modifier.fillMaxSize(),
                                onState = { state ->
                                    sdkState = state
                                    onSdkState?.invoke(state)
                                }, onPickEvent = pickEvent, logoBottomInset = cardOverlap + 4.dp)
                        }
                        if (!mapReady) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(WarmIcons.map, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                                when (sdkState) {
                                    AmapSdkState.NotConfigured, AmapSdkState.RequiresConfiguration -> {
                                        Text("配置高德地图服务后显示地图", style = MaterialTheme.typography.bodyLarge)
                                        WarmActionButton("服务配置", { leave(onConfigureServices) })
                                    }
                                    AmapSdkState.PrivacyRequired -> {
                                        Text("地图由高德地图 Android SDK（北京高德图强科技有限公司）提供。为展示地图，SDK会按其政策处理设备、应用及网络信息。", style = MaterialTheme.typography.bodySmall)
                                        WarmActionButton("高德地图开放平台隐私权政策", {
                                            leave {
                                                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://lbs.amap.com/pages/privacy/"))) }
                                                catch (_: ActivityNotFoundException) { message = "当前设备无法打开隐私政策链接。" }
                                            }
                                        }, style = WarmActionStyle.text)
                                        SideEffect { privacyShown = true }
                                        WarmActionButton("同意并显示地图", { privacyAgreed.value = true }, enabled = privacyShown)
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
                    }
                    if (needsPlaceList && map.places.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                            map.places.forEach { place -> FilterChip(map.selected?.ref?.eventId == place.ref.eventId, { select(place) },
                                { Text(place.title) }, Modifier.heightIn(min = 48.dp)) }
                        }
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

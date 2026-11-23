package me.travel.journal.ui.map

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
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
import me.travel.journal.ui.theme.LocalDisplayPreferences

/** Root owns these IDs and callbacks; this page never stores a second workspace or advances a journey. */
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
    onSdkState: ((AmapSdkState) -> Unit)? = null,
    privacyAgreed: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) },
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
                                unavailableName = navigation.name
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
            val activeFilter = when (selection.dayId) {
                null -> 0
                "" -> if (map.hasUnscheduled) map.days.size + 1 else null
                else -> map.days.indexOfFirst { it.id == selection.dayId } + 1
            }
            val fontScale = LocalDensity.current.fontScale
            LaunchedEffect(activeFilter, maxWidth, fontScale, gaps.fontScale, gaps.horizontalGapDp) {
                if (activeFilter != null) {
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
                    WarmActionButton("路线", { leave { onRoutes(selection.tripId, selection.dayId) } }, style = WarmActionStyle.text)
                    WarmActionButton("设置", { leave { onSettings(selection.tripId) } }, style = WarmActionStyle.text)
                }
                LazyRow(Modifier.fillMaxWidth(), state = dateFilters, contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                    item {
                        FilterChip(selection.dayId == null, { changeSelection(selection.copy(dayId = null, eventId = null)) },
                            { Text("全部") }, Modifier.heightIn(min = 48.dp))
                    }
                    items(map.days) { day ->
                        FilterChip(selection.dayId == day.id, { changeSelection(selection.copy(dayId = day.id, eventId = null)) },
                            { Text(day.label) }, Modifier.heightIn(min = 48.dp))
                    }
                    if (map.hasUnscheduled) item {
                        FilterChip(selection.dayId == "", { changeSelection(selection.copy(dayId = "", eventId = null)) },
                            { Text("未排期") }, Modifier.heightIn(min = 48.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer)) {
                    AmapSdkView(sdkSession, sdkRevision, privacy, map.content, Modifier.fillMaxSize(),
                        onState = { state ->
                            sdkState = state
                            onSdkState?.invoke(state)
                        }, onPickEvent = { id -> map.places.find { it.ref.eventId == id }?.let(::select) })
                    if (sdkState != AmapSdkState.Initialized) {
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
                    } else if (map.content.markers.isEmpty()) {
                        Text("当前日期还没有已核实坐标的地点", Modifier.align(Alignment.TopCenter).padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (map.places.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                        map.places.forEach { place -> FilterChip(map.selected?.ref?.eventId == place.ref.eventId, { select(place) },
                            { Text(place.title) }, Modifier.heightIn(min = 48.dp)) }
                    }
                }
                Column(Modifier.fillMaxWidth().heightIn(max = cardMaxHeight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
                    val selected = map.selected
                    if (selected == null) Text(if (map.places.isEmpty()) "该日期还没有活动地点。" else "请选择地点。", Modifier.padding(12.dp))
                    else MapPlaceCard(selected, map.next, busy, onNext = ::select, onNavigate = { navigate(selected) }, onDetail = { leave { onDetail(selected.ref) } })
                    if (message.isNotEmpty()) Text(message, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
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
    WarmCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
            Icon(WarmIcons.place, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Text(place.title, style = MaterialTheme.typography.titleSmall)
        }
        Text("${place.time} · ${place.stay}", style = MaterialTheme.typography.bodySmall)
        Text(place.address.ifEmpty { place.name }, style = MaterialTheme.typography.bodySmall)
        if (next != null) WarmActionButton("下一站  ${next.title}", { onNext(next) }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (fontScale > 1.3f || maxWidth < 260.dp) Column(verticalArrangement = Arrangement.spacedBy(gaps.verticalGapDp.dp)) {
                WarmActionButton("打开导航", onNavigate, Modifier.fillMaxWidth(), enabled = !busy)
                WarmActionButton("详情", onDetail, Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
            } else Row(horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
                WarmActionButton("打开导航", onNavigate, Modifier.weight(1f), enabled = !busy)
                WarmActionButton("详情", onDetail, Modifier.weight(1f), style = WarmActionStyle.tonal)
            }
        }
    }
}

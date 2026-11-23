package me.travel.journal.ui.itinerary

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.DialogInterface
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.application.verifiedMapCoordinate
import me.travel.journal.data.MutationResult
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.services.AmapResult
import me.travel.journal.ui.components.*
import me.travel.journal.ui.map.AmapMapContent
import me.travel.journal.ui.map.AmapMarker
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.max

private const val BeijingExample = "demo-trip-bj-may"
private val RiverExamplePoint = AmapCoordinate(116.4788, 39.949254)

/** One feature host, eleven real states. The root owner supplies navigation and map rendering. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItineraryHost(
    model: ItineraryViewModel, tripId: String, dayId: String?, onDaySelected: (String?) -> Unit,
    onReturn: (DetailOrigin) -> Unit,
    onMap: (String, String?, String?) -> Unit, onSettings: (String) -> Unit,
    onAssessment: (String, String) -> Unit, onTransport: (ActivityRef) -> Unit,
    onAssistant: (String, String?, String?) -> Unit,
    modifier: Modifier = Modifier, assistantName: String = "随行",
    bottomBar: @Composable () -> Unit = {},
    mapContent: (@Composable (AmapMapContent, Modifier) -> Unit)? = null,
) {
    val core by model.workspace.collectAsStateWithLifecycle()
    val extensions by model.extensions.collectAsStateWithLifecycle()
    val timelineState = rememberSaveable(tripId, dayId, saver = LazyListState.Saver) { LazyListState() }
    val shownTripId = when (model.page) {
        ItineraryPage.H01 -> tripId
        ItineraryPage.A_ADD -> model.addTripId
        else -> model.form?.tripId ?: model.target?.tripId ?: tripId
    }
    val trip = remember(core, shownTripId) { model.trip(shownTripId) }
    val located = remember(core, model.target) { model.currentActivity() }
    fun back() { model.back()?.let(onReturn) }
    BackHandler(model.page != ItineraryPage.H01) { back() }
    if (trip == null) {
        WarmFormPage("行程无法打开", modifier, onBack = { onReturn(model.dismissMissing()) }) { Text("该行程已移除或当前工作区无法读取") }
        return
    }
    val ref = model.target
    if (model.page in listOf(ItineraryPage.D_SHOW, ItineraryPage.D_EDIT, ItineraryPage.A_CUSTOM, ItineraryPage.A_MENU) && located == null) {
        WarmFormPage("活动已不存在", modifier, onBack = { onReturn(model.dismissMissing()) }) { Text("返回来源页面后选择其他活动；当前目标不会写入别的活动。") }
        return
    }
    @Composable fun timeline() {
        val coverTripId = trip.getString("id")
        val coverId = remember(extensions, coverTripId) { model.presentation.cover(coverTripId) }
        ItineraryTimeline(model, trip, dayId, coverId, onDaySelected,
            onMap = { onMap(trip.getString("id"), dayId, null) }, onSettings = { onSettings(trip.getString("id")) },
            onAssessment = { id -> onAssessment(trip.getString("id"), id) }, onTransport = onTransport,
            modifier = modifier, bottomBar = bottomBar, listState = timelineState)
    }
    when (model.page) {
        ItineraryPage.H01 -> timeline()
        ItineraryPage.D_SHOW, ItineraryPage.D_EDIT -> {
            val actual = located!!
            val actualRef = ref!!.copy(dayId = actual.dayId)
            val info = remember(extensions, ref.tripId, ref.eventId) { model.presentation.customInfo(ref.tripId, ref.eventId) }
            ItineraryForm("地点详情", modifier, onBack = ::back, centered = false, horizontalPadding = 14.dp,
                topActions = { WarmActionButton("编辑", {
                    if (model.custom == null || model.commitCustom().accepted) model.editCurrent()
                }, style = WarmActionStyle.tonal) }) {
                val location = trip.getJSONObject("locations").optJSONObject(actual.event.optString("locationId"))
                val place = location?.optString("name")?.takeIf(String::isNotBlank) ?: "未匹配"
                val dayIndex = objects(trip.getJSONArray("days")).indexOfFirst { it.getString("id") == actual.dayId }
                val period = slots[actual.event.optString("timeSlot")].orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(actual.event.title(), style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(WarmIcons.place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(place, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(listOf(if (dayIndex >= 0) "Day ${dayIndex + 1}" else "未排期", period).filter(String::isNotBlank).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                val coordinate = verifiedMapCoordinate(location)
                Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)) {
                    if (ref.tripId == BeijingExample && coordinate == RiverExamplePoint) RiverExampleMap(Modifier.fillMaxSize())
                    else Column(Modifier.padding(12.dp).align(Alignment.CenterStart)) {
                        Text(place, style = MaterialTheme.typography.bodyLarge)
                        Text(if (coordinate != null) "在地图查看" else "尚无核实坐标", style = MaterialTheme.typography.bodySmall)
                    }
                    if (mapContent != null && coordinate != null) {
                        val marker = AmapMarker(actualRef.eventId, actual.event.title(), coordinate)
                        mapContent(AmapMapContent(listOf(marker), emptyList(), coordinate, marker.eventId), Modifier.fillMaxSize())
                    }
                    Box(Modifier.matchParentSize().semantics { contentDescription = "在地图查看" }.clickable(role = Role.Button) {
                        if (model.custom == null || model.commitCustom().accepted) onMap(ref.tripId, actual.dayId, ref.eventId)
                    })
                }
                Column {
                    WarmInfoRow("计划时间", eventClock(actual.event), icon = WarmIcons.trip)
                    WarmInfoRow("停留时长", visitText(actual.event), icon = WarmIcons.clock)
                    WarmInfoRow("地点", place, icon = WarmIcons.place)
                    WarmInfoRow("地址", location?.optString("addr")?.takeIf(String::isNotBlank) ?: "未填写", icon = WarmIcons.map)
                    if (actual.event.optString("note").isNotEmpty()) WarmInfoRow("备注", actual.event.optString("note"), icon = ItineraryIcons.image("note"))
                    info.forEachIndexed { index, row ->
                        if (model.custom?.id == row.getString("id")) CustomFields(model)
                        else WarmInfoRow(row.getString("name"), row.optString("value"),
                            Modifier.clickable(role = Role.Button) {
                                model.openCustom(row.getString("id"), fullPage = index > 0)
                            }, icon = ItineraryIcons.image(row.optString("iconId")))
                    }
                    if (model.page == ItineraryPage.D_EDIT && info.none { it.getString("id") == model.custom?.id }) CustomFields(model)
                    IconButton(model::addCustom, Modifier.size(48.dp)) {
                        Icon(ItineraryIcons.plus, "新增自定义信息", Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Feedback(model.message)
            }
        }
        ItineraryPage.A_CUSTOM -> ItineraryForm("自定义信息", modifier, onBack = ::back,
            topActions = { WarmActionButton("完成", { model.commitCustom() }, style = WarmActionStyle.text) }) {
            CustomFields(model, located!!.event); Feedback(model.message)
        }
        ItineraryPage.E04 -> {
            val draft = model.form!!
            val preset = listOf(30, 60, 90).firstOrNull { minutes ->
                draft.minimum.toDoubleOrNull() == minutes.toDouble() && draft.maximum.toDoubleOrNull() == minutes.toDouble()
            }
            var customDuration by rememberSaveable(draft.tripId, draft.eventId) { mutableStateOf(preset == null && (draft.minimum.isNotEmpty() || draft.maximum.isNotEmpty())) }
            var more by rememberSaveable(draft.tripId, draft.eventId) { mutableStateOf(false) }
            ItineraryForm(if (draft.eventId == null) "添加活动" else "编辑地点", modifier, onBack = ::back, centered = false,
                actions = { WarmActionButton("保存修改", { model.saveActivity() }, Modifier.fillMaxWidth()) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActivityIconButton(ItineraryIcons.image(draft.icon), "选择活动图标") { model.openIcons(IconTarget.activity) }
                    WarmInput(draft.title, { value -> model.updateForm { it.copy(title = value) } }, "活动名称", Modifier.weight(1f))
                }
                EditorInfoLink("地点", draft.placeName.ifBlank { "未匹配，点击搜索" }, WarmIcons.place) { model.openSearch() }
                ItineraryDateField("${itineraryDay(trip, draft.dayId)} · ${formClock(draft)}") {
                    model.openTime(TimeCaller.activity)
                }
                Text("停留时长", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90).forEach { minutes -> ItineraryPill("${minutes}分钟", !customDuration && preset == minutes, {
                        customDuration = false
                        model.updateForm { it.copy(minimum = minutes.toString(), maximum = minutes.toString()) }
                    }) }
                    ItineraryPill("自定义", customDuration, { customDuration = true })
                }
                if (customDuration) {
                    WarmInput(draft.minimum, { value -> model.updateForm { it.copy(minimum = value) } }, "最少停留（分钟）",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    WarmInput(draft.maximum, { value -> model.updateForm { it.copy(maximum = value) } }, "最多停留（分钟）",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                EditorInfoLink("预约", "预约与固定时间", WarmIcons.trip, true, model::openAppointment)
                WarmInput(draft.note, { value -> model.updateForm { it.copy(note = value) } }, "备注")
                WarmActionButton(if (more) "收起其他操作" else "其他操作", { more = !more }, style = WarmActionStyle.text)
                if (more) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        slots.forEach { (id, label) -> ItineraryPill(label, draft.slot == id, { model.updateForm { it.copy(slot = id) } }) }
                    }
                    if (draft.eventId != null) {
                        if (located?.dayId == draft.dayId) {
                            val events = if (draft.dayId.isEmpty()) trip.getJSONArray("unscheduled") else
                                objects(trip.getJSONArray("days")).first { it.getString("id") == draft.dayId }.getJSONArray("events")
                            val index = objects(events).indexOfFirst { it.getString("id") == draft.eventId }
                            if (index >= 0 && events.length() > 1) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WarmActionButton("立即上移", { model.shift(-1) }, Modifier.weight(1f), enabled = index > 0, style = WarmActionStyle.tonal)
                                    WarmActionButton("立即下移", { model.shift(1) }, Modifier.weight(1f), enabled = index < events.length() - 1, style = WarmActionStyle.tonal)
                                }
                            }
                        }
                        WarmActionButton("删除活动", model::requestDelete, style = WarmActionStyle.destructive)
                    }
                }
                Feedback(model.message)
            }
        }
        ItineraryPage.A_ICONS -> ItineraryForm("选择图标", modifier, onBack = ::back) {
            model.availableIcons().chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { icon ->
                        val selected = model.selectedIcon() == icon.id
                        val shape = RoundedCornerShape(18.dp)
                        Surface(Modifier.weight(1f).clip(shape).selectable(selected, onClick = { model.chooseIcon(icon.id) }, role = Role.RadioButton),
                            color = MaterialTheme.colorScheme.primaryContainer, shape = shape,
                            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                            Box {
                                Column(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                                    Icon(icon.vector, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurface)
                                    Text(icon.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (selected) Icon(WarmIcons.check, "已选择", Modifier.align(Alignment.TopEnd).padding(8.dp).size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        ItineraryPage.A_SEARCH -> PlaceSearch(model, shownTripId, ::back, modifier)
        ItineraryPage.A_TIME -> {
            val draft = model.time!!
            val activity = draft.caller == TimeCaller.activity
            ItineraryForm("日期与时间", modifier, onBack = ::back, actions = {
                WarmActionButton("确认", { model.applyTime() }, Modifier.fillMaxWidth().semantics {
                    contentDescription = if (activity) "确认固定开始与停留" else "确认到达时间"
                })
            }) {
                if (activity) DayChooser(trip, draft.dayId,
                    { id -> model.updateTime { it.copy(dayId = id) } }, model::createDate, inCard = true)
                val start: @Composable () -> Unit = {
                    TimeChoice(if (activity) "开始时间" else "到达时间", if (activity) "开始" else "到达", draft.start) {
                        minute -> model.updateTime { it.copy(start = minute) }
                    }
                }
                if (activity) {
                    val end: @Composable () -> Unit = { TimeChoice("结束时间", "结束", draft.end) { minute -> model.updateTime { it.copy(end = minute) } } }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        if (maxWidth >= 300.dp && LocalDensity.current.fontScale <= 1.3f) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) { start() }
                                Column(Modifier.weight(1f)) { end() }
                            }
                        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { start(); end() }
                    }
                    if (draft.dayId != model.form?.dayId) WarmActionButton("仅保存日期", model::applyTimeDay, style = WarmActionStyle.text)
                } else start()
                Feedback(model.message)
            }
        }
        ItineraryPage.A_APPOINTMENT -> {
            val draft = model.appointment!!
            ItineraryForm("预约与固定时间", modifier, onBack = ::back,
                actions = { WarmActionButton("保存", { model.applyAppointment() }, Modifier.fillMaxWidth().semantics { contentDescription = "保存预约设置" }) }) {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(draft.enabled, role = Role.Switch,
                        onValueChange = { value -> model.updateAppointment { it.copy(enabled = value) } }).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("固定到达时间", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Switch(draft.enabled, null)
                    }
                }
                ItineraryValueCard("到达时间", draft.minute?.let { dayClock(it * 60) } ?: "未选择") { model.openTime(TimeCaller.appointment) }
                Feedback(model.message)
            }
        }
        ItineraryPage.A_MENU, ItineraryPage.A_ADD -> {
            timeline()
            val menu = model.page == ItineraryPage.A_MENU
            WarmSheet(onDismissRequest = ::back) {
                Column(Modifier.fillMaxWidth().heightIn(min = if (menu) 336.dp else 280.dp)
                    .verticalScroll(rememberScrollState()).padding(16.dp)) {
                    if (menu) {
                        Text(located!!.event.title(), style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading))
                        ItinerarySheetRow("查看详情", WarmIcons.place) { model.openDetail(ref!!.copy(dayId = located.dayId)) }
                        ItinerarySheetRow("编辑活动", ItineraryIcons.edit, model::editCurrent)
                        ItinerarySheetRow("在后面添加活动", ItineraryIcons.plus, model::addAfterCurrent)
                    } else {
                        Text("添加活动", style = MaterialTheme.typography.titleLarge)
                        ItinerarySheetRow("搜索地点", WarmIcons.search) { model.openSearch(fromAdd = true) }
                        ItinerarySheetRow("手动添加", ItineraryIcons.plus) { model.startManual() }
                        ItinerarySheetRow("交给$assistantName", WarmIcons.explore) {
                            val contextTrip = model.addTripId; val contextDay = model.addDayId; val anchor = model.addAnchorId
                            back(); onAssistant(contextTrip, contextDay, anchor)
                        }
                        if (dayId == null && model.addAnchorId == null) {
                            DayChooser(trip, model.addDayId, model::selectAddDay, model::createDate)
                        }
                    }
                    WarmActionButton("取消", ::back, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
                    Feedback(model.message)
                }
            }
        }
    }
    if (model.deleteConfirmation) AlertDialog(onDismissRequest = model::cancelDelete,
        title = { Text("删除活动？") }, text = { Text(located?.event?.title() ?: model.form?.title.orEmpty()) },
        confirmButton = { WarmActionButton("确认删除", {
            val origin = model.target?.detailOrigin ?: DetailOrigin.H01
            if (model.deleteActivity().accepted) onReturn(origin)
        }, style = WarmActionStyle.destructive) },
        dismissButton = { WarmActionButton("取消", model::cancelDelete, style = WarmActionStyle.text) })
}

@Composable
private fun ItineraryTimeline(model: ItineraryViewModel, trip: JSONObject, dayId: String?, coverId: String?,
    onDaySelected: (String?) -> Unit, onMap: () -> Unit, onSettings: () -> Unit,
    onAssessment: (String) -> Unit, onTransport: (ActivityRef) -> Unit,
    modifier: Modifier, bottomBar: @Composable () -> Unit, listState: LazyListState) {
    val preferences = LocalDisplayPreferences.current
    val days = objects(trip.getJSONArray("days"))
    val tripId = trip.getString("id")
    val displayed = if (dayId == "") listOf("" to trip.getJSONArray("unscheduled")) else
        days.filter { dayId == null || it.getString("id") == dayId }.map { it.getString("id") to it.getJSONArray("events") }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.systemBars)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("行程", Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
            WarmIconButton(WarmIcons.map, "打开地图", onMap)
            WarmIconButton(WarmIcons.settings, "行程设置", onSettings)
        }
        Cover(model, trip, coverId, Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            onAssessment = dayId?.takeIf(String::isNotEmpty)?.let { id -> { onAssessment(id) } })
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
            ItineraryPill("全部", dayId == null, { onDaySelected(null) }, quiet = true)
            days.forEachIndexed { index, day ->
                val id = day.getString("id")
                ItineraryPill("Day ${index + 1}", dayId == id, { onDaySelected(id) }, quiet = true)
            }
            ItineraryPill("未排期", dayId == "", { onDaySelected("") }, quiet = true)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy((preferences.verticalGapDp - 8).dp)) {
                displayed.forEach { (actualDay, events) ->
                    val day = days.find { it.getString("id") == actualDay }
                    if (dayId == null) item(key = "day:$actualDay") {
                        Text(day!!.title(), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    val ordered = objects(events)
                    items(ordered, key = { it.getString("id") }) { event ->
                        val ref = ActivityRef(tripId, actualDay, event.getString("id"))
                        val fixed = jsonNumber(event.opt("fixedStart"))
                        val exact = exactVisit(event)
                        val start = fixed?.let { dayClock(it * 60) } ?: slots[event.optString("timeSlot")].orEmpty().ifBlank { "未定" }
                        val end = if (fixed != null && exact != null) dayClock((fixed + exact) * 60) else null
                        val location = trip.getJSONObject("locations").optJSONObject(event.optString("locationId"))
                        val index = ordered.indexOfFirst { it.getString("id") == ref.eventId }
                        val hasNext = index < ordered.lastIndex
                        val leg = if (hasNext) day?.optJSONObject("plan")?.optJSONArray("legs")?.let(::objects)?.find {
                                it.optString("from") == ref.eventId && it.optString("to") == ordered[index + 1].getString("id")
                            } else null
                        TimelineActivity(start, end, event, location, index > 0, hasNext, leg,
                            { model.openDetail(ref) }, { model.openMenu(ref) }, { onTransport(ref) })
                    }
                }
                if (displayed.all { it.second.length() == 0 }) item { Text("这一天还没有活动", style = MaterialTheme.typography.bodyLarge) }
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(16.dp).size(48.dp).clip(CircleShape)
                .semantics { contentDescription = "添加活动" }.clickable(role = Role.Button) { model.beginAdd(tripId, dayId) },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(ItineraryIcons.plus, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        bottomBar()
    }
}

@Composable
private fun ItineraryPill(label: String, selected: Boolean, onSelect: () -> Unit, quiet: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
        .selectable(selected, onClick = onSelect, role = if (quiet) Role.Tab else Role.RadioButton),
        contentAlignment = Alignment.Center) {
        Text(label, Modifier.background(when {
            selected -> colors.primary
            quiet -> Color.Transparent
            else -> colors.primaryContainer
        }, CircleShape).padding(horizontal = 13.dp, vertical = 5.dp), style = MaterialTheme.typography.bodySmall,
            color = when { selected -> colors.onPrimary; quiet -> colors.onSurfaceVariant; else -> colors.primary })
    }
}

@Composable
private fun TimelineActivity(start: String, end: String?, event: JSONObject, location: JSONObject?, hasPrevious: Boolean,
    hasNext: Boolean, leg: JSONObject?, onDetail: () -> Unit, onMore: () -> Unit, onTransport: () -> Unit) {
    val preferences = LocalDisplayPreferences.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val timeStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
    val timeWidth = with(density) {
        maxOf(measurer.measure(start, timeStyle, softWrap = false).size.width,
            end?.let { measurer.measure(it, timeStyle, softWrap = false).size.width } ?: 0).toDp()
    }.plus(4.dp).coerceAtLeast(56.dp)
    val textWidth = with(density) { measurer.measure("活动地点", MaterialTheme.typography.bodyLarge, softWrap = false).size.width.toDp() }
    val axisWidth = 12.dp
    val gap = preferences.horizontalGapDp.dp + axisWidth
    val verticalGap = (preferences.verticalGapDp - 8).dp
    val line = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = ((maxWidth - timeWidth - gap) * preferences.cardWidthRatio).coerceAtMost(260.dp)
        val alongside = cardWidth >= (textWidth + 24.dp).coerceAtLeast(160.dp)
        val railX = timeWidth + gap / 2
        Column {
            WarmActivityCard(start, end, event.title(), location?.optString("name")?.takeIf(String::isNotBlank) ?: "地点未匹配",
                onDetail, onMore, modifier = if (alongside) Modifier.drawBehind {
                    val x = railX.toPx()
                    val y = size.height / 2
                    drawLine(line, Offset(x, if (hasPrevious) 0f else y), Offset(x, if (hasNext) size.height else y), 1.dp.toPx())
                    drawCircle(background, 3.5.dp.toPx(), Offset(x, y))
                    drawCircle(dot, 3.5.dp.toPx(), Offset(x, y), style = Stroke(1.5.dp.toPx()))
                } else Modifier, icon = ItineraryIcons.image(event.optString("icon")), timeRail = axisWidth)
            if (hasNext) {
                val trafficModifier = if (alongside) Modifier.drawBehind {
                    val x = railX.toPx()
                    drawLine(line, Offset(x, 0f), Offset(x, size.height + verticalGap.toPx()), 1.dp.toPx())
                }.padding(start = timeWidth + gap) else Modifier
                WarmTrafficSlot(trafficText(leg), onTransport, trafficModifier, icon = ItineraryIcons.traffic(leg?.optString("mode")))
            }
        }
    }
}

@Composable
private fun Cover(model: ItineraryViewModel, trip: JSONObject, assetId: String?, modifier: Modifier, onAssessment: (() -> Unit)?) {
    val context = LocalContext.current
    val demoCover = assetId == null && trip.getString("id") == BeijingExample
    val image by produceState<Bitmap?>(null, assetId, demoCover) {
        value = if (demoCover) withContext(Dispatchers.IO) {
            context.assets.open("b01-itinerary/temple-photo.png").use { BitmapFactory.decodeStream(it) }
        } else if (assetId != null) withContext(Dispatchers.IO) {
            val path = model.presentation.assets.file(assetId).path
            val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, dimensions)
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                inSampleSize = max(dimensions.outWidth / 1080, dimensions.outHeight / 420).coerceAtLeast(1)
            })
        } else null
    }
    val coverColor = if (demoCover) Color(0xff558da8) else MaterialTheme.colorScheme.surfaceVariant
    val hasPhoto = image != null || demoCover
    val textColor = if (hasPhoto) Color.White else MaterialTheme.colorScheme.onSurface
    val days = objects(trip.getJSONArray("days"))
    val placeCount = days.sumOf { it.getJSONArray("events").length() } + trip.getJSONArray("unscheduled").length()
    val subtitle = listOf(trip.optString("city"), "${days.size}天", "${placeCount}个地点").filter(String::isNotBlank).joinToString(" · ")
    BoxWithConstraints(modifier.clip(RoundedCornerShape(14.dp)).background(coverColor)) {
        val coverHeight = maxWidth * 7 / 18
        image?.let { bitmap ->
            Box(Modifier.matchParentSize()) {
                Image(bitmap.asImageBitmap(), "行程封面", Modifier.align(Alignment.CenterEnd)
                    .fillMaxWidth(if (demoCover) 7f / 12 else 1f).fillMaxHeight(), contentScale = ContentScale.Crop)
            }
            val shade = if (demoCover) Color(0xff386175) else Color.Black.copy(alpha = .72f)
            val gradient = if (demoCover) Brush.horizontalGradient(0f to shade,
                .40f to shade.copy(alpha = .98f), .70f to shade.copy(alpha = 0f))
            else Brush.horizontalGradient(0f to shade, .40f to shade, 1f to Color.Transparent)
            Box(Modifier.matchParentSize().background(gradient))
        }
        Column(Modifier.fillMaxWidth().heightIn(min = coverHeight).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(trip.title(), style = MaterialTheme.typography.titleLarge, color = textColor)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = textColor)
            }
            if (onAssessment != null) Button(onAssessment,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Icon(WarmIcons.clock, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("时间评估", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ItineraryForm(title: String, modifier: Modifier, onBack: () -> Unit, centered: Boolean = true,
    horizontalPadding: Dp = 12.dp,
    topActions: @Composable RowScope.() -> Unit = {}, actions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit) {
    val focus = LocalFocusManager.current
    val preferences = LocalDisplayPreferences.current
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.systemBars)
        .imePadding().pointerInput(focus) { detectTapGestures { focus.clearFocus() } }) {
        if (centered) WarmCenteredTopBar(title, onBack, actions = topActions)
        else WarmTopBar(title, onBack = onBack, actions = topActions)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = horizontalPadding, end = horizontalPadding, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp), content = content)
        if (actions != null) Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) { actions() }
    }
}

@Composable
private fun ActivityIconButton(icon: ImageVector, label: String, colored: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer)
        .semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(26.dp),
            tint = if (colored) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CustomFields(model: ItineraryViewModel, event: JSONObject? = null) {
    val draft = model.custom ?: return
    var groupFocused by remember(draft.id) { mutableStateOf(false) }
    var hasBeenFocused by remember(draft.id) { mutableStateOf(false) }
    val focus = remember(draft.id) { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val owningPage = model.page
    LaunchedEffect(groupFocused, hasBeenFocused, draft.id) {
        if (!groupFocused && hasBeenFocused) {
            withFrameNanos { }
            if (!groupFocused && model.custom?.id == draft.id && model.page == owningPage) model.commitCustom()
        }
    }
    LaunchedEffect(draft.id) { focus.requestFocus() }
    Column(Modifier.fillMaxWidth().onFocusChanged { state ->
        groupFocused = state.hasFocus; if (state.hasFocus) hasBeenFocused = true
    }.focusGroup(), verticalArrangement = Arrangement.spacedBy(if (event != null) 0.dp else 8.dp)) {
        val icon: @Composable () -> Unit = {
            ActivityIconButton(ItineraryIcons.image(draft.icon), "更换自定义图标", colored = event != null) {
                model.openIcons(IconTarget.custom)
            }
        }
        val name: @Composable (Modifier) -> Unit = { field ->
            WarmInput(draft.name, { value -> model.updateCustom { it.copy(name = value) } }, "名称", field.focusRequester(focus))
        }
        val content: @Composable (Modifier) -> Unit = { field ->
            WarmInput(draft.value, { value -> model.updateCustom { it.copy(value = value) } }, "内容", field,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (model.commitCustom().accepted) keyboard?.hide()
                }))
        }
        if (event != null) {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(ItineraryIcons.image(event.optString("icon")), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(event.title(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    icon()
                }
            }
            name(Modifier); content(Modifier)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 300.dp && LocalDensity.current.fontScale <= 1.15f && LocalDisplayPreferences.current.fontScale <= 1.15f) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        icon(); name(Modifier.width(80.dp)); content(Modifier.weight(1f))
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { icon(); name(Modifier); content(Modifier) }
            }
        }
    }
}

@Composable
private fun PlaceSearch(model: ItineraryViewModel, tripId: String, back: () -> Unit, modifier: Modifier) {
    val search by model.suggestions.state.collectAsStateWithLifecycle()
    val resolve by model.resolution.state.collectAsStateWithLifecycle()
    ItineraryForm("搜索地点", modifier, onBack = back) {
        val tint = MaterialTheme.colorScheme.primaryContainer
        TextField(model.query, model::search, Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = "地点名称" },
            placeholder = { Text("地点名称") }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
            leadingIcon = { WarmIconButton(WarmIcons.search, "搜索", { if (model.query.isNotBlank()) model.search(model.query) }) },
            trailingIcon = { if (model.query.isNotEmpty()) WarmIconButton(ItineraryIcons.close, "清除", model::clearSearch) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (model.query.isNotBlank()) model.search(model.query) }),
            shape = CircleShape, colors = TextFieldDefaults.colors(focusedContainerColor = tint, unfocusedContainerColor = tint,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        if (search.result is AmapResult.Pending || resolve.result is AmapResult.Pending)
            WarmActionButton("取消请求", model::cancelPlaceRequest, style = WarmActionStyle.text)
        when (val result = search.result) {
            is AmapResult.Ready -> {
                result.value.forEach { candidate ->
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { model.resolve(candidate) },
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(WarmIcons.place, null, Modifier.size(24.dp))
                            Column(Modifier.weight(1f)) {
                                Text(candidate.name, style = MaterialTheme.typography.titleSmall)
                                Text(candidate.address.ifBlank { candidate.district }, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (tripId == BeijingExample && candidate.coordinate == RiverExamplePoint) {
                            RiverExampleMap(Modifier.fillMaxWidth().aspectRatio(336f / 208).clip(RoundedCornerShape(14.dp)))
                        }
                    }
                }
                if (result.value.isEmpty() && model.query.isNotBlank()) Text("没有匹配候选，可以保留原始名称")
            }
            else -> AmapFeedback(result, search.input != null)
        }
        if (resolve.input != null) AmapFeedback(resolve.result, true)
        val matches = search.result as? AmapResult.Ready
        val resolveStopped = resolve.input != null && resolve.result !is AmapResult.Pending
        if (model.query.isNotBlank() && (matches?.value.isNullOrEmpty() || resolveStopped)) {
            WarmActionButton("使用此名称（未匹配）", model::useUnmatchedName, style = WarmActionStyle.tonal)
        }
        Feedback(model.message)
    }
}

@Composable
private fun RiverExampleMap(modifier: Modifier) {
    val context = LocalContext.current
    val image by produceState<Bitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("b01-itinerary/river-map.png").use { BitmapFactory.decodeStream(it) }
        }
    }
    image?.let { Image(it.asImageBitmap(), "亮马河示例地图预览", modifier, contentScale = ContentScale.Crop) }
}

@Composable
private fun AmapFeedback(result: AmapResult<*>, requested: Boolean) {
    val text = when (result) {
        AmapResult.Pending -> "正在查询高德…"
        AmapResult.NotConfigured -> "尚未配置高德Web服务，可以保留未匹配名称"
        AmapResult.Cancelled -> if (requested) "查询已取消" else "输入名称或点击搜索"
        is AmapResult.NeedsInput -> result.fields.joinToString("、")
        is AmapResult.Unsupported -> result.reason
        is AmapResult.Failed -> "${result.provider}：${result.reason}" + result.code?.let { "（$it）" }.orEmpty()
        is AmapResult.Ready -> ""
    }
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ItineraryValueCard(label: String, value: String, showChevron: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (showChevron) Icon(WarmIcons.chevron, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ItineraryDateField(value: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.bodySmall
    val inset = with(LocalDensity.current) { label.lineHeight.toDp() / 2 }
    Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.outline),
            colors = CardDefaults.outlinedCardColors(containerColor = colors.surface)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = inset, start = 16.dp, end = 16.dp, bottom = 8.dp),
                contentAlignment = Alignment.CenterStart) {
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text("日期与起止时间", Modifier.offset(y = -inset).padding(start = 12.dp)
            .background(colors.background).padding(horizontal = 4.dp),
            style = label, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun EditorInfoLink(label: String, value: String, icon: ImageVector, chevron: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val preferences = LocalDisplayPreferences.current
    val gap = preferences.horizontalGapDp.dp
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).background(colors.primaryContainer, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val labelText: @Composable () -> Unit = {
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            val valueText: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(value, Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading))
                    if (chevron) Icon(WarmIcons.chevron, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                }
            }
            if (maxWidth >= 220.dp && LocalDensity.current.fontScale <= 1.15f && preferences.fontScale <= 1.15f) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Box(Modifier.width(80.dp)) { labelText() }
                    Box(Modifier.weight(1f)) { valueText() }
                }
            } else Column { labelText(); valueText() }
        }
    }
}

@Composable
private fun ItinerarySheetRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun DayChooser(trip: JSONObject, selected: String?, choose: (String) -> Unit, create: (String) -> MutationResult, inCard: Boolean = false) {
    var show by rememberSaveable { mutableStateOf(false) }
    var calendarSeed by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var createError by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val days = objects(trip.getJSONArray("days"))
    val label = if (selected == null) "请选择具体日期" else itineraryDay(trip, selected)
    if (inCard) ItineraryValueCard("日期", itineraryDay(trip, selected), showChevron = false) { show = true }
    else WarmInfoRow("日期", label, onClick = { show = true })
    if (show) AlertDialog(onDismissRequest = { show = false }, title = { Text("选择日期") }, text = {
        Column {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(days, key = { _, day -> day.getString("id") }) { index, day ->
                    val id = day.getString("id")
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected == id,
                        onClick = { choose(id); show = false }, role = Role.RadioButton), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected == id, null)
                        Text("Day ${index + 1}", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                item { WarmActionButton("未排期", { choose(""); show = false }, style = WarmActionStyle.text) }
            }
            WarmActionButton("新建日期", {
                val seed = LocalDate.parse(calendarSeed)
                DatePickerDialog(context, { _, year, month, day ->
                    calendarSeed = LocalDate.of(year, month + 1, day).toString()
                    val result = create(calendarSeed)
                    createError = result.message
                    if (result.accepted) show = false
                }, seed.year, seed.monthValue - 1, seed.dayOfMonth).show()
            }, style = WarmActionStyle.tonal)
            Feedback(createError)
        }
    }, confirmButton = { WarmActionButton("取消", { show = false }, style = WarmActionStyle.text) })
}

@Composable
private fun TimeChoice(label: String, heading: String, value: Double?, choose: (Double) -> Unit) {
    val context = LocalContext.current
    fun openClock() {
        val initial = value?.toInt()?.rem(1440) ?: LocalTime.now().let { it.hour * 60 + it.minute }
        var nextDay = value != null && value >= 1440
        val dialog = TimePickerDialog(context,
            { _, hour, minute -> choose((hour * 60 + minute + if (nextDay) 1440 else 0).toDouble()) },
            initial / 60, initial % 60, true)
        fun dayAction() = if (nextDay) "改为当天" else "设为次日"
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL, dayAction(), null as DialogInterface.OnClickListener?)
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_NEUTRAL).apply {
                setOnClickListener {
                    nextDay = !nextDay
                    text = dayAction()
                }
            }
        }
        dialog.show()
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(heading, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp)) {
            Column {
                @Composable fun nearby(delta: Int) {
                    if (value == null) return
                    val next = value + delta
                    // Day changes are explicit in the time picker.
                    if (next >= 0 && (next / 1440).toInt() == (value / 1440).toInt()) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { choose(next) }.padding(8.dp),
                            contentAlignment = Alignment.Center) {
                            Text(dayClock(next * 60), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                nearby(-15)
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                    .semantics { contentDescription = label }.clickable(role = Role.Button, onClick = ::openClock).padding(8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(value?.let { dayClock(it * 60) } ?: "未选择", style = MaterialTheme.typography.headlineMedium)
                }
                nearby(15)
            }
        }
    }
}

private fun itineraryDay(trip: JSONObject, id: String?): String = when (id) {
    null -> "请选择日期"
    "" -> "未排期"
    else -> objects(trip.getJSONArray("days")).indexOfFirst { it.getString("id") == id }
        .takeIf { it >= 0 }?.let { "Day ${it + 1}" } ?: "原日期已移除"
}

@Composable private fun Feedback(message: String) {
    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
private fun exactVisit(event: JSONObject): Double? = event.optJSONObject("visit")?.let { visit ->
    jsonNumber(visit.opt("min"))?.takeIf { it == jsonNumber(visit.opt("max")) }
}
private fun visitText(event: JSONObject): String {
    val visit = event.optJSONObject("visit") ?: return "未设置"
    val minimum = jsonNumber(visit.opt("min")); val maximum = jsonNumber(visit.opt("max"))
    return when { minimum != null && minimum == maximum -> "${numberText(minimum)}分钟"
        minimum != null && maximum != null -> "${numberText(minimum)}–${numberText(maximum)}分钟"
        minimum != null -> "至少${numberText(minimum)}分钟"; maximum != null -> "至多${numberText(maximum)}分钟"; else -> "未设置" }
}
private fun eventClock(event: JSONObject): String = jsonNumber(event.opt("fixedStart"))?.let { start ->
    dayClock(start * 60) + (exactVisit(event)?.let { " — ${dayClock((start + it) * 60)}" } ?: "")
} ?: slots[event.optString("timeSlot")].orEmpty().ifBlank { "未固定开始" }
private fun formClock(form: ActivityForm): String = if (form.fixedEnabled && form.fixedMinute != null)
    dayClock(form.fixedMinute * 60) + (form.minimum.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it == form.maximum.toDoubleOrNull() }
        ?.let { " — ${dayClock((form.fixedMinute + it) * 60)}" } ?: "") else "未固定开始"
private fun trafficText(leg: JSONObject?): String {
    if (leg == null) return "交通待查询"
    val mode = modes[leg.optString("mode")] ?: "交通"
    when (leg.optString("queryState")) { "pending" -> return "$mode · 查询中"; "failed" -> return "$mode · 查询失败"
        "cancelled" -> return "$mode · 查询已取消"; "changed" -> return "$mode · 路线待更新" }
    val estimate = leg.optJSONObject("estimate")
    val seconds = jsonNumber(estimate?.opt("seconds"))
    return if (estimate?.optString("status") == "real" && seconds != null && seconds >= 0)
        "$mode · 约${ceil(seconds / 60).toInt()}分钟" else "$mode · 待查询"
}

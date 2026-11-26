package me.travel.journal.ui.dayplan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import kotlin.math.ceil
import me.travel.journal.application.*
import me.travel.journal.clockText
import me.travel.journal.dayClock
import me.travel.journal.jsonNumber
import me.travel.journal.modes
import me.travel.journal.numberText
import me.travel.journal.objects
import me.travel.journal.services.*
import me.travel.journal.title
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

@Composable
internal fun BoundaryFields(model: DayPlanDraftModel, showErrors: Boolean) {
    val input = model.boundary()?.value ?: return
    val errors = if (showErrors) input.issues() else emptyMap()
    val topPadding = (LocalDisplayPreferences.current.cardDensity.paddingDp - 8).dp
    var editTime by rememberSaveable { mutableStateOf<DayPointTarget?>(null) }
    listOf(DayPointTarget.start, DayPointTarget.end).forEach { target ->
        val start = target == DayPointTarget.start
        val title = if (start) "起点" else "终点"
        val timeLabel = if (start) "出发时间" else "目标结束"
        val time = if (start) input.departure else input.deadline
        val nextDay = if (start) input.departureNextDay else input.deadlineNextDay
        val date = if (start) input.departureDate else input.deadlineDate
        val place = if (start) input.start else input.end
        PlanCard(topPadding = topPadding) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanOutlinedSlot(title, place?.name ?: "选择地点", !model.busy) { model.choosePoint(target) }
                errors[if (start) DayBoundaryField.start else DayBoundaryField.end]?.let { BoundaryError(it) }
                val shownTime = date?.let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日 $time" }
                    ?: formattedTime(time, nextDay)
                PlanValueRow(timeLabel, shownTime.ifBlank { "请选择" }, enabled = !model.busy) {
                    editTime = target
                }
                errors[if (start) DayBoundaryField.departure else DayBoundaryField.deadline]?.let { BoundaryError(it) }
            }
        }
        if (editTime == target) {
            val seed = date ?: if (start) {
                input.deadlineDate?.minusDays(if (input.deadlineNextDay && !nextDay) 1 else 0) ?: LocalDate.now()
            } else (input.departureDate ?: LocalDate.now()).plusDays(if (nextDay && !input.departureNextDay) 1 else 0)
            fun edit(selected: LocalDate, clock: String): DayBoundaryInput = if (start) {
                input.copy(departure = clock, departureDate = selected,
                    departureNextDay = nextDay && selected == date)
            } else {
                input.copy(deadline = clock, deadlineDate = selected, deadlineNextDay =
                    if (selected == date) nextDay else input.departureDate?.let { selected > it } ?: nextDay)
            }
            DayDateTimePicker(if (start) "选择出发时间" else "选择结束时间", seed,
                parseDayMinute(time, false) ?: if (start) 8 * 60 + 30 else 20 * 60,
                onDismiss = { editTime = null },
                warning = { selected, clock ->
                    if (start || input.departure.isBlank()) null else edit(selected, clock).issues()[DayBoundaryField.deadline]
                },
                onConfirm = { selected, clock ->
                    model.editBoundary(edit(selected, clock))
                    editTime = null
                })
        }
    }
}

@Composable
internal fun BoundaryError(message: String) {
    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaceFields(snapshot: DayPlanSnapshot, actions: DayPlanActions, model: DayPlanDraftModel, configure: () -> Unit) {
    val requestFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(model.target) {
        requestFocus.requestFocus()
        withFrameNanos { }
        keyboard?.show()
    }
    val shape = RoundedCornerShape(18.dp)
    SearchBar(inputField = {
        SearchBarDefaults.InputField(model.query, model::searchText,
            onSearch = { if (it.isNotBlank()) model.searchPlaces() }, expanded = false, onExpandedChange = {},
            modifier = Modifier.fillMaxWidth().focusRequester(requestFocus).onFocusChanged { focused = it.hasFocus }
                .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant, shape),
            placeholder = { Text("搜索地点", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge) },
            leadingIcon = { Icon(WarmIcons.search, null, Modifier.size(24.dp)) },
            trailingIcon = { PlanIconButton(WarmIcons.close, "清除") { model.searchText("") } },
            colors = SearchBarDefaults.inputFieldColors(cursorColor = colors.primary))
    }, expanded = false, onExpandedChange = {}, modifier = Modifier.fillMaxWidth(), shape = shape,
        colors = SearchBarDefaults.colors(containerColor = colors.primaryContainer),
        tonalElevation = 0.dp, shadowElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {}
    val locations = remember(snapshot.trip) { actions.locations(snapshot) }
    val matches = remember(locations, model.query) {
        if (model.query.isBlank()) emptyList() else locations.filter {
            it.name.contains(model.query.trim(), ignoreCase = true) ||
                it.json().optString("addr").contains(model.query.trim(), ignoreCase = true)
        }
    }
    val providerResults = model.suggestions
    if (model.query.isBlank()) {
        PlanSecondary("常用地点")
        val boundary = model.boundary()?.original
        val ids = listOfNotNull(boundary?.start?.id, boundary?.end?.id)
        (ids.mapNotNull { id -> locations.find { it.id == id } } + locations).distinctBy { it.id }.take(2).forEach {
            LocalPlaceRow(it, snapshot.trip.optString("city")) { model.acceptPoint(it) }
        }
    } else {
        matches.forEach { LocalPlaceRow(it, snapshot.trip.optString("city")) { model.acceptPoint(it) } }
        if (providerResults is AmapResult.Ready && providerResults.value.isEmpty()) {
            WarmActionButton("搜索地点", model::searchPlaces, style = WarmActionStyle.text)
        }
    }
    when (providerResults) {
        is AmapResult.Ready -> providerResults.value.forEach { candidate ->
            PlanPlaceRow(candidate.name, listOf(candidate.district, candidate.address).filter(String::isNotBlank)
                .joinToString(" · "), WarmIcons.place) { model.resolvePlace(candidate) }
        }
        else -> ProviderState(providerResults, configure)
    }
    when (val result = model.resolved) {
        is AmapResult.Ready -> PlanPlaceRow(result.value.name, result.value.address, WarmIcons.place, model::acceptResolved)
        null -> Unit
        else -> ProviderState(result, configure)
    }
}

@Composable
private fun LocalPlaceRow(place: DayPlace, city: String, choose: () -> Unit) {
    val photo = place.json()
    val hotel = place.name.contains("酒店") || place.name.contains("宾馆")
    val district = photo.optString("district").ifBlank { photo.optString("city").ifBlank { city } }
    val description = if (hotel) "酒店" else if (place.name.contains("公园")) "公园" else photo.optString("addr")
    PlanPlaceRow(place.name.ifBlank { "未命名地点" }, listOf(district, description).filter(String::isNotBlank).joinToString(" · "),
        if (hotel) WarmIcons.hotel else WarmIcons.place, choose)
}

@Composable
private fun PlanPlaceRow(label: String, description: String, icon: ImageVector, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(role = Role.Button, onClick = choose).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            if (description.isNotBlank()) PlanSecondary(description)
        }
    }
}

private enum class StayEditor { duration, interval, appointment }

@Composable
internal fun StayFields(snapshot: DayPlanSnapshot, model: DayPlanDraftModel, viewEvent: (String, String, String) -> Unit) {
    val events = objects(snapshot.day.getJSONArray("events"))
    if (events.isEmpty()) {
        PlanSecondary("这一天还没有活动，可先设置当天起终点")
        return
    }
    val index = model.eventIndex().coerceIn(events.indices)
    val event = events[index]
    val id = event.getString("id")
    val edit = model.draft()?.eventEdits?.get(id)
    var editor by rememberSaveable(id) { mutableStateOf<StayEditor?>(null) }
    fun visit(bound: String) = if (edit?.visit?.has(bound) == true) edit.visit.getString(bound) else numberText(event.optJSONObject("visit")?.opt(bound))
    val minimum = visit("min")
    val maximum = visit("max")
    val fixed = jsonNumber(event.opt("fixedStart"))?.toInt()
    val fixedText = if (edit?.values?.has("fixedText") == true) edit.values.getString("fixedText") else fixed?.let(::clockText).orEmpty()
    val nextDay = if (edit?.values?.has("fixedNextDay") == true) edit.values.getBoolean("fixedNextDay") else (fixed ?: 0) >= 1440
    val start = parseDayMinute(fixedText, nextDay)
    val exact = minimum.toDoubleOrNull()?.takeIf { minimum == maximum && it >= 0 }
    val end = if (start == null || exact == null) null else (start + exact).takeIf { it < 2880 }
    val rangeText = when {
        minimum.isBlank() && maximum.isBlank() -> "输入时长"
        minimum == maximum -> "${minimum}分钟"
        else -> "${minimum.ifBlank { "—" }}–${maximum.ifBlank { "—" }}分钟"
    }
    val display = LocalDisplayPreferences.current
    val scale = display.fontScale * LocalDensity.current.fontScale
    Column(verticalArrangement = Arrangement.spacedBy((display.verticalGapDp - 8).dp)) {
        PlanCard(shadow = true) {
            val stacked = scale >= 1.6f
            if (stacked) Text(event.title(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanIconButton(WarmIcons.back, "上一个活动", index > 0 && !model.busy) { model.moveEvent(-1) }
                if (stacked) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        PlanSecondary("${index + 1}/${events.size}")
                    }
                } else {
                    Text(event.title(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    PlanSecondary("${index + 1}/${events.size}")
                }
                PlanIconButton(WarmIcons.chevron, "下一个活动", index < events.lastIndex && !model.busy) { model.moveEvent(1) }
            }
        }
        PlanOutlinedSlot("停留时长", rangeText, !model.busy) { editor = StayEditor.duration }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val optionWidth = maxOf((maxWidth - 12.dp) / 4, 72.dp * maxOf(1f, scale))
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(30, 60, 90, 120).forEach { minutes ->
                val selected = exact == minutes.toDouble()
                Box(Modifier.width(optionWidth).heightIn(min = 48.dp).selectable(selected, enabled = !model.busy, role = Role.RadioButton,
                    onClick = {
                        model.visit(id, "min", minutes.toString())
                        model.visit(id, "max", minutes.toString())
                    }), contentAlignment = Alignment.Center) {
                    Text("${minutes}分钟", Modifier.width(optionWidth - 7.dp).clip(CircleShape).background(
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 4.dp, vertical = 5.dp), textAlign = TextAlign.Center,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    val window = if (start != null && end != null) "${dayClock(start * 60.0)}—${dayClock(end * 60.0)}" else "设置时间区间"
    PlanValueRow("时间区间", window, WarmIcons.clock, enabled = !model.busy) { editor = StayEditor.interval }
    PlanValueRow("预约", "预约与固定时间", WarmIcons.trip, enabled = !model.busy) { editor = StayEditor.appointment }
    events.getOrNull(index + 1)?.let { next ->
        PlanValueRow("下一站", next.title(), WarmIcons.food, enabled = !model.busy) {
            model.stopQueries()
            viewEvent(snapshot.key.tripId, snapshot.key.dayId, next.getString("id"))
        }
    }
    editor?.let { choice ->
        val close = { editor = null }
        when (choice) {
            StayEditor.duration -> DraftEditorPage("停留时长", close) {
                var lower by rememberSaveable { mutableStateOf(minimum) }
                var upper by rememberSaveable { mutableStateOf(maximum) }
                val minutes = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                WarmInput(lower, { lower = it }, "最短停留（分钟）", singleLine = true, keyboardOptions = minutes)
                WarmInput(upper, { upper = it }, "最长停留（分钟）", singleLine = true, keyboardOptions = minutes)
                WarmActionButton("确认", {
                    model.visit(id, "min", lower)
                    model.visit(id, "max", upper)
                    close()
                }, Modifier.fillMaxWidth())
            }
            StayEditor.interval -> DraftEditorPage("日期与时间", close) {
                var starts by rememberSaveable { mutableStateOf(fixedText) }
                var startTomorrow by rememberSaveable { mutableStateOf(nextDay) }
                var ends by rememberSaveable { mutableStateOf(end?.let { clockText(it.toInt()) }.orEmpty()) }
                var endTomorrow by rememberSaveable { mutableStateOf((end ?: 0.0) >= 1440) }
                val startMinute = parseDayMinute(starts, startTomorrow)
                val endMinute = parseDayMinute(ends, endTomorrow)
                WarmInput(starts, { starts = it }, "开始时间", singleLine = true)
                DayToggle("次日开始", startTomorrow) { startTomorrow = it }
                WarmInput(ends, { ends = it }, "结束时间", singleLine = true)
                DayToggle("次日结束", endTomorrow) { endTomorrow = it }
                WarmActionButton("确认", {
                    val duration = (requireNotNull(endMinute) - requireNotNull(startMinute)).toString()
                    model.appointment(id, starts, startTomorrow)
                    model.visit(id, "min", duration)
                    model.visit(id, "max", duration)
                    close()
                }, Modifier.fillMaxWidth(), enabled = startMinute != null && endMinute != null && endMinute > startMinute)
            }
            StayEditor.appointment -> DraftEditorPage("预约与固定时间", close) {
                var text by rememberSaveable { mutableStateOf(fixedText) }
                var tomorrow by rememberSaveable { mutableStateOf(nextDay) }
                var fixedArrival by rememberSaveable { mutableStateOf(fixedText.isNotBlank()) }
                DayToggle("固定到达时间", fixedArrival) { fixedArrival = it }
                if (fixedArrival) {
                    WarmInput(text, { text = it }, "到达时间", singleLine = true)
                    DayToggle("次日预约", tomorrow) { tomorrow = it }
                }
                WarmActionButton("保存预约设置", {
                    model.appointment(id, if (fixedArrival) text else "", fixedArrival && tomorrow)
                    close()
                }, Modifier.fillMaxWidth(), enabled = !fixedArrival || parseDayMinute(text, tomorrow) != null)
            }
        }
    }
}

@Composable
internal fun TransportFields(snapshot: DayPlanSnapshot, actions: DayPlanActions, model: DayPlanDraftModel, configure: () -> Unit) {
    val legs = actions.legs(snapshot)
    if (legs.isEmpty()) { PlanSecondary("请先补充当天起终点"); return }
    val index = model.legIndex()
    if (index !in legs.indices) { PlanSecondary("原活动对应的路段已不存在，请返回重新选择"); return }
    val visible = if (index == 0 && legs.size > 2) listOf(legs.first(), legs.last()) else legs.drop(index).take(2)
    val events = objects(snapshot.day.getJSONArray("events")).associateBy { it.getString("id") }
    val locations = snapshot.trip.getJSONObject("locations")
    var expanded by rememberSaveable(index) { mutableStateOf(false) }
    fun label(node: String, locationId: String): String = if (node == "start" || node == "end")
        locations.optJSONObject(locationId)?.optString("name").orEmpty().ifBlank { if (node == "start") "待选起点" else "待选终点" }
    else events[node]?.title().orEmpty()
    visible.forEach { leg ->
        val key = actions.legKey(leg)
        val selected = leg.optString("mode")
        val ticket = actions.ticket(snapshot, leg)
        val result = model.draft()?.roads?.get(ticket)
        PlanCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label(key.from, leg.optString("fromLocationId")), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                PlanSecondary("→")
                Text(label(key.to, leg.optString("toLocationId")), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val defaultOptions = if (key.from == "start") listOf("driving", "walking") else listOf("walking", "driving")
            val options = if (expanded || selected !in defaultOptions) modes.keys.toList() else defaultOptions
            Column(Modifier.selectableGroup()) {
                options.forEach { option ->
                    val active = selected == option
                    val travel = if (active && realRoad(leg)) "约${ceil(leg.getJSONObject("estimate").getDouble("seconds") / 60).toInt()}分钟"
                        else "待估算"
                    val icon = when (option) {
                        "walking" -> WarmIcons.walk
                        else -> WarmIcons.transport
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(active, enabled = !model.busy, role = Role.RadioButton, onClick = {
                            if (active) model.confirmTransport(key) else model.mode(key, option)
                        }).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(icon, null, Modifier.size(24.dp))
                        val modeName = if (option == "driving") "打车" else modes.getValue(option)
                        Text("$modeName · $travel", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        RadioButton(active, onClick = null, enabled = !model.busy)
                    }
                }
            }
            if (selected == "transit") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(leg.optString("transitPreference") != "subway", { model.preference(key, "") },
                        enabled = !model.busy, label = { Text("公交综合") })
                    FilterChip(leg.optString("transitPreference") == "subway", { model.preference(key, "subway") },
                        enabled = !model.busy, label = { Text("仅地铁") })
                }
            }
            if (result != null && result !is AmapResult.Ready) ProviderState(result, configure)
        }
    }
    if (legs.size > 2) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ model.moveLeg(-1) }, enabled = index > 0 && !model.busy) { Text("上一段") }
            PlanSecondary("${index + 1}/${legs.size}")
            TextButton({ model.moveLeg(1) }, enabled = index < legs.lastIndex && !model.busy) { Text("下一段") }
        }
    }
    WarmActionButton(if (expanded) "收起其他方式" else "更多交通方式", { expanded = !expanded },
        Modifier.fillMaxWidth(), enabled = !model.busy, style = WarmActionStyle.text)
    val pending = model.draft()?.roads?.values?.any { it == AmapResult.Pending } == true
    if (legs.any { !realRoad(it) } || pending) {
        WarmActionButton("查询待补道路（含首尾）", model::queryRoads, Modifier.fillMaxWidth(),
            enabled = !model.busy && !pending, style = WarmActionStyle.text)
    }
    if (pending) {
        WarmActionButton("取消道路查询", { model.stopQueries(); model.refresh() }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
    }
}

@Composable
private fun PlanOutlinedSlot(label: String, value: String, enabled: Boolean, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = "$label · $value"
        role = Role.Button
        if (enabled) onClick { click(); true } else disabled()
    }.clickable(enabled = enabled, onClick = click)) {
        OutlinedTextField(value, onValueChange = {}, modifier = Modifier.fillMaxWidth(),
            enabled = false, readOnly = true, label = {
                Text(label, Modifier.background(colors.background).padding(horizontal = 3.dp), style = MaterialTheme.typography.bodySmall)
            }, textStyle = MaterialTheme.typography.bodyLarge, shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(disabledContainerColor = colors.surface,
                disabledTextColor = colors.onSurface, disabledBorderColor = colors.outlineVariant,
                disabledLabelColor = colors.onSurfaceVariant))
    }
}

@Composable
private fun PlanValueRow(label: String, value: String, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val display = LocalDisplayPreferences.current
    val stacked = display.fontScale * LocalDensity.current.fontScale >= 1.6f
    val gap = display.horizontalGapDp.dp
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = if (icon == null) 12.dp else 0.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (icon == null) gap / 2 else gap)) {
        if (icon != null) PlanIconBadge(icon, size = 24)
        if (stacked) {
            Column(Modifier.weight(1f)) {
                PlanSecondary(label)
                Text(value, style = MaterialTheme.typography.labelLarge)
            }
            Icon(WarmIcons.chevron, null, Modifier.size(18.dp))
        } else {
            PlanSecondary(label, Modifier.weight(1f))
            if (icon == null) {
                Text(value, Modifier.weight(1.2f), style = MaterialTheme.typography.labelLarge)
                Icon(WarmIcons.chevron, null, Modifier.size(18.dp))
            } else {
                Row(Modifier.weight(2.7f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(value, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge)
                    Icon(WarmIcons.chevron, null, Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DraftEditorDialog(title: String, close: () -> Unit, fields: @Composable ColumnScope.(() -> Unit) -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields(close)
            }
        }, confirmButton = {}, dismissButton = { TextButton(close) { Text("取消") } })
}

@Composable
private fun DraftEditorPage(title: String, close: () -> Unit, fields: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            WarmFormPage(title, Modifier.windowInsetsPadding(WindowInsets.systemBars).imePadding(), onBack = close, content = fields)
        }
    }
}

@Composable
private fun DayToggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        PlanSecondary(label)
        Switch(checked, change)
    }
}

private fun formattedTime(text: String, nextDay: Boolean) = if (nextDay && text.isNotBlank()) "次日 $text" else text

@Composable
private fun ProviderState(result: AmapResult<*>, configure: () -> Unit) {
    when (result) {
        is AmapResult.Ready -> Unit
        AmapResult.Pending -> PlanSecondary("正在查询…")
        AmapResult.NotConfigured -> {
            PlanSecondary("高德服务尚未配置，仍可保存安排草稿")
            WarmActionButton("配置高德服务", configure, style = WarmActionStyle.tonal)
        }
        AmapResult.Cancelled -> PlanSecondary("查询已取消，请手动重查")
        is AmapResult.NeedsInput -> PlanSecondary("待补：${result.fields.joinToString("、")}")
        is AmapResult.Unsupported -> PlanSecondary(result.reason)
        is AmapResult.Failed -> PlanSecondary(result.reason + result.code?.let { "（$it）" }.orEmpty())
    }
}

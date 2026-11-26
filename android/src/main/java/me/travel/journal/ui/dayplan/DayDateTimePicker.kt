package me.travel.journal.ui.dayplan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import me.travel.journal.clockText
import me.travel.journal.ui.components.WarmIcons
import me.travel.journal.ui.components.WarmSheet
import me.travel.journal.ui.theme.LocalDisplayPreferences

internal val CalendarIvory = Color(0xFFFFF9ED)
private val PickerFieldShape = RoundedCornerShape(10.dp)

/** The sheet owns its selection until Confirm; closing it leaves the parent draft unchanged. */
@Composable
internal fun DayDateTimePicker(
    title: String,
    seed: LocalDate,
    clockMinute: Int,
    onDismiss: () -> Unit,
    warning: (LocalDate, String) -> String?,
    onConfirm: (LocalDate, String) -> Unit,
) {
    var isoDate by rememberSaveable { mutableStateOf(seed.toString()) }
    var selectedMinute by rememberSaveable { mutableIntStateOf(clockMinute) }
    val selected = LocalDate.parse(isoDate)
    val clock = clockText(selectedMinute)
    val years = remember(seed.year) { ((1900..2100).toList() + seed.year).distinct().sorted() }
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 24).dp
    fun chooseMonth(year: Int, month: Int) {
        val requested = YearMonth.of(year, month)
        isoDate = requested.atDay(minOf(selected.dayOfMonth, requested.lengthOfMonth())).toString()
    }

    WarmSheet(onDismissRequest = onDismiss, containerColor = CalendarIvory) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(horizontal = 11.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerNumber("年份", "${selected.year}年", years.map { "${it}年" }, years.indexOf(selected.year),
                        Modifier.weight(1f)) { chooseMonth(years[it], selected.monthValue) }
                    PickerNumber("月份", "${selected.monthValue}月", (1..12).map { "${it}月" }, selected.monthValue - 1,
                        Modifier.weight(1f)) { chooseMonth(selected.year, it + 1) }
                }
                CalendarDays(selected) { isoDate = it.toString() }
                DayClockFields(selectedMinute) { selectedMinute = it }
                warning(selected, clock)?.let { BoundaryError(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onDismiss, Modifier.weight(1f).heightIn(min = 48.dp), shape = PickerFieldShape) {
                    Text("取消", style = MaterialTheme.typography.labelLarge)
                }
                Button({ onConfirm(selected, clock) }, Modifier.weight(1f).heightIn(min = 48.dp), shape = PickerFieldShape) {
                    Text("确认", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun DayClockFields(clockMinute: Int, onChange: (Int) -> Unit) {
    val hour = clockMinute / 60 % 24
    val minute = clockMinute % 60
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PickerNumber("小时", twoDigits(hour), (0..23).map(::twoDigits), hour, Modifier.weight(1f)) { onChange(it * 60 + minute) }
        PickerNumber("分钟", twoDigits(minute), (0..59).map(::twoDigits), minute, Modifier.weight(1f)) { onChange(hour * 60 + it) }
    }
}

@Composable
private fun PickerNumber(label: String, value: String, options: List<String>, current: Int, modifier: Modifier,
    onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val rowHeight = 48.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PlanSecondary(label)
        Box {
            Row(Modifier.fillMaxWidth().heightIn(min = rowHeight).clip(PickerFieldShape)
                .background(colors.surface).border(1.dp, colors.outline, PickerFieldShape)
                .clickable(role = Role.Button) { expanded = true }
                .semantics { contentDescription = "$label $value" }.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Icon(WarmIcons.chevron, null, Modifier.size(14.dp).rotate(90f))
            }
            if (expanded) {
                val scroll = rememberScrollState(with(density) { (rowHeight * (current - 2).coerceAtLeast(0)).roundToPx() })
                DropdownMenu(true, { expanded = false }, Modifier.heightIn(max = 240.dp),
                    scrollState = scroll, containerColor = CalendarIvory) {
                    options.forEachIndexed { index, option ->
                        DropdownMenuItem(text = { Text(option, style = MaterialTheme.typography.bodyLarge) }, onClick = {
                            expanded = false
                            onSelect(index)
                        }, modifier = Modifier.heightIn(min = rowHeight))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDays(selected: LocalDate, choose: (LocalDate) -> Unit) {
    val month = YearMonth.from(selected)
    val largeText = LocalDensity.current.fontScale * LocalDisplayPreferences.current.fontScale >= 1.6f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 336.dp || largeText) {
            key(month) {
                val state = rememberLazyListState((selected.dayOfMonth - 3).coerceAtLeast(0))
                LazyColumn(Modifier.fillMaxWidth().height(192.dp).selectableGroup(), state = state) {
                    items((1..month.lengthOfMonth()).toList()) { day ->
                        CalendarDay(month.atDay(day), selected, Modifier.fillMaxWidth(), list = true, choose = choose)
                    }
                }
            }
        } else {
            val first = month.atDay(1).dayOfWeek.value - 1
            Column(Modifier.selectableGroup()) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { weekday ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { PlanSecondary(weekday) }
                    }
                }
                repeat((first + month.lengthOfMonth() + 6) / 7) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = week * 7 + column - first + 1
                            if (day in 1..month.lengthOfMonth()) {
                                CalendarDay(month.atDay(day), selected, Modifier.weight(1f), list = false, choose = choose)
                            } else Spacer(Modifier.weight(1f).height(48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDay(day: LocalDate, selected: LocalDate, modifier: Modifier, list: Boolean,
    choose: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val active = day == selected
    Box(modifier.heightIn(min = 48.dp).clip(PickerFieldShape)
        .background(if (active) colors.primary else Color.Transparent)
        .selectable(active, role = Role.RadioButton) { choose(day) }
        .semantics { contentDescription = "${day.year}年${day.monthValue}月${day.dayOfMonth}日" }
        .padding(horizontal = if (list) 8.dp else 0.dp, vertical = 4.dp),
        contentAlignment = if (list) Alignment.CenterStart else Alignment.Center) {
        Text(if (list) "${day.dayOfMonth}日" else day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge, color = if (active) colors.onPrimary else colors.onSurface)
    }
}

private fun twoDigits(value: Int) = String.format(Locale.ROOT, "%02d", value)

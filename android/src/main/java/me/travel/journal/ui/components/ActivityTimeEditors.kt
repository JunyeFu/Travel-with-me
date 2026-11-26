package me.travel.journal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import me.travel.journal.dayClock
import me.travel.journal.ui.dayplan.CalendarIvory
import me.travel.journal.ui.dayplan.DayClockFields
import me.travel.journal.ui.theme.LocalDisplayPreferences

@Composable
internal fun ActivityTimeEditor(start: Double?, end: Double?, onStart: (Double) -> Unit,
    onEnd: ((Double) -> Unit)?, onBack: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier,
    date: @Composable () -> Unit = {}, extra: @Composable () -> Unit = {}) {
    val interval = onEnd != null
    val invalidEnd = start != null && end != null && (end <= start || end >= 2880)
    ScheduleEditorPage("日期与时间", onBack, modifier, actions = {
        WarmActionButton("确认", onConfirm, Modifier.fillMaxWidth().semantics {
            contentDescription = if (interval) "确认固定开始与停留" else "确认到达时间"
        }, enabled = start != null && (!interval || (end != null && !invalidEnd)))
    }) {
        date()
        if (onEnd == null) TimeChoice("到达时间", "到达", start, onStart)
        else BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scale = LocalDisplayPreferences.current.fontScale * LocalDensity.current.fontScale
            if (maxWidth >= 300.dp && scale <= 1.3f) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { TimeChoice("开始时间", "开始", start, onStart) }
                    Box(Modifier.weight(1f)) { TimeChoice("结束时间", "结束", end, onEnd) }
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeChoice("开始时间", "开始", start, onStart)
                TimeChoice("结束时间", "结束", end, onEnd)
            }
        }
        if (invalidEnd) Text("结束须晚于开始，跨午夜请选择次日", color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall)
        extra()
    }
}

@Composable
internal fun ActivityAppointmentEditor(enabled: Boolean, minute: Double?, onToggle: (Boolean) -> Unit,
    onChoose: () -> Unit, onBack: () -> Unit, onSave: () -> Unit, modifier: Modifier = Modifier,
    feedback: @Composable () -> Unit = {}) {
    // Word joiners keep 固定时间 on one line when the title wraps at large font sizes.
    ScheduleEditorPage("预约与固定时间", onBack, modifier, visualTitle = "预约与固\u2060定\u2060时\u2060间", actions = {
        WarmActionButton("保存", onSave, Modifier.fillMaxWidth().semantics { contentDescription = "保存预约设置" },
            enabled = !enabled || minute != null)
    }) {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(enabled, role = Role.Switch, onValueChange = onToggle)
                .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("固定到达时间", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(enabled, null)
            }
        }
        TimeEditorValue("到达时间", minute?.let { dayClock(it * 60) } ?: "未选择", onClick = onChoose)
        feedback()
    }
}

@Composable
internal fun TimeEditorValue(label: String, value: String, showChevron: Boolean = true, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(14.dp)
    val colors = MaterialTheme.colorScheme
    var row = Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(colors.surface)
    if (onClick != null) row = row.clickable(role = Role.Button, onClick = onClick)
    Row(row.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (showChevron && onClick != null) Icon(WarmIcons.chevron, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun ScheduleEditorPage(title: String, onBack: () -> Unit, modifier: Modifier, visualTitle: String = title,
    actions: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val gap = LocalDisplayPreferences.current.verticalGapDp.dp
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        WarmCenteredTopBar(title, onBack, visualTitle = visualTitle)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(gap), content = content)
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) { actions() }
    }
}

@Composable
private fun ClockChoiceSheet(label: String, initial: Double?, onBack: () -> Unit, onConfirm: (Double) -> Unit) {
    val now = remember { LocalTime.now() }
    var minute by rememberSaveable { mutableIntStateOf(initial?.toInt()?.rem(1440) ?: (now.hour * 60 + now.minute)) }
    var nextDay by rememberSaveable { mutableStateOf(initial != null && initial >= 1440) }
    WarmSheet(onDismissRequest = onBack, containerColor = CalendarIvory) {
        Column(Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("选择$label", style = MaterialTheme.typography.titleLarge)
            DayClockFields(minute) { minute = it }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(nextDay, role = Role.Switch, onValueChange = { nextDay = it }),
                verticalAlignment = Alignment.CenterVertically) {
                Text("次日", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(nextDay, null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WarmActionButton("取消", onBack, Modifier.weight(1f), style = WarmActionStyle.tonal)
                WarmActionButton("确认", { onConfirm((minute + if (nextDay) 1440 else 0).toDouble()) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TimeChoice(label: String, heading: String, value: Double?, choose: (Double) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) ClockChoiceSheet(label, value, { editing = false }) { minute ->
        choose(minute)
        editing = false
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
                    .semantics { contentDescription = label }.clickable(role = Role.Button, onClick = { editing = true }).padding(8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(value?.let { dayClock(it * 60) } ?: "未选择", style = MaterialTheme.typography.headlineMedium)
                }
                nearby(15)
            }
        }
    }
}

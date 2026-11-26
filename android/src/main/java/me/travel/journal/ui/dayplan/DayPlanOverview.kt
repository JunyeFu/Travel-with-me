package me.travel.journal.ui.dayplan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import me.travel.journal.application.AssessmentRange
import me.travel.journal.application.DayAssessment
import me.travel.journal.application.DayPlanSnapshot
import me.travel.journal.dayClock
import me.travel.journal.objects
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

@Composable
internal fun PlanIconButton(icon: ImageVector, label: String, enabled: Boolean = true, click: () -> Unit) {
    IconButton(click, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), enabled = enabled) {
        Icon(icon, label, Modifier.size(24.dp))
    }
}

@Composable
internal fun PlanTopBar(title: String, centered: Boolean, enabled: Boolean, back: () -> Unit,
    actions: @Composable RowScope.() -> Unit) {
    if (centered) WarmCenteredTopBar(title, { if (enabled) back() }, actions = actions)
    else WarmTopBar(title, onBack = back.takeIf { enabled }, actions = actions)
}

@Composable
internal fun DayPlanDates(
    trip: JSONObject,
    selected: String?,
    modifier: Modifier = Modifier,
    select: (String?) -> Unit,
) {
    val dates = listOf(null to "全部") + objects(trip.getJSONArray("days")).mapIndexed { index, day ->
        day.getString("id") to "Day ${index + 1}"
    }
    WarmDateStrip(dates, selected, modifier, onSelect = select)
}

@Composable
internal fun DayPlanDayLabel(label: String?, height: Dp = 48.dp) {
    label?.let {
        Box(Modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.CenterStart) {
            PlanSecondary(it)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayPlanTabs(page: DayPlanPageKind, enabled: Boolean, select: (DayPlanPageKind) -> Unit) {
    val active = if (page == DayPlanPageKind.stay) 0 else 1
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth / 2
        SecondaryScrollableTabRow(active, Modifier.fillMaxWidth(), containerColor = colors.background, edgePadding = 0.dp,
            divider = {}, indicator = {
                Box(Modifier.tabIndicatorOffset(active, matchContentSize = false).height(3.dp), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.width(72.dp).height(3.dp).background(colors.primary, CircleShape))
                }
            }) {
            listOf(DayPlanPageKind.stay to "停留时长", DayPlanPageKind.transport to "路段交通").forEach { (destination, label) ->
                Tab(page == destination, { if (page != destination) select(destination) }, Modifier.width(width),
                    enabled = enabled, selectedContentColor = colors.primary, unselectedContentColor = colors.onSurfaceVariant,
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) })
            }
        }
    }
}

@Composable
internal fun PlanCard(modifier: Modifier = Modifier, shadow: Boolean = false, topPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit) {
    val display = LocalDisplayPreferences.current
    val padding = display.cardDensity.paddingDp.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Surface(modifier.width(maxWidth * display.cardWidthRatio).heightIn(min = display.cardDensity.minHeightDp.dp)
            .then(if (shadow) Modifier.warmPaperCardShadow(blurRadius = 3.2.dp) else Modifier),
            shape = RoundedCornerShape(if (shadow) WarmPaperCardRadius else 16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(start = 12.dp, top = topPadding ?: padding, end = 12.dp, bottom = padding), content = content)
        }
    }
}

@Composable
internal fun PlanSecondary(label: String, modifier: Modifier = Modifier, oneLine: Boolean = false) {
    Text(label, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall, maxLines = if (oneLine) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun PlanIconBadge(icon: ImageVector, size: Int = 28) {
    Box(Modifier.size(size.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size((size * .72f).dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun DayOverview(tripId: String, aggregate: Boolean, snapshot: DayPlanSnapshot?, assessment: DayAssessment?,
    dirty: Boolean, boundaries: () -> Unit, schedule: () -> Unit, assess: () -> Unit,
    assessmentContent: @Composable (String, String?) -> Unit) {
    val filled = listOf(assessment?.startPlace?.takeIf(String::isNotBlank),
        assessment?.endPlace?.takeIf(String::isNotBlank), assessment?.departureSeconds, assessment?.deadlineSeconds)
        .count { it != null }
    val startTime = assessment?.departureSeconds
    val endTime = assessment?.deadlineSeconds
    val boundariesComplete = filled == 4 && startTime != null && endTime != null && endTime > startTime
    val boundaryIcon = when {
        boundariesComplete -> WarmIcons.check
        filled == 0 -> WarmIcons.trip
        else -> WarmIcons.edit
    }
    OverviewCard("当天设置", boundaryIcon, snapshot != null, boundaries) {
        if (assessment != null) {
            PlanSecondary(when {
                boundariesComplete -> "已完成"
                filled == 0 -> "待填写"
                else -> "部分完成"
            })
            Row(Modifier.widthIn(max = 230.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlanSecondary(assessment.startPlace.ifBlank { "待选择" }, Modifier.weight(1f), oneLine = true)
                PlanSecondary("→", Modifier.widthIn(min = 14.dp))
                PlanSecondary(assessment.endPlace.ifBlank { "待选择" }, Modifier.weight(1f), oneLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlanSecondary(assessment.departureSeconds?.let(::dayClock) ?: "待填写", Modifier.widthIn(min = 62.dp))
                PlanSecondary("—")
                PlanSecondary(assessment.deadlineSeconds?.let(::dayClock) ?: "待填写")
            }
        } else PlanSecondary("请选择具体日期")
    }
    OverviewCard("停留与交通", WarmIcons.transport, snapshot != null, schedule) {
        PlanSecondary(if (dirty) "有未保存的安排" else "地点停留 · 路段方式")
    }
    OverviewCard("查看评估", WarmIcons.clock, snapshot != null && !dirty, assess) {
        when {
            aggregate -> assessmentContent(tripId, null)
            dirty -> PlanSecondary("请先确认停留与交通草稿")
            assessment == null || snapshot == null -> PlanSecondary("请选择仍在行程中的日期")
            assessment.complete -> {
                assessment.completionSeconds?.let { ResultLine("预计结束", rangeText(it, ::dayClock)) }
                assessment.marginSeconds?.let { margin ->
                    val label = when {
                        margin.min >= 0 -> "剩余时间"
                        margin.max <= 0 -> "超时时间"
                        else -> "余量／超时"
                    }
                    ResultLine(label, rangeText(margin) {
                        val sign = if (it < 0 && margin.max > 0) "−" else ""
                        "$sign${ceil(abs(it) / 60).toInt()}分钟"
                    })
                }
            }
            !assessment.latest -> Text(if (endpointsChanged(snapshot)) "起终点已更改，请更新路线后评估"
                else "请更新路线后评估", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            else -> PlanSecondary(assessment.missing.firstOrNull() ?: "资料待补")
        }
    }
}

@Composable
private fun OverviewCard(title: String, icon: ImageVector, enabled: Boolean, click: () -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    PlanCard(Modifier.clickable(enabled = enabled, role = Role.Button, onClick = click), shadow = true) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PlanIconBadge(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                content()
            }
        }
    }
}

@Composable
private fun ResultLine(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlanSecondary(label, Modifier.widthIn(min = 70.dp))
        PlanSecondary(value)
    }
}

private fun rangeText(range: AssessmentRange, label: (Double) -> String) =
    if (range.min == range.max) label(range.min) else "${label(range.min)}–${label(range.max)}"

private fun endpointsChanged(snapshot: DayPlanSnapshot): Boolean {
    val locations = snapshot.trip.getJSONObject("locations")
    val legs = snapshot.day.optJSONObject("plan")?.optJSONArray("legs")?.let(::objects).orEmpty()
    return legs.any { leg ->
        val query = leg.optJSONObject("estimate")?.optJSONObject("query")
        leg.optString("queryState") == "changed" && query != null &&
            ((leg.optString("from") == "start" && query.optJSONArray("from")?.toString() !=
                locations.optJSONObject(leg.optString("fromLocationId"))?.optJSONArray("lnglat")?.toString()) ||
            (leg.optString("to") == "end" && query.optJSONArray("to")?.toString() !=
                locations.optJSONObject(leg.optString("toLocationId"))?.optJSONArray("lnglat")?.toString()))
    }
}

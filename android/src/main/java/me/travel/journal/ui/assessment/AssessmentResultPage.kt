package me.travel.journal.ui.assessment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import me.travel.journal.application.*
import me.travel.journal.dayClock
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences

@Composable
fun AssessmentResultPage(
    service: DayPlanService, tripId: String, dayId: String?, onBack: () -> Unit,
    onViewSchedule: (String, String) -> Unit, onOverview: (String, String?) -> Unit,
    onEditDay: (String, String) -> Unit, onArrange: (String, String) -> Unit,
    onUpdateTransport: (String, String, DayLegKey) -> Unit,
    onOptimize: ((String, String) -> Unit)? = null, modifier: Modifier = Modifier,
) {
    val current by service.changes.collectAsState()
    val assessment = remember(current, tripId, dayId) { service.evaluateDay(tripId, dayId) }
    val preferences = LocalDisplayPreferences.current
    val id = assessment.dayId
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("assessment-result")) {
        WarmCenteredTopBar("时间评估", onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
            val action = Modifier.fillMaxWidth().minimumInteractiveComponentSize().heightIn(min = 44.dp)
            assessment.dayNumber?.let { number -> AssessmentContext(assessment.tripTitle,
                listOfNotNull("Day $number", assessment.calendarDate?.toString()).joinToString(" · ")) }
            when {
                assessment.complete && id != null -> {
                    CurrentAssessment(assessment)
                    WarmActionButton("查看日程", { onViewSchedule(tripId, id) }, action)
                    WarmActionButton("优化安排", { onOptimize?.invoke(tripId, id) }, action,
                        enabled = onOptimize != null, style = WarmActionStyle.tonal)
                    WarmActionButton("返回评估总览", { onOverview(tripId, dayId) }, action, style = WarmActionStyle.text)
                }
                assessment.affectedLegs.isNotEmpty() && id != null -> {
                    WarmCard {
                        Text("路线需要更新", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("受影响路段", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        assessment.affectedLegs.forEach { leg ->
                            Text("${leg.fromName} → ${leg.toName}", style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
                        }
                    }
                    WarmActionButton("更新受影响路段", { onUpdateTransport(tripId, id, assessment.affectedLegs.first().key) }, action)
                    if (assessment.needsDaySettings) {
                        WarmActionButton("补齐当天设置", { onEditDay(tripId, id) }, action, style = WarmActionStyle.tonal)
                    }
                    WarmActionButton("返回评估总览", { onOverview(tripId, dayId) }, action, style = WarmActionStyle.text)
                }
                else -> {
                    val available = assessment.availability == AssessmentAvailability.available
                    WarmCard {
                        Text(if (available) "资料待补" else "请选择有效目标", style = MaterialTheme.typography.titleSmall)
                        assessment.missing.forEach {
                            Text(it, style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
                        }
                    }
                    if (available && id != null) {
                        if (assessment.needsDaySettings) WarmActionButton("补齐当天设置", { onEditDay(tripId, id) }, action)
                        WarmActionButton("返回停留与交通", { onArrange(tripId, id) }, action,
                            style = if (assessment.needsDaySettings) WarmActionStyle.tonal else WarmActionStyle.primary)
                    }
                    WarmActionButton("返回评估总览", { onOverview(tripId, dayId) }, action, style = WarmActionStyle.text)
                }
            }
        }
    }
}

@Composable
private fun CurrentAssessment(assessment: DayAssessment) {
    val preferences = LocalDisplayPreferences.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val success = assessment.status == "within-window" && assessment.conflicts.isEmpty()
    val statusColor = if (success) colors.tertiary else colors.error
    val margin = assessment.marginSeconds!!
    val mixedMargin = margin.min < 0 && margin.max >= 0
    val marginText = marginValue(margin, separator = "\n", compact = true)
    val marginStyle = if (mixedMargin) typography.titleSmall.copy(fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading)
        else resultValueStyle()
    val label = when {
        !success -> assessmentLabel(assessment)
        margin.min > 0 -> "时间充裕"
        else -> "预计按时"
    }
    val completion = clockRange(assessment.completionSeconds!!, compact = true)
    val gap = preferences.verticalGapDp.dp
    val padding = preferences.cardDensity.paddingDp.dp
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth * preferences.cardWidthRatio
        val stack = width < 280.dp || LocalDensity.current.fontScale * preferences.fontScale > 1.3f
        Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(gap)) {
            Surface(Modifier.fillMaxWidth().heightIn(min = maxOf(96.dp, preferences.cardDensity.minHeightDp.dp)),
                shape = RoundedCornerShape(16.dp), color = colors.primaryContainer, contentColor = colors.onSurface) {
                Column(Modifier.padding(start = 16.dp, end = 12.dp, top = padding + 4.dp, bottom = padding + 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (success) WarmIcons.check else WarmIcons.clock, null, Modifier.size(32.dp), tint = statusColor)
                        Text(label, style = typography.titleSmall.copy(fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading),
                            color = statusColor)
                    }
                    if (stack) Column {
                        Text("预计结束", style = typography.bodySmall, color = colors.onSurfaceVariant)
                        Text(completion, style = resultValueStyle())
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("预计结束", Modifier.weight(.42f), style = typography.bodySmall, color = colors.onSurfaceVariant)
                        Text(completion, Modifier.weight(.58f), style = resultValueStyle())
                    }
                }
            }
            if (stack) Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                AssessmentMetric("目标结束", dayClock(assessment.deadlineSeconds!!), Modifier.fillMaxWidth())
                AssessmentMetric(marginLabel(margin), marginText, Modifier.fillMaxWidth(), marginStyle)
            } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
                AssessmentMetric("目标结束", dayClock(assessment.deadlineSeconds!!), Modifier.weight(1f).fillMaxHeight())
                AssessmentMetric(marginLabel(margin), marginText, Modifier.weight(1f).fillMaxHeight(), marginStyle)
            }
        }
    }
    AssessmentFact(WarmIcons.place, "地点停留", "已安排")
    AssessmentFact(WarmIcons.transport, "交通", "已确认")
    AssessmentFact(WarmIcons.clock, "机动时间", when {
        margin.min > 0 -> "有余量"
        margin.max <= 0 -> "无余量"
        else -> "不确定"
    })
    if (assessment.conflicts.isNotEmpty()) WarmCard {
        assessment.conflicts.forEach { conflict ->
            val lateness = if (conflict.lateSeconds.min > 0) "预约迟到" else "预约可能迟到"
            Text("${conflict.title}：$lateness ${durationRange(conflict.lateSeconds)}",
                style = typography.bodyLarge.copy(lineBreak = LineBreak.Heading), color = colors.error)
        }
    }
}

@Composable
private fun resultValueStyle() = MaterialTheme.typography.headlineSmall.copy(
    fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading)

@Composable
private fun AssessmentMetric(label: String, value: String, modifier: Modifier, style: TextStyle = resultValueStyle()) {
    val preferences = LocalDisplayPreferences.current
    val colors = MaterialTheme.colorScheme
    Surface(modifier.heightIn(min = maxOf(88.dp, preferences.cardDensity.minHeightDp.dp)),
        shape = RoundedCornerShape(14.dp), color = colors.primaryContainer, contentColor = colors.onSurface) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = preferences.cardDensity.paddingDp.dp + 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(value, style = style)
        }
    }
}

@Composable
private fun AssessmentFact(icon: ImageVector, label: String, value: String) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LocalDisplayPreferences.current.horizontalGapDp.dp)) {
        Icon(icon, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
        Text(label, Modifier.weight(.61f), style = typography.titleSmall)
        Text(value, Modifier.weight(.39f), style = typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun AssessmentContext(tripTitle: String, dateLabel: String) {
    val preferences = LocalDisplayPreferences.current
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, lineBreak = LineBreak.Heading)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth * preferences.cardWidthRatio
        val stack = width < 280.dp || LocalDensity.current.fontScale * preferences.fontScale > 1.3f
        Surface(Modifier.width(width), shape = RoundedCornerShape(12.dp), color = colors.primaryContainer,
            contentColor = colors.onSurface) {
            val inset = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            if (stack) Column(inset, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tripTitle, style = style)
                Text(dateLabel, style = style)
            } else Row(inset, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tripTitle, Modifier.weight(1f), style = style)
                Text(dateLabel, style = style)
            }
        }
    }
}

/** T05 may use exactly the same service projection in its “查看评估” card. */
@Composable
fun AssessmentSummary(assessment: DayAssessment, modifier: Modifier = Modifier) {
    WarmCard(modifier.testTag("assessment-summary")) {
        if (!assessment.complete) {
            Text(if (!assessment.latest) "评估待更新" else "资料待补", style = MaterialTheme.typography.titleSmall)
            Text(assessment.missing.joinToString("；"), style = MaterialTheme.typography.bodyLarge)
        } else {
            Text(assessmentLabel(assessment), style = MaterialTheme.typography.titleSmall,
                color = if (assessment.status != "within-window" || assessment.conflicts.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Text("预计结束", style = MaterialTheme.typography.bodySmall)
            Text(clockRange(assessment.completionSeconds!!), style = MaterialTheme.typography.headlineSmall)
            WarmInfoRow("目标结束", dayClock(assessment.deadlineSeconds!!))
            val margin = assessment.marginSeconds!!
            WarmInfoRow(marginLabel(margin), marginValue(margin))
        }
    }
}

private fun assessmentLabel(assessment: DayAssessment) = when (assessment.status) {
    "overrun" -> "超时"
    "possible-overrun" -> "可能超时"
    else -> if (assessment.conflicts.isEmpty()) "时间充足" else "终点可按时抵达"
}

private fun clockRange(range: AssessmentRange, compact: Boolean = false): String {
    val start = dayClock(range.min)
    if (range.min == range.max) return start
    val end = dayClock(range.max)
    return "$start–${if (compact && start.startsWith("次日 ")) end.removePrefix("次日 ") else end}"
}

private fun marginLabel(margin: AssessmentRange) = when {
    margin.min >= 0 -> "可用余量"
    margin.max < 0 -> "超时区间"
    else -> "余量／超时"
}

private fun marginValue(margin: AssessmentRange, separator: String = "，", compact: Boolean = false) = when {
    margin.min >= 0 -> durationRange(margin, compact)
    margin.max < 0 -> durationRange(AssessmentRange(abs(margin.max), abs(margin.min)), compact)
    else -> "最多超时${duration(abs(margin.min))}${separator}最多余量${duration(margin.max)}"
}

private fun durationRange(range: AssessmentRange, compact: Boolean = false): String = when {
    range.min == range.max -> duration(range.min)
    compact && range.min % 60 == 0.0 && range.max % 60 == 0.0 -> "${(range.min / 60).toLong()}–${(range.max / 60).toLong()}分钟"
    else -> "${duration(range.min)}–${duration(range.max)}"
}
private fun duration(seconds: Double): String {
    val value = ceil(abs(seconds)).toLong()
    return if (value % 60 == 0L) "${value / 60}分钟" else "${value / 60}分${value % 60}秒"
}

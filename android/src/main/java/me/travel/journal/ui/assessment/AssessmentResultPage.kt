package me.travel.journal.ui.assessment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
    onOptimize: ((String, String) -> Unit)? = null, modifier: Modifier = Modifier,
) {
    val current by service.changes.collectAsState()
    val assessment = remember(current, tripId, dayId) { service.evaluateDay(tripId, dayId) }
    val preferences = LocalDisplayPreferences.current
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("assessment-result")) {
        WarmTopBar("时间评估", onBack = onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
            if (assessment.availability == AssessmentAvailability.available) {
                Text("${assessment.tripTitle} · ${assessment.dayTitle}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (assessment.complete) {
                AssessmentSummary(assessment)
                WarmCard {
                    WarmInfoRow("地点停留", "已设置有效区间")
                    WarmInfoRow("交通", "首尾和站间耗时齐全")
                    WarmInfoRow("预约", if (assessment.conflicts.isEmpty()) "无迟到冲突" else "存在迟到风险")
                }
                if (assessment.conflicts.isNotEmpty()) WarmCard {
                    assessment.conflicts.forEach { conflict ->
                        Text("${conflict.title}：${if (conflict.lateSeconds.min > 0) "预约迟到" else "预约可能迟到"} ${durationRange(conflict.lateSeconds)}",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                WarmCard {
                    Text(if (assessment.availability != AssessmentAvailability.available) "请选择有效目标"
                        else if (!assessment.latest) "评估待更新" else "资料待补", style = MaterialTheme.typography.titleSmall)
                    assessment.missing.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    if (assessment.availability == AssessmentAvailability.available) {
                        if (assessment.startPlace.isNotBlank()) WarmInfoRow("起点", assessment.startPlace)
                        if (assessment.endPlace.isNotBlank()) WarmInfoRow("终点", assessment.endPlace)
                    }
                }
                val id = assessment.dayId
                if (assessment.availability == AssessmentAvailability.available && id != null) {
                    if (assessment.needsDaySettings) WarmActionButton("补齐当天设置", { onEditDay(tripId, id) }, Modifier.fillMaxWidth())
                    WarmActionButton("返回停留与交通", { onArrange(tripId, id) }, Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
                }
            }
            val id = assessment.dayId
            if (assessment.complete && id != null) {
                WarmActionButton("查看日程", { onViewSchedule(tripId, id) }, Modifier.fillMaxWidth())
                WarmActionButton("优化安排", { onOptimize?.invoke(tripId, id) }, Modifier.fillMaxWidth(),
                    enabled = onOptimize != null, style = WarmActionStyle.tonal)
            }
            WarmActionButton("返回评估总览", { onOverview(tripId, dayId) }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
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
            val label = when (assessment.status) {
                "overrun" -> "超时"
                "possible-overrun" -> "可能超时"
                else -> if (assessment.conflicts.isEmpty()) "时间充足" else "终点可按时抵达"
            }
            Text(label, style = MaterialTheme.typography.titleSmall,
                color = if (assessment.status != "within-window" || assessment.conflicts.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Text("预计结束", style = MaterialTheme.typography.bodySmall)
            val completion = assessment.completionSeconds!!
            Text(if (completion.min == completion.max) dayClock(completion.min) else "${dayClock(completion.min)}–${dayClock(completion.max)}",
                style = MaterialTheme.typography.headlineSmall)
            WarmInfoRow("目标结束", dayClock(assessment.deadlineSeconds!!))
            val margin = assessment.marginSeconds!!
            WarmInfoRow(if (margin.min >= 0) "可用余量" else if (margin.max < 0) "超时区间" else "余量／超时", when {
                margin.min >= 0 -> durationRange(margin)
                margin.max < 0 -> durationRange(AssessmentRange(abs(margin.max), abs(margin.min)))
                else -> "最多超时${duration(abs(margin.min))}，最多余量${duration(margin.max)}"
            })
        }
    }
}

private fun durationRange(range: AssessmentRange): String = if (range.min == range.max) duration(range.min)
    else "${duration(range.min)}–${duration(range.max)}"
private fun duration(seconds: Double): String {
    val value = ceil(abs(seconds)).toLong()
    return if (value % 60 == 0L) "${value / 60}分钟" else "${value / 60}分${value % 60}秒"
}

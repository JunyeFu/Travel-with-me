package me.travel.journal

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.max

fun jsonNumber(value: Any?): Double? = (value as? Number)?.toDouble()?.takeIf { it.isFinite() }

fun numberText(value: Any?): String = jsonNumber(value)?.let {
    if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
}.orEmpty()

fun validateEventTime(event: JSONObject) {
    if (!event.isNull("visit")) {
        val visit = event.optJSONObject("visit")
        require(visit != null) { "${event.title()}：停留区间无效" }
        for (bound in listOf("min", "max")) {
            if (!visit.isNull(bound)) {
                val value = jsonNumber(visit.opt(bound))
                require(value != null && value >= 0) { "${event.title()}：停留区间无效" }
            }
        }
        val lo = jsonNumber(visit.opt("min"))
        val hi = jsonNumber(visit.opt("max"))
        require(lo == null || hi == null || hi >= lo) { "${event.title()}：停留上限小于下限" }
    }
    if (!event.isNull("fixedStart")) {
        val fixed = jsonNumber(event.opt("fixedStart"))
        require(fixed != null && fixed >= 0 && fixed < 2880) { "${event.title()}：固定时间无效" }
    }
}

private fun visitComplete(event: JSONObject): Boolean {
    val visit = event.optJSONObject("visit") ?: return false
    val lo = jsonNumber(visit.opt("min")) ?: return false
    val hi = jsonNumber(visit.opt("max")) ?: return false
    return lo >= 0 && hi >= lo
}

private fun currentSeconds(leg: JSONObject?): Double? {
    if (leg == null || leg.optString("mode") !in modes ||
        leg.optString("transitPreference") == "subway" ||
        leg.optString("queryState") in listOf("pending", "failed", "cancelled", "changed")) return null
    val estimate = leg.optJSONObject("estimate") ?: return null
    if (estimate.optString("status") != "real") return null
    return jsonNumber(estimate.opt("seconds"))?.takeIf { it >= 0 }
}

fun evaluateDayPlan(day: JSONObject): JSONObject {
    val plan = day.optJSONObject("plan") ?: return obj("status" to "incomplete", "missing" to JSONArray(listOf("填写评估设置")))
    val events = objects(day.getJSONArray("events"))
    val legs = plan.optJSONArray("legs")?.let(::objects).orEmpty()
    val start = plan.optJSONObject("start")
    val end = plan.optJSONObject("end")
    val departure = jsonNumber(start?.opt("minute"))
    val deadline = jsonNumber(end?.opt("minute"))?.times(60)
    val missing = linkedSetOf<String>()
    if (start?.optString("locationId").isNullOrEmpty() || departure == null) missing.add("填写出发地点和时间")
    if (end?.optString("locationId").isNullOrEmpty() || deadline == null) missing.add("填写结束地点和时间")
    if (departure != null && deadline != null && deadline <= departure * 60) missing.add("结束时间须晚于出发时间")
    if (legs.size != events.size + 1) missing.add("补齐首尾及站间交通")
    if (legs.any { currentSeconds(it) == null }) missing.add("取得真实路段耗时并确认交通方式")
    events.filterNot(::visitComplete).forEach { missing.add("${it.title()}：补充有效停留区间") }
    val scenarios = listOf("min", "max").map { bound ->
        var time = departure?.times(60)?.takeIf { !start?.optString("locationId").isNullOrEmpty() }
        val stops = events.mapIndexed { index, event ->
            val travel = currentSeconds(legs.getOrNull(index))
            time = time?.let { previous -> travel?.let { previous + it } }
            val arrival = time
            val fixed = jsonNumber(event.opt("fixedStart"))?.times(60)
            val wait = arrival?.let { if (fixed == null) 0.0 else max(0.0, fixed - it) }
            val late = arrival?.let { if (fixed == null) 0.0 else max(0.0, it - fixed) }
            val began = arrival?.let { it + (wait ?: 0.0) }
            time = if (visitComplete(event)) began?.plus(event.getJSONObject("visit").getDouble(bound) * 60) else null
            obj("eventId" to event.getString("id"), "arrival" to (arrival ?: JSONObject.NULL),
                "start" to (began ?: JSONObject.NULL), "departure" to (time ?: JSONObject.NULL),
                "wait" to (wait ?: JSONObject.NULL), "late" to (late ?: JSONObject.NULL))
        }
        val last = currentSeconds(legs.getOrNull(events.size))
        val completion = time?.let { previous -> last?.let { previous + it } }
        obj("stops" to JSONArray(stops), "completion" to (completion ?: JSONObject.NULL))
    }
    val completions = scenarios.map { jsonNumber(it.opt("completion")) }
    val conflicts = events.mapIndexedNotNull { index, event ->
        val late = scenarios.map { it.getJSONArray("stops").getJSONObject(index).opt("late") }
        if (late.any { (jsonNumber(it) ?: 0.0) > 0 }) obj("eventId" to event.getString("id"), "late" to JSONArray(late)) else null
    }
    val status = when {
        missing.isNotEmpty() -> "incomplete"
        completions[0]!! > deadline!! -> "overrun"
        completions[1]!! > deadline -> "possible-overrun"
        else -> "within-window"
    }
    return obj("status" to status, "missing" to JSONArray(missing.toList()),
        "completion" to if (missing.isEmpty()) JSONArray(completions) else JSONObject.NULL,
        "conflicts" to JSONArray(conflicts), "scenarios" to JSONArray(scenarios))
}

fun dayClock(seconds: Double): String {
    val minute = ceil(seconds / 60).toInt()
    return (if (minute >= 1440) "次日 " else "") + clockText(minute)
}

fun describeDayPlan(day: JSONObject, assessment: JSONObject = evaluateDayPlan(day)): String {
    if (assessment.getString("status") == "incomplete") return "资料待补：" +
        (0 until assessment.getJSONArray("missing").length()).joinToString("；") { assessment.getJSONArray("missing").getString(it) }
    val completion = assessment.getJSONArray("completion")
    val conflicts = objects(assessment.getJSONArray("conflicts"))
    val status = when (assessment.getString("status")) {
        "overrun" -> "超时"
        "possible-overrun" -> "可能超时"
        else -> if (conflicts.isEmpty()) "时间充足" else "终点可按时抵达"
    }
    val details = conflicts.joinToString("；") { conflict ->
        val event = objects(day.getJSONArray("events")).first { it.getString("id") == conflict.getString("eventId") }
        val late = conflict.getJSONArray("late")
        "${event.title()}：预约${if (late.optDouble(0, 0.0) > 0) "迟到" else "可能迟到"}${ceil(late.getDouble(1) / 60).toInt()}分钟"
    }
    return "预计完成 ${dayClock(completion.getDouble(0))}–${dayClock(completion.getDouble(1))} · $status" +
        if (details.isEmpty()) "" else " · $details"
}

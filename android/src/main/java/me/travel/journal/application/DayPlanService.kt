package me.travel.journal.application

import me.travel.journal.data.WorkspaceStore
import me.travel.journal.describeDayPlan
import me.travel.journal.evaluateDayPlan
import me.travel.journal.jsonNumber
import me.travel.journal.objects
import me.travel.journal.obj
import org.json.JSONArray
import org.json.JSONObject

data class AssessmentRange(val min: Double, val max: Double)
data class AssessmentConflict(val eventId: String, val title: String, val lateSeconds: AssessmentRange)
enum class AssessmentAvailability { available, workspace_unavailable, missing_trip, day_required, missing_day }

/** A projection, not a second Day model. All times here are seconds from the day origin. */
data class DayAssessment(
    val tripId: String, val dayId: String?, val availability: AssessmentAvailability,
    val tripTitle: String = "", val dayTitle: String = "", val status: String = "incomplete",
    val latest: Boolean = true, val missing: List<String> = emptyList(), val summary: String = "",
    val departureSeconds: Double? = null, val deadlineSeconds: Double? = null,
    val startPlace: String = "", val endPlace: String = "",
    val completionSeconds: AssessmentRange? = null, val marginSeconds: AssessmentRange? = null,
    val conflicts: List<AssessmentConflict> = emptyList(),
    val needsDaySettings: Boolean = false,
    private val calculationJson: String? = null,
) {
    val complete get() = availability == AssessmentAvailability.available && status != "incomplete" && latest
    fun toJson(): JSONObject = obj(
        "tripId" to tripId, "dayId" to (dayId ?: JSONObject.NULL), "availability" to availability.name,
        "tripTitle" to tripTitle, "dayTitle" to dayTitle, "status" to status, "latest" to latest,
        "missing" to JSONArray(missing), "summary" to summary,
        "departureSeconds" to (departureSeconds ?: JSONObject.NULL), "deadlineSeconds" to (deadlineSeconds ?: JSONObject.NULL),
        "startPlace" to startPlace, "endPlace" to endPlace,
        "completionSeconds" to rangeJson(completionSeconds), "marginSeconds" to rangeJson(marginSeconds),
        "conflicts" to JSONArray(conflicts.map { obj("eventId" to it.eventId, "title" to it.title, "lateSeconds" to rangeJson(it.lateSeconds)) }),
        "calculation" to (calculationJson?.let(::JSONObject) ?: JSONObject.NULL),
    )
    private fun rangeJson(range: AssessmentRange?): Any = range?.let { JSONArray(listOf(it.min, it.max)) } ?: JSONObject.NULL
}

class DayPlanService(private val workspace: WorkspaceStore) {
    /** UI observes the existing fact source; there is no stored assessment cache. */
    val changes get() = workspace.raw

    fun evaluateDay(tripId: String, dayId: String?): DayAssessment = workspace.withSnapshot { current ->
        if (current == null) return@withSnapshot unavailable(tripId, dayId, AssessmentAvailability.workspace_unavailable, "请先恢复工作区")
        val trip = objects(current.getJSONArray("trips")).firstOrNull { it.getString("id") == tripId }
            ?: return@withSnapshot unavailable(tripId, dayId, AssessmentAvailability.missing_trip, "行程已不存在，请重新选择")
        if (dayId.isNullOrBlank()) return@withSnapshot unavailable(tripId, dayId, AssessmentAvailability.day_required, "请选择具体日期，或返回全部日期总览")
        val day = objects(trip.getJSONArray("days")).firstOrNull { it.getString("id") == dayId }
            ?: return@withSnapshot unavailable(tripId, dayId, AssessmentAvailability.missing_day, "日期已不存在，请重新选择")
        project(trip, day)
    }

    /** “全部” is a list of actual days, never an implicit evaluation of day zero. */
    fun evaluateTrip(tripId: String): JSONObject = workspace.withSnapshot { current ->
        val trip = current?.getJSONArray("trips")?.let(::objects)?.firstOrNull { it.getString("id") == tripId }
        if (trip == null) return@withSnapshot obj("tripId" to tripId,
            "availability" to if (current == null) "workspace_unavailable" else "missing_trip", "days" to JSONArray())
        obj("tripId" to tripId, "availability" to "available", "days" to JSONArray(objects(trip.getJSONArray("days")).map { project(trip, it).toJson() }))
    }

    private fun project(trip: JSONObject, day: JSONObject): DayAssessment {
        // WorkspaceStore supplies a detached snapshot. Match actual request inputs without saving or querying roads.
        syncDayPlan(trip, day)
        val result = evaluateDayPlan(day)
        val plan = day.optJSONObject("plan")
        val start = plan?.optJSONObject("start")
        val end = plan?.optJSONObject("end")
        val legs = plan?.optJSONArray("legs")?.let(::objects).orEmpty()
        val latest = legs.none { it.optString("queryState") in setOf("pending", "failed", "cancelled", "changed") }
        val status = result.getString("status")
        val completion = result.optJSONArray("completion")?.let { AssessmentRange(it.getDouble(0), it.getDouble(1)) }
        val deadline = jsonNumber(end?.opt("minute"))?.times(60)
        val locations = trip.getJSONObject("locations")
        val events = objects(day.getJSONArray("events"))
        val missing = (0 until result.getJSONArray("missing").length()).map { result.getJSONArray("missing").getString(it) }
        val conflicts = result.optJSONArray("conflicts")?.let(::objects).orEmpty().map { conflict ->
            val id = conflict.getString("eventId")
            val late = conflict.getJSONArray("late")
            AssessmentConflict(id, events.first { it.getString("id") == id }.getString("title"), AssessmentRange(late.getDouble(0), late.getDouble(1)))
        }
        return DayAssessment(trip.getString("id"), day.getString("id"), AssessmentAvailability.available,
            trip.getString("title"), day.getString("title"), status, latest, missing, describeDayPlan(day, result),
            jsonNumber(start?.opt("minute"))?.times(60), deadline,
            locations.optJSONObject(start?.optString("locationId").orEmpty())?.optString("name").orEmpty(),
            locations.optJSONObject(end?.optString("locationId").orEmpty())?.optString("name").orEmpty(),
            completion, if (completion != null && deadline != null) AssessmentRange(deadline - completion.max, deadline - completion.min) else null,
            conflicts, plan == null || missing.any { it == "填写出发地点和时间" || it == "填写结束地点和时间" || it == "结束时间须晚于出发时间" },
            result.toString())
    }

    private fun unavailable(tripId: String, dayId: String?, availability: AssessmentAvailability, reason: String) =
        DayAssessment(tripId, dayId, availability, latest = false, missing = listOf(reason), summary = reason)
}

package me.travel.journal.application

import me.travel.journal.*
import me.travel.journal.data.*
import me.travel.journal.services.*
import org.json.JSONArray
import org.json.JSONObject

data class DayPlanKey(val tripId: String, val dayId: String)
enum class DayPointTarget { start, end }
data class DayPlace(val id: String, val data: String, val isNew: Boolean = false) {
    val name: String get() = JSONObject(data).optString("name")
    fun json() = JSONObject(data)
}
data class DayBoundaryInput(
    val start: DayPlace?, val departure: String, val departureNextDay: Boolean,
    val end: DayPlace?, val deadline: String, val deadlineNextDay: Boolean,
)
data class DayBoundaryDraft(val original: DayBoundaryInput, val value: DayBoundaryInput)
data class DayPlanSnapshot(val key: DayPlanKey, val trip: JSONObject, val day: JSONObject)
data class DayLegKey(val from: String, val to: String)
data class DayRoadTicket(val key: DayPlanKey, val leg: DayLegKey, val fromLocationId: String,
    val toLocationId: String, val input: AmapRoadInput)
data class DayEventTimeEdit(val values: JSONObject = JSONObject(), val visit: JSONObject = JSONObject())

/** Only edited fields and queried facts live in the draft; latest core entities remain the source. */
class DayScheduleDraft(val key: DayPlanKey) {
    val eventEdits = linkedMapOf<String, DayEventTimeEdit>()
    val legEdits = linkedMapOf<DayLegKey, JSONObject>()
    val roads = linkedMapOf<DayRoadTicket, AmapResult<AmapRoadFacts>>()
    fun visit(eventId: String, bound: String, text: String) {
        require(bound == "min" || bound == "max")
        eventEdits.getOrPut(eventId) { DayEventTimeEdit() }.visit.put(bound, text)
    }
    fun appointment(eventId: String, text: String, nextDay: Boolean) {
        eventEdits.getOrPut(eventId) { DayEventTimeEdit() }.values
            .put("fixedText", text).put("fixedNextDay", nextDay)
    }
    fun mode(leg: DayLegKey, mode: String) {
        require(mode in modes)
        legEdits.getOrPut(leg) { JSONObject() }.apply {
            put("mode", mode).put("modeSource", "user")
            if (mode != "transit") put("transitPreference", "")
        }
    }
    fun preference(leg: DayLegKey, value: String) { legEdits.getOrPut(leg) { JSONObject() }.put("transitPreference", value).put("modeSource", "user") }
    fun confirmTransport(leg: DayLegKey) { legEdits.getOrPut(leg) { JSONObject() }.put("modeSource", "user") }
}

class DayPlanActions(val workspace: WorkspaceStore) {
    fun snapshot(key: DayPlanKey): DayPlanSnapshot? = workspace.withSnapshot { core -> find(core, key) }

    fun boundaries(snapshot: DayPlanSnapshot): DayBoundaryInput {
        val plan = snapshot.day.optJSONObject("plan")
        fun place(field: String): DayPlace? {
            val id = plan?.optJSONObject(field)?.optString("locationId") ?: return null
            return snapshot.trip.getJSONObject("locations").optJSONObject(id)?.let { DayPlace(id, it.toString()) }
        }
        val departure = jsonNumber(plan?.optJSONObject("start")?.opt("minute"))?.toInt()
        val deadline = jsonNumber(plan?.optJSONObject("end")?.opt("minute"))?.toInt()
        return DayBoundaryInput(place("start"), departure?.let(::clockText).orEmpty(), (departure ?: 0) >= 1440,
            place("end"), deadline?.let(::clockText).orEmpty(), (deadline ?: 0) >= 1440)
    }

    fun locations(snapshot: DayPlanSnapshot): List<DayPlace> = snapshot.trip.getJSONObject("locations").let { locations ->
        locations.keys().asSequence().map { DayPlace(it, locations.getJSONObject(it).toString()) }.toList()
    }
    fun newPlace(place: AmapPlace): DayPlace = DayPlace(uid(), place.location().toString(), true)

    fun saveBoundaries(key: DayPlanKey, draft: DayBoundaryDraft): MutationResult {
        val before = draft.original
        val after = draft.value
        val changeDepart = before.departure != after.departure || before.departureNextDay != after.departureNextDay
        val changeEnd = before.deadline != after.deadline || before.deadlineNextDay != after.deadlineNextDay
        val depart = if (changeDepart) parseDayMinute(after.departure, after.departureNextDay) else null
        val end = if (changeEnd) parseDayMinute(after.deadline, after.deadlineNextDay) else null
        if ((changeDepart && depart == null) || (changeEnd && end == null))
            return MutationResult(MutationStatus.invalid_input, "时间请填HH:mm；跨日请选次日")
        return workspace.mutate { core ->
            val snapshot = find(core, key) ?: return@mutate MutationStatus.missing_entity
            val locations = snapshot.trip.getJSONObject("locations")
            val plan = snapshot.day.optJSONObject("plan") ?: JSONObject().also { snapshot.day.put("plan", it) }
            fun point(field: String, old: DayPlace?, value: DayPlace?): Boolean {
                if (old?.id == value?.id) return true
                if (value == null) { plan.optJSONObject(field)?.remove("locationId"); return true }
                if (value.isNew) locations.put(value.id, value.json())
                else if (!locations.has(value.id)) return false
                val part = plan.optJSONObject(field) ?: JSONObject().also { plan.put(field, it) }
                part.put("locationId", value.id)
                return true
            }
            if (!point("start", before.start, after.start) || !point("end", before.end, after.end)) return@mutate MutationStatus.missing_entity
            if (changeDepart)
                (plan.optJSONObject("start") ?: JSONObject().also { plan.put("start", it) }).put("minute", depart)
            if (changeEnd)
                (plan.optJSONObject("end") ?: JSONObject().also { plan.put("end", it) }).put("minute", end)
            // Validate the merged current values, including concurrent edits to fields this form did not change.
            val a = jsonNumber(plan.optJSONObject("start")?.opt("minute"))
            val b = jsonNumber(plan.optJSONObject("end")?.opt("minute"))
            if (a == null || b == null || a < 0 || b <= a || b >= 2880 ||
                !locations.has(plan.optJSONObject("start")?.optString("locationId").orEmpty()) ||
                !locations.has(plan.optJSONObject("end")?.optString("locationId").orEmpty())) return@mutate MutationStatus.invalid_input
            syncDayPlan(snapshot.trip, snapshot.day)
            MutationStatus.applied
        }
    }

    /** UI route projection does not parse half-typed stay inputs or publish them as formal facts. */
    fun project(snapshot: DayPlanSnapshot, draft: DayScheduleDraft): DayPlanSnapshot {
        require(snapshot.key == draft.key)
        applyEdits(snapshot, draft, false)
        return snapshot
    }

    fun saveSchedule(draft: DayScheduleDraft): MutationResult = try {
        workspace.mutate { core ->
            val snapshot = find(core, draft.key) ?: return@mutate MutationStatus.missing_entity
            val eventIds = objects(snapshot.day.getJSONArray("events")).map { it.getString("id") }.toSet()
            if (draft.eventEdits.keys.any { it !in eventIds }) return@mutate MutationStatus.missing_entity
            syncPlan(snapshot)
            val keys = legs(snapshot).map(::legKey).toSet()
            if (draft.legEdits.keys.any { it !in keys }) return@mutate MutationStatus.missing_entity
            applyEdits(snapshot, draft, true)
            objects(snapshot.day.getJSONArray("events")).forEach(::validateEventTime)
            MutationStatus.applied
        }
    } catch (error: IllegalArgumentException) { MutationResult(MutationStatus.invalid_input, error.message.orEmpty()) }

    fun ticket(snapshot: DayPlanSnapshot, leg: JSONObject): DayRoadTicket {
        val locations = snapshot.trip.getJSONObject("locations")
        val fromId = leg.optString("fromLocationId")
        val toId = leg.optString("toLocationId")
        val a = locations.optJSONObject(fromId)
        val b = locations.optJSONObject(toId)
        return DayRoadTicket(snapshot.key, legKey(leg), fromId, toId, AmapRoadInput(
            AmapCoordinate.fromLocation(a), AmapCoordinate.fromLocation(b), leg.getString("mode"),
            a?.optString("city", snapshot.trip.optString("city")).orEmpty(),
            b?.optString("city", snapshot.trip.optString("city")).orEmpty(), leg.optString("transitPreference"),
            (leg.opt("strategy") as? String),
        ))
    }

    fun accepts(snapshot: DayPlanSnapshot, ticket: DayRoadTicket): Boolean = snapshot.key == ticket.key &&
        legs(snapshot).firstOrNull { legKey(it) == ticket.leg }?.let { this.ticket(snapshot, it) == ticket } == true

    fun legs(snapshot: DayPlanSnapshot): List<JSONObject> = snapshot.day.optJSONObject("plan")?.optJSONArray("legs")?.let(::objects).orEmpty()
    fun legKey(leg: JSONObject) = DayLegKey(leg.getString("from"), leg.getString("to"))

    private fun syncPlan(snapshot: DayPlanSnapshot) {
        if (snapshot.day.optJSONObject("plan") == null) snapshot.day.put("plan", JSONObject())
        syncDayPlan(snapshot.trip, snapshot.day)
    }
    private fun applyEdits(snapshot: DayPlanSnapshot, draft: DayScheduleDraft, includeTimes: Boolean) {
        val events = objects(snapshot.day.getJSONArray("events"))
        if (includeTimes) events.forEach { event -> draft.eventEdits[event.getString("id")]?.let { edit ->
            if (edit.visit.length() > 0) {
                val visit = event.optJSONObject("visit") ?: JSONObject().also { event.put("visit", it) }
                edit.visit.keys().forEach { bound ->
                    val text = edit.visit.getString(bound)
                    if (text.isBlank()) visit.remove(bound) else {
                        val value = text.toDoubleOrNull()
                        require(value != null && value.isFinite() && value >= 0) { "停留时间须为非负分钟数" }
                        visit.put(bound, value)
                    }
                }
            }
            if (edit.values.has("fixedText")) {
                val text = edit.values.getString("fixedText")
                if (text.isBlank()) event.remove("fixedStart") else event.put("fixedStart",
                    parseDayMinute(text, edit.values.getBoolean("fixedNextDay")) ?: throw IllegalArgumentException("预约时间请填HH:mm"))
            }
            validateEventTime(event)
        } }
        syncPlan(snapshot)
        legs(snapshot).forEach { leg -> draft.legEdits[legKey(leg)]?.let { fields ->
            fields.keys().forEach { field -> if (fields.isNull(field)) leg.remove(field) else leg.put(field, fields.get(field)) }
        } }
        syncDayPlan(snapshot.trip, snapshot.day)
        // Once an issued input is obsolete, returning to it later must not revive its old result.
        val currentTickets = legs(snapshot).map { ticket(snapshot, it) }.toSet()
        draft.roads.keys.retainAll(currentTickets)
        legs(snapshot).forEach { leg ->
            val ticket = ticket(snapshot, leg)
            when (val result = draft.roads[ticket]) {
                is AmapResult.Ready -> if (result.value.input == ticket.input) { leg.put("estimate", result.value.estimate()); leg.remove("queryState") }
                AmapResult.Pending -> leg.put("queryState", "pending")
                AmapResult.Cancelled -> leg.put("queryState", "cancelled")
                is AmapResult.Failed, is AmapResult.NeedsInput, is AmapResult.Unsupported, AmapResult.NotConfigured -> leg.put("queryState", "failed")
                null -> Unit
            }
        }
    }

    private fun find(core: JSONObject?, key: DayPlanKey): DayPlanSnapshot? {
        if (key.dayId.isEmpty()) return null
        val trip = core?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == key.tripId } ?: return null
        val day = objects(trip.getJSONArray("days")).find { it.getString("id") == key.dayId } ?: return null
        return DayPlanSnapshot(key, trip, day)
    }
}

fun parseDayMinute(text: String, nextDay: Boolean): Int? = minute(text)?.plus(if (nextDay) 1440 else 0)

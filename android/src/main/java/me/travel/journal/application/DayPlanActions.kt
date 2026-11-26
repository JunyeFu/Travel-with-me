package me.travel.journal.application

import java.time.LocalDate
import java.time.format.DateTimeParseException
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
    val departureDate: LocalDate? = null, val deadlineDate: LocalDate? = null,
)
data class DayBoundaryDraft(val original: DayBoundaryInput, val value: DayBoundaryInput)
enum class DayBoundaryField { start, departure, end, deadline }

internal fun readBoundaryDate(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (_: DateTimeParseException) {
    null
}

internal fun boundaryDateOffset(date: LocalDate?, days: Long): LocalDate? =
    date?.toEpochDay()?.plus(days)?.takeIf { it in LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay() }
        ?.let(LocalDate::ofEpochDay)

fun DayBoundaryInput.issues(): Map<DayBoundaryField, String> = buildMap {
    if (start == null) put(DayBoundaryField.start, "请选择起点")
    if (end == null) put(DayBoundaryField.end, "请选择终点")
    val departureMinute = parseDayMinute(departure, departureNextDay)
    val deadlineMinute = parseDayMinute(deadline, deadlineNextDay)
    if (departureMinute == null) put(DayBoundaryField.departure, "请选择出发时间")
    if (deadlineMinute == null) put(DayBoundaryField.deadline, "请选择结束时间")
    if (departureMinute != null && deadlineMinute != null) {
        val startDate = departureDate
        val endDate = deadlineDate
        val days = if (startDate != null && endDate != null) endDate.toEpochDay() - startDate.toEpochDay() else null
        when {
            days != null && days > 0 && departureNextDay ->
                put(DayBoundaryField.deadline, "目标结束超出当天安排范围")
            days != null && days > 1 -> put(DayBoundaryField.deadline, "目标结束最晚可选出发次日")
            days != null && (days < 0 || days == 0L && deadlineMinute % 1440 <= departureMinute % 1440) ->
                put(DayBoundaryField.deadline, "结束时间须晚于出发时间")
            days == null && deadlineMinute <= departureMinute ->
                put(DayBoundaryField.deadline, "结束时间须晚于出发时间")
        }
    }
}
data class DayPlanSnapshot(val key: DayPlanKey, val trip: JSONObject, val day: JSONObject)
data class DayLegKey(val from: String, val to: String)
internal fun dayLegEndpointName(node: String, locationId: String, locations: JSONObject, events: Map<String, JSONObject>): String =
    if (node == "start" || node == "end") locations.optJSONObject(locationId)?.optString("name").orEmpty()
        .ifBlank { if (node == "start") "待选起点" else "待选终点" }
    else events[node]?.title().orEmpty()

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
    fun appointment(eventId: String, text: String, nextDay: Boolean, enabled: Boolean = text.isNotBlank()) {
        eventEdits.getOrPut(eventId) { DayEventTimeEdit() }.values
            .put("fixedText", text).put("fixedNextDay", nextDay).put("fixedEnabled", enabled)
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
        val dayDate = readBoundaryDate(plan?.optString("travelDate").orEmpty())
        return DayBoundaryInput(place("start"), departure?.let(::clockText).orEmpty(), (departure ?: 0) >= 1440,
            place("end"), deadline?.let(::clockText).orEmpty(), (deadline ?: 0) >= 1440,
            departure?.let { boundaryDateOffset(dayDate, (it / 1440).toLong()) },
            deadline?.let { boundaryDateOffset(dayDate, (it / 1440).toLong()) })
    }

    fun locations(snapshot: DayPlanSnapshot): List<DayPlace> = snapshot.trip.getJSONObject("locations").let { locations ->
        locations.keys().asSequence().map { DayPlace(it, locations.getJSONObject(it).toString()) }.toList()
    }
    fun newPlace(place: AmapPlace): DayPlace = DayPlace(uid(), place.location().toString(), true)

    fun saveBoundaries(key: DayPlanKey, draft: DayBoundaryDraft): MutationResult {
        val before = draft.original
        val after = draft.value
        val departDateChanged = before.departureDate != after.departureDate
        val endDateChanged = before.deadlineDate != after.deadlineDate
        val dateChanged = departDateChanged || endDateChanged
        val departClockChanged = before.departure != after.departure
        val endClockChanged = before.deadline != after.deadline
        val departOffsetChanged = before.departureNextDay != after.departureNextDay
        val endOffsetChanged = before.deadlineNextDay != after.deadlineNextDay
        var error = ""
        val result = workspace.mutate { core ->
            val snapshot = find(core, key) ?: return@mutate MutationStatus.missing_entity
            val current = boundaries(snapshot)
            val merged = current.copy(
                start = if (before.start?.id == after.start?.id) current.start else after.start,
                end = if (before.end?.id == after.end?.id) current.end else after.end,
                departure = if (departClockChanged) after.departure else current.departure,
                deadline = if (endClockChanged) after.deadline else current.deadline,
                departureNextDay = if (departOffsetChanged) after.departureNextDay else current.departureNextDay,
                deadlineNextDay = if (endOffsetChanged) after.deadlineNextDay else current.deadlineNextDay,
                departureDate = if (departDateChanged) after.departureDate else current.departureDate,
                deadlineDate = if (endDateChanged) after.deadlineDate else current.deadlineDate,
            )
            val previousAnchor = readBoundaryDate(snapshot.day.optJSONObject("plan")?.optString("travelDate").orEmpty())
            val anchor = when {
                !dateChanged -> null
                !departDateChanged && previousAnchor != null -> previousAnchor
                else -> if (merged.departureDate != null)
                    boundaryDateOffset(merged.departureDate, if (merged.departureNextDay) -1 else 0)
                else boundaryDateOffset(merged.deadlineDate, if (merged.deadlineNextDay) -1 else 0)
            }
            fun offset(date: LocalDate?, next: Boolean): Long =
                if (anchor != null && date != null) date.toEpochDay() - anchor.toEpochDay() else if (next) 1 else 0
            val departOffset = offset(merged.departureDate, merged.departureNextDay)
            val endOffset = offset(merged.deadlineDate, merged.deadlineNextDay)
            val a = parseDayMinute(merged.departure, departOffset == 1L)
            val b = parseDayMinute(merged.deadline, endOffset == 1L)
            error = when {
                merged.start == null -> "请选择起点"
                a == null -> "请选择出发时间"
                merged.end == null -> "请选择终点"
                b == null -> "请选择结束时间"
                dateChanged && anchor == null -> "日期超出当天安排范围"
                departOffset < 0 || endOffset < 0 -> "结束时间须晚于出发时间"
                departOffset == 1L && endOffset > 1 -> "目标结束超出当天安排范围"
                departOffset > 1 || endOffset > 1 -> "目标结束最晚可选出发次日"
                b <= a -> "结束时间须晚于出发时间"
                else -> ""
            }
            if (error.isNotEmpty()) return@mutate MutationStatus.invalid_input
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
            if (departClockChanged || departOffsetChanged || dateChanged) plan.getJSONObject("start").put("minute", a)
            if (endClockChanged || endOffsetChanged || dateChanged) plan.getJSONObject("end").put("minute", b)
            if (anchor != null) plan.put("travelDate", anchor.toString())
            val storedStart = jsonNumber(plan.optJSONObject("start")?.opt("minute"))
            val storedEnd = jsonNumber(plan.optJSONObject("end")?.opt("minute"))
            if (storedStart == null || storedEnd == null || storedStart < 0 || storedEnd <= storedStart || storedEnd >= 2880 ||
                !locations.has(plan.optJSONObject("start")?.optString("locationId").orEmpty()) ||
                !locations.has(plan.optJSONObject("end")?.optString("locationId").orEmpty())) return@mutate MutationStatus.invalid_input
            syncDayPlan(snapshot.trip, snapshot.day)
            MutationStatus.applied
        }
        return if (result.status == MutationStatus.invalid_input && error.isNotEmpty()) result.copy(message = error) else result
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
                if (!edit.values.optBoolean("fixedEnabled", text.isNotBlank())) event.remove("fixedStart")
                else event.put("fixedStart", parseDayMinute(text, edit.values.getBoolean("fixedNextDay"))
                    ?: throw IllegalArgumentException("请选择固定到达时间"))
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

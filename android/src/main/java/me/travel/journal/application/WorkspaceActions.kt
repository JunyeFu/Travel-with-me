package me.travel.journal.application

import me.travel.journal.*
import me.travel.journal.data.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class EventEdit(val dayId: String, val eventId: String?, val fields: JSONObject,
    val destinationDayId: String? = null, val location: JSONObject? = null,
    val insertAfterEventId: String? = null)

class WorkspaceActions(val store: WorkspaceStore, private val presentation: PresentationStore) {
    fun createTrip(name: String, city: String): MutationResult {
        if (name.isBlank()) return invalid("请填写行程名称")
        return adoptTrip(trip(name.trim(), city.trim()))
    }
    fun adoptTrip(candidate: JSONObject): MutationResult {
        val incoming = try {
            parse(obj("trips" to JSONArray().put(candidate), "activeTripId" to candidate.getString("id")).toString())
                .getJSONArray("trips").getJSONObject(0)
        } catch (_: JSONException) { return invalid("行程格式无效") }
          catch (error: IllegalArgumentException) { return invalid(error.message.orEmpty()) }
        val id = incoming.getString("id")
        return store.mutate { workspace ->
            val trips = workspace.getJSONArray("trips")
            if (trips.length() >= 3 || objects(trips).any { it.getString("id") == id }) MutationStatus.invalid_input
            else { trips.put(incoming); workspace.put("activeTripId", id); MutationStatus.applied }
        }.let { if (it.status == MutationStatus.invalid_input) it.copy(message = "最多三条独立行程，不能重复导入同一行程") else if (it.accepted) it.copy(entityId = id) else it }
    }
    fun updateTrip(tripId: String, title: String? = null, city: String? = null): MutationResult {
        if (title != null && title.isBlank()) return invalid("请填写行程名称")
        return mutateTrip(tripId) { trip ->
            title?.let { trip.put("title", it.trim()) }
            city?.let { if (trip.optString("city") != it) { trip.put("city", it.trim()); objects(trip.getJSONArray("days")).forEach { day -> syncDayPlan(trip, day) } } }
            MutationStatus.applied
        }
    }
    fun selectTrip(tripId: String) = store.mutate { workspace ->
        if (objects(workspace.getJSONArray("trips")).none { it.getString("id") == tripId }) MutationStatus.missing_entity
        else { workspace.put("activeTripId", tripId); MutationStatus.applied }
    }
    fun replaceWorkspace(candidate: JSONObject, saveRestorePoint: Boolean): MutationResult = store.withSnapshot {
        afterDeletion(store.replace(candidate, saveRestorePoint))
    }
    fun deleteTrip(tripId: String): MutationResult = store.withSnapshot {
        afterDeletion(store.mutate { workspace ->
            val trips = workspace.getJSONArray("trips")
            val index = objects(trips).indexOfFirst { it.getString("id") == tripId }
            if (index < 0) MutationStatus.missing_entity else {
                trips.remove(index)
                if (workspace.optString("activeTripId") == tripId)
                    workspace.put("activeTripId", trips.optJSONObject(0)?.getString("id") ?: JSONObject.NULL)
                MutationStatus.applied
            }
        })
    }
    fun addDay(tripId: String, name: String): MutationResult {
        if (name.isBlank()) return invalid("请填写日期名称")
        val next = day(name.trim())
        return mutateTrip(tripId) { it.getJSONArray("days").put(next); MutationStatus.applied }
            .let { if (it.accepted) it.copy(entityId = next.getString("id")) else it }
    }
    fun updateDay(tripId: String, dayId: String, title: String): MutationResult {
        if (title.isBlank()) return invalid("请填写日期名称")
        return mutateDay(tripId, dayId) { _, day -> day.put("title", title.trim()); MutationStatus.applied }
    }
    fun removeDay(tripId: String, dayId: String): MutationResult = mutateTrip(tripId) { trip ->
        val days = trip.getJSONArray("days")
        val index = objects(days).indexOfFirst { it.getString("id") == dayId }
        when {
            index < 0 -> MutationStatus.missing_entity
            days.length() == 1 -> MutationStatus.invalid_input
            else -> {
                objects(days.getJSONObject(index).getJSONArray("events")).forEach { trip.getJSONArray("unscheduled").put(it) }
                days.remove(index)
                MutationStatus.applied
            }
        }
    }
    fun addEvent(tripId: String, dayId: String, fields: JSONObject, location: JSONObject? = null) =
        saveEvent(tripId, EventEdit(dayId, null, fields, location = location))
    fun updateEvent(tripId: String, dayId: String, eventId: String, fields: JSONObject) =
        saveEvent(tripId, EventEdit(dayId, eventId, fields))

    fun saveEvent(tripId: String, edit: EventEdit): MutationResult {
        if (edit.eventId != null && edit.insertAfterEventId != null) return invalid("仅新增活动可指定插入位置")
        val savedEventId = edit.eventId ?: uid()
        val fields = JSONObject(edit.fields.toString())
        val allowed = setOf("title", "note", "timeSlot", "visit", "fixedStart", "routeToNext", "icon")
        if (fields.keys().asSequence().any { it !in allowed }) return invalid("活动字段无效")
        if (fields.has("title") && (fields.opt("title") !is String || fields.getString("title").isBlank())) return invalid("请填写活动标题")
        if (edit.eventId == null && !fields.has("title")) return invalid("请填写活动标题")
        if (fields.has("note") && fields.opt("note") !is String) return invalid("备注无效")
        if (fields.has("timeSlot") && fields.optString("timeSlot") !in slots) return invalid("时段无效")
        if (fields.has("routeToNext") && fields.optJSONObject("routeToNext")?.optString("mode") !in modes) return invalid("交通方式无效")
        val location = edit.location?.let { JSONObject(it.toString()) }
        if (location != null && !location.isNull("lnglat") && location.optJSONArray("lnglat")?.let(::validCoordinates) != true) return invalid("地点坐标无效")
        return mutateTrip(tripId) { trip ->
            val source = eventList(trip, edit.dayId) ?: return@mutateTrip MutationStatus.missing_entity
            val index = objects(source).indexOfFirst { it.getString("id") == edit.eventId }
            if (edit.eventId != null && index < 0) return@mutateTrip MutationStatus.missing_entity
            val destinationId = edit.destinationDayId ?: edit.dayId
            val destination = eventList(trip, destinationId) ?: return@mutateTrip MutationStatus.missing_entity
            val insertion = edit.insertAfterEventId?.let { anchorId ->
                val anchor = objects(destination).indexOfFirst { it.getString("id") == anchorId }
                if (anchor < 0) return@mutateTrip MutationStatus.missing_entity
                anchor + 1
            }
            val event = if (index < 0) obj("id" to savedEventId, "icon" to "place") else source.getJSONObject(index)
            fields.keys().forEach { key -> if (fields.isNull(key)) event.remove(key) else event.put(key, fields.get(key)) }
            try { validateEventTime(event) } catch (_: IllegalArgumentException) { return@mutateTrip MutationStatus.invalid_input }
            if (location != null) {
                val locationId = uid()
                trip.getJSONObject("locations").put(locationId, location)
                event.put("locationId", locationId)
            }
            if (index < 0 || destinationId != edit.dayId) {
                if (index >= 0) source.remove(index)
                if (insertion == null) destination.put(event)
                else {
                    val ordered = objects(destination).toMutableList().apply { add(insertion, event) }
                    ordered.forEachIndexed { position, item -> destination.put(position, item) }
                }
            }
            if (fields.has("routeToNext")) {
                objects(trip.getJSONArray("days")).forEach { day ->
                    day.optJSONObject("plan")?.optJSONArray("legs")?.let(::objects)?.filter { it.optString("from") == savedEventId }?.forEach { leg ->
                        val mode = event.getJSONObject("routeToNext").getString("mode")
                        leg.put("mode", mode).put("modeSource", "user")
                        if (mode != "transit") leg.remove("transitPreference")
                    }
                }
            }
            if (index < 0 || destinationId != edit.dayId || location != null || fields.has("routeToNext")) {
                objects(trip.getJSONArray("days")).filter { it.getString("id") in setOf(edit.dayId, destinationId) }.forEach { syncDayPlan(trip, it) }
            }
            MutationStatus.applied
        }.let { if (it.accepted) it.copy(entityId = savedEventId) else it }
    }
    fun moveEvent(tripId: String, dayId: String, eventId: String, targetDayId: String, targetIndex: Int): MutationResult = mutateTrip(tripId) { trip ->
        val source = eventList(trip, dayId) ?: return@mutateTrip MutationStatus.missing_entity
        val target = eventList(trip, targetDayId) ?: return@mutateTrip MutationStatus.missing_entity
        val index = objects(source).indexOfFirst { it.getString("id") == eventId }
        if (index < 0) return@mutateTrip MutationStatus.missing_entity
        val limit = target.length() - if (source === target) 1 else 0
        if (targetIndex !in 0..limit) return@mutateTrip MutationStatus.invalid_input
        val event = source.getJSONObject(index)
        source.remove(index)
        val ordered = objects(target).toMutableList().apply { add(targetIndex, event) }
        for (i in ordered.indices) target.put(i, ordered[i])
        objects(trip.getJSONArray("days")).filter { it.getString("id") in setOf(dayId, targetDayId) }.forEach { syncDayPlan(trip, it) }
        MutationStatus.applied
    }
    fun shiftEvent(tripId: String, dayId: String, eventId: String, delta: Int): MutationResult = store.withSnapshot { workspace ->
        val trip = workspace?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == tripId }
        val list = trip?.let { eventList(it, dayId) }
        val index = list?.let(::objects)?.indexOfFirst { it.getString("id") == eventId } ?: -1
        if (index < 0) MutationResult(MutationStatus.missing_entity)
        else moveEvent(tripId, dayId, eventId, dayId, index + delta)
    }
    fun removeEvent(tripId: String, dayId: String, eventId: String): MutationResult = store.withSnapshot {
        afterDeletion(mutateTrip(tripId) { trip ->
            val events = eventList(trip, dayId) ?: return@mutateTrip MutationStatus.missing_entity
            val index = objects(events).indexOfFirst { it.getString("id") == eventId }
            if (index < 0) MutationStatus.missing_entity else {
                events.remove(index)
                objects(trip.getJSONArray("days")).find { it.getString("id") == dayId }?.let { syncDayPlan(trip, it) }
                MutationStatus.applied
            }
        })
    }
    fun bindPlace(tripId: String, dayId: String, eventId: String, place: JSONObject) =
        saveEvent(tripId, EventEdit(dayId, eventId, JSONObject(), location = place))

    fun updateDayPlan(tripId: String, dayId: String, plan: JSONObject): MutationResult {
        val nextPlan = JSONObject(plan.toString())
        val start = nextPlan.optJSONObject("start")
        val end = nextPlan.optJSONObject("end")
        val from = jsonNumber(start?.opt("minute"))
        val until = jsonNumber(end?.opt("minute"))
        if (start == null || end == null || from == null || until == null || from < 0 || until <= from || until >= 2880) return invalid("请检查当天起止时间")
        return mutateDay(tripId, dayId) { trip, day ->
            val locations = trip.getJSONObject("locations")
            if (!locations.has(start.optString("locationId")) || !locations.has(end.optString("locationId"))) MutationStatus.missing_entity
            else { day.put("plan", nextPlan); syncDayPlan(trip, day); MutationStatus.applied }
        }
    }
    fun upsertCustomInfo(tripId: String, eventId: String, info: CustomInfo): MutationResult = store.withSnapshot { workspace ->
        if (!hasEvent(workspace, tripId, eventId)) MutationResult(MutationStatus.missing_entity)
        else presentation.upsertCustomInfo(tripId, eventId, info)
    }
    fun removeCustomInfo(tripId: String, eventId: String, infoId: String): MutationResult = store.withSnapshot { workspace ->
        if (!hasEvent(workspace, tripId, eventId)) MutationResult(MutationStatus.missing_entity)
        else presentation.removeCustomInfo(tripId, eventId, infoId)
    }
    fun setCover(tripId: String, assetId: String?): MutationResult = store.withSnapshot { workspace ->
        if (workspace == null || objects(workspace.getJSONArray("trips")).none { it.getString("id") == tripId }) MutationResult(MutationStatus.missing_entity)
        else presentation.setCover(tripId, assetId)
    }

    private fun mutateTrip(id: String, change: (JSONObject) -> MutationStatus) = store.mutate { workspace ->
        val trip = objects(workspace.getJSONArray("trips")).find { it.getString("id") == id }
        if (trip == null) MutationStatus.missing_entity else change(trip)
    }
    private fun mutateDay(tripId: String, dayId: String, change: (JSONObject, JSONObject) -> MutationStatus) = mutateTrip(tripId) { trip ->
        val day = objects(trip.getJSONArray("days")).find { it.getString("id") == dayId }
        if (day == null) MutationStatus.missing_entity else change(trip, day)
    }
    private fun eventList(trip: JSONObject, dayId: String): JSONArray? = if (dayId.isEmpty()) trip.getJSONArray("unscheduled")
        else objects(trip.getJSONArray("days")).find { it.getString("id") == dayId }?.getJSONArray("events")
    private fun hasEvent(workspace: JSONObject?, tripId: String, eventId: String): Boolean {
        val trip = workspace?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == tripId } ?: return false
        return (objects(trip.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } + objects(trip.getJSONArray("unscheduled"))).any { it.getString("id") == eventId }
    }
    private fun afterDeletion(core: MutationResult): MutationResult {
        if (core.status != MutationStatus.applied) return core
        val tidy = presentation.retainEntities(store.snapshot()!!)
        return if (tidy.accepted) core else core.copy(message = "删除已保存，详情整理失败；仍在使用的图片已保留")
    }
    private fun invalid(message: String) = MutationResult(MutationStatus.invalid_input, message)
}

/** Rebuild only real adjacency; retain a road estimate only while its actual request still matches. */
fun syncDayPlan(trip: JSONObject, day: JSONObject) {
    val plan = day.optJSONObject("plan") ?: return
    val events = objects(day.getJSONArray("events"))
    val nodes = listOf("start" to plan.optJSONObject("start")?.optString("locationId").orEmpty()) +
        events.map { it.getString("id") to it.optString("locationId") } +
        ("end" to plan.optJSONObject("end")?.optString("locationId").orEmpty())
    val old = plan.optJSONArray("legs")?.let(::objects).orEmpty()
    val locations = trip.getJSONObject("locations")
    val legs = nodes.zipWithNext().map { (from, to) ->
        val previous = old.find { it.optString("from") == from.first && it.optString("to") == to.first }
        val sourceEvent = events.find { it.getString("id") == from.first }
        val manual = sourceEvent?.optJSONObject("routeToNext")?.takeIf { it.optBoolean("manual") }
        val mode = previous?.optString("mode") ?: manual?.optString("mode") ?: "walking"
        val leg = previous?.let { JSONObject(it.toString()) } ?: obj("from" to from.first, "to" to to.first, "mode" to mode)
        leg.put("mode", mode).put("fromLocationId", from.second).put("toLocationId", to.second)
        if (previous == null && manual != null) leg.put("modeSource", "user")
        val query = leg.optJSONObject("estimate")?.optJSONObject("query")
        val a = locations.optJSONObject(from.second)
        val b = locations.optJSONObject(to.second)
        val matches = query != null && query.optString("mode") == mode &&
            query.optJSONArray("from")?.toString() == a?.optJSONArray("lnglat")?.toString() &&
            query.optJSONArray("to")?.toString() == b?.optJSONArray("lnglat")?.toString() &&
            query.optString("fromCity") == a?.optString("city", trip.optString("city")) &&
            query.optString("toCity") == b?.optString("city", trip.optString("city")) &&
            query.optString("transitPreference") == leg.optString("transitPreference") &&
            query.opt("strategy").takeUnless { it == JSONObject.NULL } == leg.opt("strategy").takeUnless { it == JSONObject.NULL }
        if (!matches) leg.put("queryState", "changed")
        leg
    }
    if (old.any(::hasRealRoadEstimate) && legs.none(::hasRealRoadEstimate)) {
        plan.put("hadRealRoadEstimate", true)
    }
    plan.put("legs", JSONArray(legs))
}

internal fun hasRealRoadEstimate(leg: JSONObject): Boolean =
    leg.optJSONObject("estimate")?.optString("status") == "real"

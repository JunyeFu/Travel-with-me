package me.travel.journal.repairs

import android.content.Context
import java.io.File
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import org.json.JSONArray
import org.json.JSONObject

object WarmWorkspaceChecks {
    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val dir = File(context.filesDir, "qa-workspace-${uid()}").apply { mkdirs() }
        val trip = trip("共享操作", "北京")
        val tripId = trip.getString("id")
        val day = trip.getJSONArray("days").getJSONObject(0)
        val dayId = day.getString("id")
        val locations = trip.getJSONObject("locations")
        for ((index, id) in listOf("a", "b", "c").withIndex()) locations.put(id, obj("name" to id, "lnglat" to JSONArray(listOf(116.3 + index * .01, 39.9)), "city" to "北京"))
        day.getJSONArray("events").put(obj("id" to "event", "title" to "活动", "note" to "原备注", "locationId" to "b",
            "visit" to obj("min" to 15, "max" to 30), "routeToNext" to obj("mode" to "walking", "manual" to true)))
        fun leg(from: String, to: String, a: String, b: String, mode: String = "walking") = obj(
            "from" to from, "to" to to, "fromLocationId" to a, "toLocationId" to b, "mode" to mode,
            "estimate" to obj("status" to "real", "seconds" to 600, "distance" to 1000,
                "query" to obj("mode" to mode, "from" to locations.getJSONObject(a).getJSONArray("lnglat"), "to" to locations.getJSONObject(b).getJSONArray("lnglat"), "fromCity" to "北京", "toCity" to "北京")))
        day.put("plan", obj("start" to obj("locationId" to "a", "minute" to 540), "end" to obj("locationId" to "c", "minute" to 1080),
            "legs" to JSONArray().put(leg("start", "event", "a", "b")).put(leg("event", "end", "b", "c"))))
        val seed = export(obj("trips" to JSONArray().put(trip), "activeTripId" to tripId))
        val file = File(dir, "workspace.json")
        writeAtomic(file, seed)
        val store = WorkspaceStore(file, File(dir, "restore.json")) { seed }
        val presentation = PresentationStore(dir, AssetStore(dir))
        val actions = WorkspaceActions(store, presentation)
        fun currentTrip() = store.snapshot()!!.getJSONArray("trips").let(::objects).first { it.getString("id") == tripId }
        fun currentDay() = objects(currentTrip().getJSONArray("days")).first { it.getString("id") == dayId }
        fun currentEvent() = currentDay().getJSONArray("events").getJSONObject(0)

        val form = EventDraft(currentTrip(), currentEvent(), dayId)
        actions.updateEvent(tripId, dayId, "event", obj("title" to "另一入口的标题"))
        form.note = "只改备注"
        val manual = actions.saveEvent(tripId, EventEdit(dayId, "event", form.fields(15.0, 30.0, null)))
        check("D02-manual-fields-preserve-concurrent", manual.accepted && currentEvent().title() == "另一入口的标题" && currentEvent().optString("note") == "只改备注")
        check("D02-note-keeps-real-estimates", objects(currentDay().getJSONObject("plan").getJSONArray("legs")).all { it.optString("queryState").isEmpty() && it.getJSONObject("estimate").getInt("seconds") == 600 })

        val changedPlan = JSONObject(currentDay().getJSONObject("plan").toString())
        changedPlan.getJSONArray("legs").put(1, leg("event", "end", "b", "c", "driving"))
        val planSaved = actions.updateDayPlan(tripId, dayId, changedPlan)
        val savedLeg = currentDay().getJSONObject("plan").getJSONArray("legs").getJSONObject(1)
        check("D02-plan-mode-overrides-old-event-mode", planSaved.accepted && savedLeg.getString("mode") == "driving" && savedLeg.optString("queryState").isEmpty() && evaluateDayPlan(currentDay()).getString("status") == "within-window")
        val strategyPlan = JSONObject(currentDay().getJSONObject("plan").toString())
        strategyPlan.getJSONArray("legs").getJSONObject(1).put("strategy", "current-policy")
            .getJSONObject("estimate").getJSONObject("query").put("strategy", "previous-policy")
        actions.updateDayPlan(tripId, dayId, strategyPlan)
        check("D02-request-strategy-invalidates-old-estimate", currentDay().getJSONObject("plan").getJSONArray("legs").getJSONObject(1).optString("queryState") == "changed")
        actions.updateEvent(tripId, dayId, "event", obj("routeToNext" to obj("mode" to "riding", "manual" to true)))
        val invalidatedLeg = currentDay().getJSONObject("plan").getJSONArray("legs").getJSONObject(1)
        check("D02-activity-mode-invalidates-outgoing-only", invalidatedLeg.getString("mode") == "riding" && invalidatedLeg.getString("queryState") == "changed" && currentDay().getJSONObject("plan").getJSONArray("legs").getJSONObject(0).optString("queryState").isEmpty())
        actions.upsertCustomInfo(tripId, "event", CustomInfo("ticket", "ticket", "门票", "已预约"))
        val secondDay = actions.addDay(tripId, "第二天").entityId!!
        val moved = actions.moveEvent(tripId, dayId, "event", secondDay, 0)
        val movedEvent = objects(currentTrip().getJSONArray("days")).first { it.getString("id") == secondDay }.getJSONArray("events").getJSONObject(0)
        check("D02-cross-day-keeps-identity-extension", moved.accepted && movedEvent.getString("id") == "event" && movedEvent.getString("locationId") == "b" &&
            movedEvent.getJSONObject("visit").getInt("min") == 15 && movedEvent.getString("note") == "只改备注" && presentation.customInfo(tripId, "event").single().getString("id") == "ticket")
        val newLegs = currentDay().getJSONObject("plan").getJSONArray("legs")
        check("D02-move-rebuilds-adjacency", newLegs.length() == 1 && newLegs.getJSONObject(0).getString("from") == "start" && newLegs.getJSONObject(0).getString("to") == "end" && newLegs.getJSONObject(0).getString("queryState") == "changed")
        val beforeInvalid = store.raw.value
        check("D02-unknown-day-is-not-unscheduled", actions.addEvent(tripId, "removed-day", obj("title" to "无效目标")).status == MutationStatus.missing_entity && store.raw.value == beforeInvalid)

        val insertDir = File(dir, "insert-after").apply { mkdirs() }
        val insertFile = File(insertDir, "workspace.json")
        val insertStore = WorkspaceStore(insertFile, File(insertDir, "restore.json")) { seed }
        val insertActions = WorkspaceActions(insertStore, PresentationStore(insertDir, AssetStore(insertDir)))
        val tail = insertActions.addEvent(tripId, dayId, obj("title" to "末尾活动")).entityId!!
        val inserted = insertActions.saveEvent(tripId, EventEdit(dayId, null, obj("title" to "锚点后的活动"), insertAfterEventId = "event"))
        val reopenedInsertion = WorkspaceStore(insertFile, File(insertDir, "restore.json")) { error("must reopen persisted insertion") }
            .snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events")
        check("D02-insert-after-persisted-order", inserted.status == MutationStatus.applied &&
            objects(reopenedInsertion).map { it.getString("id") } == listOf("event", inserted.entityId, tail))
        val beforeMissingAnchor = insertFile.readText()
        val missingAnchor = insertActions.saveEvent(tripId, EventEdit(dayId, null, obj("title" to "不可提交"),
            location = obj("name" to "不应落盘的地点"), insertAfterEventId = "removed-anchor"))
        check("D02-missing-insert-anchor-no-write", missingAnchor.status == MutationStatus.missing_entity && insertFile.readText() == beforeMissingAnchor)
        val existingAnchor = insertActions.saveEvent(tripId, EventEdit(dayId, "event", obj("note" to "不可提交"), insertAfterEventId = tail))
        check("D02-insert-after-only-new-event", existingAnchor.status == MutationStatus.invalid_input && insertFile.readText() == beforeMissingAnchor)

        val failedDir = File(dir, "failed").apply { mkdirs() }
        val failedFile = File(failedDir, "workspace.json")
        writeAtomic(failedFile, seed)
        val failedStore = WorkspaceStore(failedFile, File(failedDir, "restore.json")) { seed }
        val failedPresentation = PresentationStore(failedDir, AssetStore(failedDir))
        val failedActions = WorkspaceActions(failedStore, failedPresentation)
        failedActions.upsertCustomInfo(tripId, "event", CustomInfo("ticket", "ticket", "门票", "保留"))
        File(failedFile.path + ".new").mkdirs()
        check("D02-core-failure-keeps-extension", failedActions.removeEvent(tripId, dayId, "event").status == MutationStatus.save_failed && failedPresentation.customInfo(tripId, "event").single().getString("value") == "保留")

        File(presentation.file.path + ".new").mkdirs()
        val deleted = actions.removeEvent(tripId, secondDay, "event")
        check("D02-core-success-tidy-failure-is-applied", deleted.status == MutationStatus.applied && deleted.message.isNotBlank() &&
            objects(currentTrip().getJSONArray("days")).first { it.getString("id") == secondDay }.getJSONArray("events").length() == 0)
        actions.createTrip("二", "上海"); actions.createTrip("三", "杭州")
        check("D02-fourth-trip-refused", actions.createTrip("四", "成都").status == MutationStatus.invalid_input && store.snapshot()!!.getJSONArray("trips").length() == 3)
        val tripIds = objects(store.snapshot()!!.getJSONArray("trips")).map { it.getString("id") }
        tripIds.forEach { actions.deleteTrip(it) }
        check("D02-delete-last-is-legal-empty", store.snapshot()!!.getJSONArray("trips").length() == 0 && store.snapshot()!!.isNull("activeTripId"))
        return results
    }
}

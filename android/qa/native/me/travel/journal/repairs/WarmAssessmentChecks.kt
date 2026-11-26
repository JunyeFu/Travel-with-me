package me.travel.journal.repairs

import android.content.Context
import java.io.File
import java.time.LocalDate
import java.util.UUID
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import org.json.JSONArray
import org.json.JSONObject

/** All road estimates are synthetic test inputs. No provider calls, business write from the service, or model text. */
object WarmAssessmentChecks {
    @JvmStatic fun pure(directory: File, existingCases: JSONArray? = null): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        if (existingCases != null) for (i in 0 until existingCases.length()) {
            val c = existingCases.getJSONObject(i)
            val day = c.getJSONObject("day")
            val accepted = try { objects(day.getJSONArray("events")).forEach(::validateEventTime); true } catch (_: IllegalArgumentException) { false }
            val actual = evaluateDayPlan(day)
            val expected = c.getJSONObject("expected")
            check("B04-web-native-${c.getString("id")}", accepted == c.getBoolean("accepted") &&
                actual.getString("status") == expected.getString("status") && actual.get("completion").toString() == expected.get("completion").toString() &&
                actual.get("conflicts").toString() == expected.get("conflicts").toString())
        }
        fun service(trip: JSONObject) = DayPlanService(seeded(directory, trip))
        val base = fixture()
        val result = service(base).evaluateDay("trip", "day")
        val expected = evaluateDayPlan(base.getJSONArray("days").getJSONObject(0))
        check("B04-service-equals-pure", result.status == expected.getString("status") && result.completionSeconds ==
            AssessmentRange(expected.getJSONArray("completion").getDouble(0), expected.getJSONArray("completion").getDouble(1)))
        check("B04-real-without-query-state", result.complete && result.latest && result.marginSeconds == AssessmentRange(4800.0, 5400.0))
        val withoutPlan = fixture().apply { getJSONArray("days").getJSONObject(0).remove("plan") }
        check("B04-no-plan-incomplete", service(withoutPlan).evaluateDay("trip", "day").let { !it.complete && it.status == "incomplete" && it.completionSeconds == null && it.needsDaySettings })
        for (missing in listOf("stay", "first", "last", "mode")) {
            val t = fixture()
            val day = t.getJSONArray("days").getJSONObject(0)
            val legs = day.getJSONObject("plan").getJSONArray("legs")
            when (missing) {
                "stay" -> day.getJSONArray("events").getJSONObject(0).remove("visit")
                "first" -> legs.remove(0)
                "last" -> legs.remove(legs.length() - 1)
                "mode" -> legs.getJSONObject(0).remove("mode")
            }
            val incomplete = service(t).evaluateDay("trip", "day")
            check("B04-missing-$missing", incomplete.status == "incomplete" && !incomplete.complete && incomplete.completionSeconds == null && incomplete.marginSeconds == null)
        }
        for (state in listOf("pending", "failed", "cancelled", "changed")) {
            val t = fixture()
            t.getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("queryState", state)
            val incomplete = service(t).evaluateDay("trip", "day")
            check("B04-query-$state", !incomplete.complete && !incomplete.latest && incomplete.status == "incomplete" && incomplete.completionSeconds == null && incomplete.marginSeconds == null)
        }
        val changedCoordinates = fixture().apply { getJSONObject("locations").getJSONObject("stop").put("lnglat", JSONArray(listOf(116.8, 40.2))) }
        check("B04-current-coordinates-reject-old-estimate", service(changedCoordinates).evaluateDay("trip", "day").let { !it.latest && !it.complete && it.completionSeconds == null })
        val changedStart = fixture().apply { getJSONObject("locations").getJSONObject("start-place").put("lnglat", JSONArray(listOf(116.08, 39.05))) }
        check("UI-93-only-affected-route-gets-recovery", service(changedStart).evaluateDay("trip", "day").let {
            it.affectedLegs == listOf(AssessmentLeg(DayLegKey("start", "event"), "出发地", "活动")) &&
                !it.complete && it.completionSeconds == null && it.marginSeconds == null
        })
        val firstEstimate = fixture().apply {
            objects(getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONArray("legs")).forEach { it.remove("estimate") }
        }
        check("UI-93-first-estimate-remains-incomplete", service(firstEstimate).evaluateDay("trip", "day").let {
            !it.complete && it.affectedLegs.isEmpty() && it.completionSeconds == null && it.marginSeconds == null
        })
        for ((deadline, status) in listOf(565 to "overrun", 575 to "possible-overrun", 660 to "within-window")) {
            val t = fixture()
            t.getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONObject("end").put("minute", deadline)
            check("B04-result-$status", service(t).evaluateDay("trip", "day").let { it.complete && it.status == status })
        }
        val midnight = fixture()
        midnight.getJSONArray("days").getJSONObject(0).apply {
            getJSONObject("plan").getJSONObject("start").put("minute", 1430)
            getJSONObject("plan").getJSONObject("end").put("minute", 1510)
            getJSONArray("events").getJSONObject(0).put("fixedStart", 1450)
        }
        val nextDay = service(midnight).evaluateDay("trip", "day")
        check("B04-cross-midnight-wait", nextDay.complete && nextDay.completionSeconds == AssessmentRange(88200.0, 88800.0) && nextDay.summary.contains("次日"))
        val late = fixture()
        late.getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0).put("fixedStart", 545)
        val conflict = service(late).evaluateDay("trip", "day")
        check("B04-appointment-conflict-separate", conflict.complete && conflict.status == "within-window" && conflict.conflicts.single().lateSeconds == AssessmentRange(300.0, 300.0) &&
            conflict.summary.contains("终点可按时抵达") && !conflict.summary.contains("时间充足"))
        val multi = fixture()
        val second = JSONObject(multi.getJSONArray("days").getJSONObject(0).toString()).put("id", "day-two").put("title", "第二天")
        second.getJSONArray("events").getJSONObject(0).put("id", "event-two")
        second.getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("to", "event-two")
        second.getJSONObject("plan").getJSONArray("legs").getJSONObject(1).put("from", "event-two")
        second.getJSONObject("plan").put("travelDate", "2026-12-31")
        multi.getJSONArray("days").put(second)
        val aggregate = service(multi)
        check("B04-all-days-not-first-day", aggregate.evaluateDay("trip", null).availability == AssessmentAvailability.day_required && aggregate.evaluateTrip("trip").getJSONArray("days").length() == 2)
        check("UI-93-result-gets-date-from-requested-day", aggregate.evaluateDay("trip", "day-two").let {
            it.tripTitle == "合成评估输入" && it.dayNumber == 2 && it.calendarDate == LocalDate.of(2026, 12, 31) && it.complete
        })
        check("B04-cross-owner-and-deleted-id", aggregate.evaluateDay("other-trip", "day").availability == AssessmentAvailability.missing_trip &&
            aggregate.evaluateDay("trip", "other-day").availability == AssessmentAvailability.missing_day)
        return results
    }

    @JvmStatic fun run(context: Context): JSONArray {
        val directory = File(context.filesDir, "qa-warm-assessment").apply { mkdirs() }
        val results = pure(directory)
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val trip = fixture()
        trip.getJSONArray("days").put(day("第二天").put("id", "other-day"))
        val store = seeded(directory, trip)
        val service = DayPlanService(store)
        val actions = WorkspaceActions(store, PresentationStore(directory, AssetStore(directory)))
        val before = store.raw.value
        val initial = service.evaluateDay("trip", "day")
        check("B04-evaluation-no-store-write", store.raw.value == before && !store.file.exists())
        val visitSaved = actions.updateEvent("trip", "day", "event", obj("visit" to obj("min" to 30, "max" to 45)))
        val updated = service.evaluateDay("trip", "day")
        check("B04-current-store-stay-change-recomputes", visitSaved.accepted && updated.complete && updated.completionSeconds == AssessmentRange(35400.0, 36300.0) &&
            updated.completionSeconds != initial.completionSeconds)
        store.mutate { current -> current.getJSONArray("trips").getJSONObject(0).getJSONObject("locations").getJSONObject("stop")
            .put("lnglat", JSONArray(listOf(117.0, 40.0))); MutationStatus.applied }
        val rawChanged = store.raw.value
        val stale = service.evaluateDay("trip", "day")
        check("B04-current-store-coordinate-change-outdated", !stale.latest && stale.status == "incomplete" && stale.completionSeconds == null && stale.marginSeconds == null && store.raw.value == rawChanged)
        store.mutate { it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").remove(0); MutationStatus.applied }
        check("B04-deleted-day-not-another-day", service.evaluateDay("trip", "day").availability == AssessmentAvailability.missing_day)
        val twoStops = fixture().apply {
            val day = getJSONArray("days").getJSONObject(0)
            val locations = getJSONObject("locations")
            val second = JSONObject(locations.getJSONObject("stop").toString()).put("name", "第二站")
                .put("lnglat", JSONArray(listOf(116.15, 39.15)))
            locations.put("second", second)
            day.getJSONArray("events").put(obj("id" to "event-two", "title" to "第二站", "locationId" to "second",
                "visit" to obj("min" to 10, "max" to 20)))
            val legs = day.getJSONObject("plan").getJSONArray("legs")
            val middle = legs.getJSONObject(1).put("to", "event-two").put("toLocationId", "second")
            middle.getJSONObject("estimate").getJSONObject("query").put("to", second.getJSONArray("lnglat"))
            val last = JSONObject(middle.toString()).put("from", "event-two").put("to", "end")
                .put("fromLocationId", "second").put("toLocationId", "end-place")
            last.getJSONObject("estimate").getJSONObject("query").put("from", second.getJSONArray("lnglat"))
                .put("to", locations.getJSONObject("end-place").getJSONArray("lnglat"))
            legs.put(last)
        }
        val reorderStore = seeded(directory, twoStops)
        val reorderService = DayPlanService(reorderStore)
        val reorderActions = WorkspaceActions(reorderStore, PresentationStore(directory, AssetStore(directory)))
        val established = reorderService.evaluateDay("trip", "day").complete
        val moved = reorderActions.moveEvent("trip", "day", "event-two", "day", 0)
        val afterMove = reorderService.evaluateDay("trip", "day")
        check("UI-93-reorder-all-estimated-legs-keeps-recovery", established && moved.accepted && !afterMove.complete &&
            afterMove.completionSeconds == null && afterMove.marginSeconds == null &&
            afterMove.affectedLegs.map { it.key } == listOf(DayLegKey("start", "event-two"),
                DayLegKey("event-two", "event"), DayLegKey("event", "end")))
        return results
    }

    private fun seeded(directory: File, trip: JSONObject): WorkspaceStore {
        val key = UUID.randomUUID().toString()
        return WorkspaceStore(File(directory, "$key-workspace.json"), File(directory, "$key-restore.json")) {
            export(obj("trips" to JSONArray().put(trip), "activeTripId" to trip.getString("id")))
        }
    }

    internal fun fixture(): JSONObject {
        val locations = obj("start-place" to obj("name" to "出发地", "city" to "北京", "lnglat" to JSONArray(listOf(116.0, 39.0))),
            "stop" to obj("name" to "目的地", "city" to "北京", "lnglat" to JSONArray(listOf(116.1, 39.1))),
            "end-place" to obj("name" to "结束地", "city" to "北京", "lnglat" to JSONArray(listOf(116.2, 39.2))))
        fun leg(from: String, to: String, a: String, b: String) = obj("from" to from, "to" to to,
            "fromLocationId" to a, "toLocationId" to b, "mode" to "walking", "estimate" to obj("status" to "real", "seconds" to 600,
                "query" to obj("mode" to "walking", "from" to locations.getJSONObject(a).getJSONArray("lnglat"), "to" to locations.getJSONObject(b).getJSONArray("lnglat"),
                    "fromCity" to "北京", "toCity" to "北京")))
        return obj("id" to "trip", "title" to "合成评估输入", "city" to "北京", "locations" to locations, "unscheduled" to JSONArray(),
            "days" to JSONArray().put(obj("id" to "day", "title" to "第一天", "events" to JSONArray().put(obj("id" to "event", "title" to "活动", "locationId" to "stop",
                "visit" to obj("min" to 10, "max" to 20))), "plan" to obj("start" to obj("locationId" to "start-place", "minute" to 540),
                "end" to obj("locationId" to "end-place", "minute" to 660), "legs" to JSONArray().put(leg("start", "event", "start-place", "stop")).put(leg("event", "end", "stop", "end-place"))))))
    }

    @JvmStatic fun main(args: Array<String>) {
        val existing = if (args.contains("--existing")) JSONArray(File("android/qa/day-cases.json").readText()) else null
        val results = pure(File("output/android-warm-20261117/assessment"), existing)
        println(results)
        kotlin.check((0 until results.length()).all { results.getJSONObject(it).getBoolean("passed") })
    }
}

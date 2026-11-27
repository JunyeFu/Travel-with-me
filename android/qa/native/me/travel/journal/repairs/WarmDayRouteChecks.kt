package me.travel.journal.repairs

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import java.io.File
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.ui.dayroute.*
import org.json.JSONArray
import org.json.JSONObject

/** Synthetic formal v6 inputs; no supplier request, SDK or external Activity is used. */
object WarmDayRouteChecks {
    private fun fixture(viaCount: Int = 3, mode: String = "walking"): JSONObject {
        val trip = trip("当天路线合成输入", "北京").put("id", "route-trip")
        trip.put("locations", obj(
            "hotel" to obj("name" to "起点酒店 + 中文", "resolved" to true, "lnglat" to JSONArray(listOf(116.0, 39.0))),
            "place" to obj("name" to "重复活动地点", "resolved" to true, "lnglat" to JSONArray(listOf(116.1, 39.1))),
            "park" to obj("name" to "公园南门", "resolved" to true, "lnglat" to JSONArray(listOf(116.3, 39.3))),
            "finish" to obj("name" to "真实终点", "resolved" to true, "lnglat" to JSONArray(listOf(116.2, 39.2)))))
        val day = day("第二天").put("id", "route-day")
        val activities = listOf("first", "again", "last", "fourth", "fifth").take(viaCount)
        day.put("events", JSONArray(activities.mapIndexed { index, id ->
            obj("id" to id, "title" to "活动$id", "note" to "", "locationId" to if (index % 2 == 0) "place" else "park")
        }))
        val nodes = listOf("start") + activities + "end"
        day.put("plan", obj("start" to obj("locationId" to "hotel"), "end" to obj("locationId" to "finish"),
            "legs" to JSONArray(nodes.zipWithNext().map { (a, b) -> obj("from" to a, "to" to b, "mode" to mode) })))
        trip.put("days", JSONArray().put(day))
        return trip
    }
    private fun raw(trip: JSONObject) = export(obj("trips" to JSONArray().put(trip), "activeTripId" to trip.getString("id")))
    private fun day(trip: JSONObject) = trip.getJSONArray("days").getJSONObject(0)
    private fun service(trip: JSONObject, directory: File): DayRouteActions = DayRouteActions(
        WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { raw(trip) })
    private fun prepare(trip: JSONObject, directory: File, old: DayRoutePreview? = null, driving: Boolean = false) =
        service(trip, directory).prepareDayRoute("route-trip", "route-day", old, driving)!!

    @JvmStatic fun pure(directory: File): JSONArray {
        val results = JSONArray()
        fun check(id: String, value: Boolean) { results.put(obj("id" to "N02-$id", "passed" to value)) }
        val trip = fixture()
        val preview = prepare(trip, directory)
        val unverified = preview.prepared as PreparedNavigation.Unsupported
        val candidate = unverified.testCandidate!!
        check("actual-endpoints-all-activities-and-repeats", preview.input.orderedStops.map { it.stopId } == listOf("start", "first", "again", "last", "end") &&
            unverified.input == preview.formalInput &&
            preview.input.orderedStops.map { it.locationId } == listOf("hotel", "place", "park", "place", "finish") &&
            unverified.reason == NavigationLimitation.ViaPointsNotVerified && candidate.parameters["vian"] == "3" &&
            candidate.parameters["vianames"] == "重复活动地点|公园南门|重复活动地点")
        check("unverified-via-wording-not-unsupported-claim", "尚未验证" in dayRouteStatus(preview) && "不支持" !in dayRouteStatus(preview))
        val observedModes = mapOf("driving" to "0", "transit" to "1", "walking" to "2", "riding" to "3")
        val verified = observedModes.keys.associateWith { setOf(0, 2) }.toMutableMap().apply { put("driving", setOf(0, 2, 4)) }
        check("exact-device-verified-mode-and-count-matrix", observedModes.all { (mode, code) ->
            (0..5).all { count ->
                val route = prepare(fixture(count, mode), directory)
                when (val state = route.prepared) {
                    is PreparedNavigation.Ready -> count in verified.getValue(mode) && state.request.input == route.formalInput &&
                        state.request.parameters["t"] == code && state.request.parameters["vian"] == count.takeIf { it > 0 }?.toString()
                    is PreparedNavigation.Unsupported -> count !in verified.getValue(mode) &&
                        state.reason == NavigationLimitation.ViaPointsNotVerified && state.input == route.formalInput
                    else -> false
                }
            }
        })
        val four = prepare(fixture(4, "driving"), directory).prepared as PreparedNavigation.Ready
        val params = four.request.parameters
        check("ready-chinese-names-and-matching-coordinates-in-order",
            params["sname"] == "起点酒店 + 中文" && params["slon"] == "116.0" && params["slat"] == "39.0" &&
                params["dname"] == "真实终点" && params["dlon"] == "116.2" && params["dlat"] == "39.2" &&
                params["vianames"] == "重复活动地点|公园南门|重复活动地点|公园南门" &&
                params["vialons"] == "116.1|116.3|116.1|116.3" && params["vialats"] == "39.1|39.3|39.1|39.3")
        val hotel = fixture(2)
        hotel.getJSONObject("locations").getJSONObject("hotel").put("resolved", false)
        check("bare-default-hotel-blocks-old-route", (prepare(hotel, directory).prepared as PreparedNavigation.NeedsCoordinates).stops.single().stopId == "start")
        val noEnd = JSONObject(trip.toString())
        day(noEnd).getJSONObject("plan").getJSONObject("end").remove("locationId")
        check("missing-end-never-dropped", (prepare(noEnd, directory).prepared as PreparedNavigation.NeedsCoordinates).stops.single().stopId == "end" &&
            prepare(noEnd, directory).input.orderedStops.size == 5)
        val noMode = fixture(0)
        day(noMode).getJSONObject("plan").put("legs", JSONArray())
        check("missing-mode-not-filled-from-default", (prepare(noMode, directory).prepared as PreparedNavigation.Unsupported).reason == NavigationLimitation.MissingLegModes)
        val wrongLeg = fixture(0)
        day(wrongLeg).getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("from", "stale-event")
        check("mismatched-adjacency-not-reused", (prepare(wrongLeg, directory).prepared as PreparedNavigation.Unsupported).reason == NavigationLimitation.MissingLegModes)
        val mixed = fixture(2)
        day(mixed).getJSONObject("plan").getJSONArray("legs").getJSONObject(1).put("mode", "driving")
        val mixedPreview = prepare(mixed, directory, driving = true)
        check("mixed-plan-preserved-for-station-flow", (mixedPreview.prepared as PreparedNavigation.Unsupported).reason == NavigationLimitation.MixedModes &&
            mixedPreview.formalInput == mixedPreview.input && mixedPreview.input.orderedStops.map { it.stopId } == listOf("start", "first", "again", "end"))
        val pair = fixture(0)
        val pairPreview = prepare(pair, directory)
        check("navigation-independent-of-assessment", pairPreview.prepared is PreparedNavigation.Ready && !day(pair).getJSONObject("plan").getJSONObject("start").has("minute"))
        val before = pair.toString()
        val driving = prepare(pair, directory, driving = true)
        check("driving-only-this-request", driving.formalInput.legs.single().mode == "walking" && driving.input.legs.single().mode == "driving" &&
            (driving.prepared as PreparedNavigation.Ready).request.parameters["t"] == "0" && pair.toString() == before)
        val explicitMissing = prepare(noMode, directory, driving = true)
        check("explicit-driving-keeps-formal-mode-missing", explicitMissing.formalInput.legs.isEmpty() && explicitMissing.input.legs.single().mode == "driving" &&
            explicitMissing.prepared is PreparedNavigation.Ready)
        check("driving-does-not-open-unverified-via", (prepare(trip, directory, driving = true).prepared as PreparedNavigation.Unsupported).reason == NavigationLimitation.ViaPointsNotVerified)
        val endpoint = JSONObject(pair.toString())
        day(endpoint).getJSONObject("plan").getJSONObject("end").put("locationId", "hotel")
        val coordinate = JSONObject(pair.toString())
        coordinate.getJSONObject("locations").getJSONObject("hotel").put("lnglat", JSONArray(listOf(117.0, 40.0)))
        val mode = JSONObject(pair.toString())
        day(mode).getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("mode", "riding")
        check("endpoint-coordinate-mode-expire-preview", listOf(endpoint, coordinate, mode).all { prepare(it, directory, pairPreview).prepared is PreparedNavigation.Stale })
        val reordered = JSONObject(trip.toString())
        val activities = day(reordered).getJSONArray("events")
        day(reordered).put("events", JSONArray().put(activities.getJSONObject(1)).put(activities.getJSONObject(0)).put(activities.getJSONObject(2)))
        check("repeated-place-order-still-expires-preview", prepare(reordered, directory, preview).prepared is PreparedNavigation.Stale)
        val display = JSONObject(pair.toString())
        display.put("title", "新行程名称")
        display.getJSONObject("locations").getJSONObject("finish").put("name", "改名后的终点")
        day(display).getJSONObject("plan").getJSONObject("end").put("minute", 1200)
        day(display).getJSONObject("plan").getJSONObject("start").put("minute", 600)
        val freshNames = prepare(display, directory, pairPreview)
        check("name-time-window-do-not-expire-navigation", freshNames.prepared is PreparedNavigation.Ready &&
            freshNames.prepared.request.parameters["dname"] == "改名后的终点")
        val otherDay = JSONObject(pair.toString())
        otherDay.getJSONArray("days").put(JSONObject(day(otherDay).toString()).put("id", "another-day"))
        val otherService = service(otherDay, directory)
        val firstDay = otherService.prepareDayRoute("route-trip", "route-day")!!
        val secondDay = otherService.prepareDayRoute("route-trip", "another-day", pairPreview)!!
        check("same-title-days-keep-their-own-ordinal-in-both-states", firstDay.dayTitle == secondDay.dayTitle &&
            firstDay.dayNumber == 1 && firstDay.prepared is PreparedNavigation.Ready &&
            secondDay.dayNumber == 2 && secondDay.prepared is PreparedNavigation.Stale)
        check("concrete-day-and-preview-owner-required", otherService.prepareDayRoute("route-trip", null) == null &&
            otherService.prepareDayRoute("route-trip", "missing") == null && otherService.prepareDayRoute("other-trip", "route-day") == null &&
            otherService.prepareDayRoute("route-trip", "another-day", pairPreview)!!.prepared is PreparedNavigation.Stale)
        return results
    }

    @JvmStatic fun run(context: Context): JSONArray {
        val root = File(context.filesDir, "qa-day-route-${uid()}").apply { mkdirs() }
        val results = pure(File(root, "seed"))
        fun check(id: String, value: Boolean) { results.put(obj("id" to "N02-$id", "passed" to value, "observed" to "isolated native IO / intercepted Intent; no external AMap")) }
        val trip = fixture(2)
        trip.getJSONArray("days").put(day(fixture(0)).put("id", "other-day"))
        val store = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { raw(trip) }
        val currentService = DayRouteActions(store)
        var launches = 0
        var intent: Intent? = null
        val receiver = object : ContextWrapper(context) {
            override fun startActivity(value: Intent) { launches++; intent = value }
        }
        val initial = currentService.prepareDayRoute("route-trip", "route-day")!!
        check("ready-launch-fixed-package-and-current-facts", launchDayRoute(receiver, currentService, initial) == DayRouteLaunch.Launched && launches == 1 &&
            intent!!.action == Intent.ACTION_VIEW && intent!!.`package` == "com.autonavi.minimap" && intent!!.dataString == (initial.prepared as PreparedNavigation.Ready).request.uri)
        val saved = store.mutate { core ->
            core.getJSONArray("trips").getJSONObject(0).getJSONObject("locations").getJSONObject("finish").put("lnglat", JSONArray(listOf(118.0, 40.0)))
            MutationStatus.applied
        }
        check("launch-rechecks-after-actual-coordinate-commit", saved.accepted && launchDayRoute(receiver, currentService, initial) == DayRouteLaunch.NotReady && launches == 1)
        val refreshed = currentService.prepareDayRoute("route-trip", "route-day")!!
        check("refresh-uses-committed-coordinate", launchDayRoute(receiver, currentService, refreshed) == DayRouteLaunch.Launched && launches == 2 &&
            intent!!.dataString!!.contains("dlon=118.0"))
        val viaService = service(fixture(), File(root, "via"))
        check("test-candidate-is-not-a-production-launch", launchDayRoute(receiver, viaService, viaService.prepareDayRoute("route-trip", "route-day")!!) == DayRouteLaunch.NotReady && launches == 2)
        val hotel = fixture(2)
        hotel.getJSONObject("locations").getJSONObject("hotel").put("resolved", false)
        val missingService = service(hotel, File(root, "missing-hotel"))
        check("unverified-hotel-blocks-otherwise-ready-multistop-launch",
            launchDayRoute(receiver, missingService, missingService.prepareDayRoute("route-trip", "route-day")!!) == DayRouteLaunch.NotReady && launches == 2)
        val absent = object : ContextWrapper(context) {
            override fun startActivity(value: Intent) { throw ActivityNotFoundException("synthetic receiver absent") }
        }
        check("missing-app-returned-for-real-recovery-callback", launchDayRoute(absent, currentService, refreshed) == DayRouteLaunch.AppUnavailable)
        val removed = store.mutate { core ->
            val trip = core.getJSONArray("trips").getJSONObject(0)
            trip.put("days", JSONArray().put(trip.getJSONArray("days").getJSONObject(1)))
            MutationStatus.applied
        }
        check("deleted-day-no-launch-or-other-day-fallback", removed.accepted &&
            store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getString("id") == "other-day" &&
            currentService.prepareDayRoute("route-trip", "route-day") == null &&
            launchDayRoute(receiver, currentService, refreshed) == DayRouteLaunch.NotReady && launches == 2)
        return results
    }

    @JvmStatic fun main(args: Array<String>) {
        val results = pure(File("output/android-warm-20261117/dayroute/seed"))
        println(results)
        check((0 until results.length()).all { results.getJSONObject(it).getBoolean("passed") })
    }
}

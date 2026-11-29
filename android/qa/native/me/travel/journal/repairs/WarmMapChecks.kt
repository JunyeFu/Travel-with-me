package me.travel.journal.repairs

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.PreparedNavigation
import me.travel.journal.services.AmapResult
import me.travel.journal.services.AmapRoadFacts
import me.travel.journal.services.AmapRoadInput
import org.osmdroid.util.GeoPoint
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.DetailOrigin
import me.travel.journal.ui.map.*
import org.json.JSONArray
import org.json.JSONObject

/** Runs without Android or a real SDK initialization callback. */
object MapSdkGateChecks {
    @JvmStatic fun run(): Map<String, Boolean> {
        val result = linkedMapOf<String, Boolean>()
        val agreed = AmapPrivacyConsent(true, true, true)
        var key: String? = null
        var initialized = 0
        val session = AmapSdkSession { key }
        result["N01-sdk-no-key"] = session.prepare(agreed, 0) { initialized++ } == AmapSdkState.NotConfigured && initialized == 0
        key = "synthetic-one"
        result["N01-sdk-real-consent-required"] = listOf(AmapPrivacyConsent(false, true, true), AmapPrivacyConsent(true, false, true),
            AmapPrivacyConsent(true, true, false)).all { session.prepare(it, 1) { initialized++ } == AmapSdkState.PrivacyRequired } && initialized == 0
        result["N01-sdk-initializes-once"] = session.prepare(agreed, 1) { initialized++ } == AmapSdkState.Initialized &&
            session.prepare(agreed, 1) { initialized++ } == AmapSdkState.Initialized && initialized == 1
        result["N01-sdk-same-value-revision-stops-old"] = session.prepare(agreed, 2) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1
        result["N01-sdk-legacy-call-cannot-reset-gate"] = session.prepare(agreed) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1
        val cleared = AmapSdkSession { key }
        cleared.prepare(agreed, 2) { }
        key = null
        val absent = cleared.prepare(agreed, 3) { initialized++ } == AmapSdkState.NotConfigured
        key = "synthetic-one"
        result["N01-sdk-clear-and-readd-requires-restart"] = absent && cleared.prepare(agreed, 4) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1
        val replaced = AmapSdkSession { key }
        replaced.prepare(agreed, 4) { }
        key = "synthetic-two"
        result["N01-sdk-different-value-requires-restart"] = replaced.prepare(agreed, 5) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1
        result["N01-sdk-unreadable-key-stops"] = AmapSdkSession { throw IOException("synthetic read failure") }
            .prepare(agreed, 0) { initialized++ } == AmapSdkState.RequiresConfiguration && initialized == 1
        return result
    }
    @JvmStatic fun main(args: Array<String>) {
        val result = run()
        result.forEach { (id, passed) -> println("$id: $passed") }
        check(result.values.all { it })
        println("${result.size}/${result.size} SDK gate checks passed; no SDK, device or external app initialized")
    }
}

/** Isolated workspace/preferences/vault and simulated launch boundary; never invokes AMap SDK/network/app. */
object WarmMapChecks {
    private fun event(id: String, locationId: String) = obj("id" to id, "title" to "活动 $id", "note" to "",
        "locationId" to locationId, "visit" to obj("min" to 15, "max" to 15, "source" to "user"))

    private fun fixture(): JSONObject {
        val trip = trip("原生地图检查", "测试市").put("id", "map-trip")
        val zero = obj("name" to "零经纬度核实点", "city" to "测试市", "addr" to "地址甲", "resolved" to true, "lnglat" to JSONArray(listOf(0, 0)))
        val shared = obj("name" to "重复地点", "city" to "测试市", "resolved" to true, "lnglat" to JSONArray(listOf(1, 1)))
        val bare = obj("name" to "未经核实数组", "lnglat" to JSONArray(listOf(2, 2)))
        trip.put("locations", obj("zero" to zero, "shared" to shared, "bare" to bare, "missing" to obj("name" to "待补全")))
        val first = day("第一天").put("id", "map-day-a").put("events", JSONArray().put(event("a", "zero")).put(event("b", "shared")))
        val nodes = listOf("start" to "zero", "a" to "zero", "b" to "shared", "end" to "shared")
        val locations = trip.getJSONObject("locations")
        val legs = nodes.zipWithNext().map { (from, to) ->
            val a = locations.getJSONObject(from.second).getJSONArray("lnglat")
            val b = locations.getJSONObject(to.second).getJSONArray("lnglat")
            val paths = if (a.toString() == b.toString()) JSONArray() else JSONArray().put(JSONArray().put(a).put(b))
            obj("from" to from.first, "to" to to.first, "fromLocationId" to from.second, "toLocationId" to to.second, "mode" to "walking",
                "estimate" to obj("status" to "real", "seconds" to 60, "distance" to 100, "paths" to paths,
                    "query" to obj("from" to a, "to" to b, "mode" to "walking", "fromCity" to "测试市", "toCity" to "测试市", "transitPreference" to "")))
        }
        first.put("plan", obj("start" to obj("locationId" to "zero", "minute" to 540), "end" to obj("locationId" to "shared", "minute" to 1080), "legs" to JSONArray(legs)))
        val second = day("第二天").put("id", "map-day-b").put("events", JSONArray().put(event("c", "shared")).put(event("d", "bare")))
        trip.put("days", JSONArray().put(first).put(second)).put("unscheduled", JSONArray().put(event("u", "missing")))
        return trip
    }

    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: String = "isolated native map facts; no LIVE SDK/app") {
            results.put(obj("id" to "N01-$id", "passed" to passed, "observed" to observed))
        }
        MapSdkGateChecks.run().forEach { (id, passed) -> results.put(obj("id" to id, "passed" to passed, "observed" to "synthetic initialization callback only")) }
        val root = File(context.filesDir, "qa-map-${uid()}").apply { mkdirs() }
        val trip = fixture()
        val firstSelection = MapSelection("map-trip", "map-day-a", "a")
        val fiveDayTrip = JSONObject(trip.toString())
        val fiveDays = fiveDayTrip.getJSONArray("days")
        listOf("活动 c", "活动 c", "没有活动的一天").forEachIndexed { index, title ->
            fiveDays.put(day(title).put("id", "map-day-${index + 3}"))
        }
        val fifth = mapSnapshot(fiveDayTrip, MapSelection("map-trip", "map-day-5"))!!
        val unscheduled = mapSnapshot(fiveDayTrip, MapSelection("map-trip", ""))!!
        record("date-filter-uses-ordinals-with-real-day-ids", fifth.days.map { it.id to it.label } == listOf(
            "map-day-a" to "Day 1", "map-day-b" to "Day 2", "map-day-3" to "Day 3", "map-day-4" to "Day 4", "map-day-5" to "Day 5") &&
            fifth.selection.dayId == "map-day-5" && fifth.places.isEmpty() &&
            unscheduled.hasUnscheduled && unscheduled.places.single().ref.eventId == "u")
        val day = mapSnapshot(trip, firstSelection)!!
        val all = mapSnapshot(trip, firstSelection.copy(dayId = null))!!
        record("current-day-marker-ids", day.content.markers.map { it.eventId } == listOf("a", "b") && day.content.selectedEventId == "a" && day.selected?.ref == ActivityRef("map-trip", "map-day-a", "a", DetailOrigin.M02))
        record("aggregate-preserves-repeated-place-activities", all.content.markers.map { it.eventId } == listOf("a", "b", "c") && all.places.map { it.ref.eventId } == listOf("a", "b", "c", "d", "u"))
        record("unverified-coordinate-not-promoted", all.places.find { it.ref.eventId == "d" }?.coordinate == null && day.content.markers.first().coordinate.lng == 0.0)
        record("missing-coordinate-still-selectable", mapSnapshot(trip, MapSelection("map-trip", null, "u"))?.selected?.ref?.eventId == "u")
        record("selection-next-and-date-identity", day.next?.ref?.eventId == "b" && mapSnapshot(trip, firstSelection.copy(dayId = "map-day-b", eventId = "c"))?.selected?.ref?.dayId == "map-day-b")
        record("deleted-selection-never-switches-target", mapSnapshot(trip, firstSelection.copy(eventId = "deleted"))?.selected == null && mapSnapshot(trip, firstSelection.copy(dayId = "deleted")) == null)
        record("real-current-road-drawn", day.content.paths.singleOrNull()?.let { !it.schematic && it.points.map { point -> point.lng } == listOf(0.0, 1.0) } == true)
        record("aggregate-shows-markers-without-route-lines", all.content.paths.isEmpty())
        record("current-plan-times-shown", day.selected!!.time == "预计到达 09:01 · 离开 09:16")
        val stale = JSONObject(trip.toString())
        stale.getJSONObject("locations").getJSONObject("shared").put("lnglat", JSONArray(listOf(3, 3)))
        record("changed-endpoint-replaces-old-road-with-schematic", mapSnapshot(stale, firstSelection)!!.content.paths.singleOrNull()?.let {
            it.schematic && it.points.map { point -> point.lng } == listOf(0.0, 3.0)
        } == true)
        val cancelled = JSONObject(trip.toString())
        cancelled.getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONArray("legs").getJSONObject(1).put("queryState", "cancelled")
        record("cancelled-road-replaced-with-schematic", mapSnapshot(cancelled, firstSelection)!!.content.paths.singleOrNull()?.schematic == true)

        val unplanned = JSONObject(trip.toString())
        val ordinaryDay = unplanned.getJSONArray("days").getJSONObject(0)
        ordinaryDay.remove("plan")
        val ordinaryEvent = ordinaryDay.getJSONArray("events").getJSONObject(0)
        val fallback = mapSnapshot(unplanned, firstSelection)!!.content.paths.single()
        val input = requireNotNull(fallback.preview).input
        record("ordinary-day-requests-only-current-adjacency", fallback.schematic && input.mode.isEmpty() &&
            input.from == fallback.points.first() && input.to == fallback.points.last())
        record("saved-road-does-not-request-preview", day.content.paths.all { it.preview == null })
        record("all-days-does-not-request-previews", mapSnapshot(unplanned, firstSelection.copy(dayId = null))!!
            .content.paths.all { it.preview == null })
        val duplicateDay = JSONObject(ordinaryDay.toString()).put("id", "same-coordinates")
        unplanned.getJSONArray("days").put(duplicateDay)
        val sameInputs = mapSnapshot(unplanned, firstSelection.copy(dayId = "same-coordinates"))!!.content.paths.single().preview
        record("same-coordinates-on-another-day-are-a-new-segment", sameInputs?.input == input && sameInputs != fallback.preview)
        val geometry = listOf(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.2, 0.6), GeoPoint(1.0, 1.0)))
        suspend fun resolve(candidates: Map<String, Road>, preview: AmapRoadInput = input): Pair<List<String>, Boolean> {
            val calls = mutableListOf<String>()
            val paths = queryMapPreview(preview) { request ->
                calls += request.mode
                candidates[request.mode]?.let { AmapResult.Ready(AmapRoadFacts(request, it)) }
                    ?: AmapResult.Failed("fixture unavailable")
            }
            return calls to (paths.singleOrNull()?.size == 3)
        }
        record("web-walking-under-half-hour", resolve(mapOf("walking" to Road(1780, 1800, geometry))) ==
            (listOf("walking") to true))
        ordinaryEvent.put("routeToNext", obj("mode" to "riding", "manual" to true))
        val manual = requireNotNull(mapSnapshot(unplanned, firstSelection)!!.content.paths.single().preview).input
        record("web-manual-mode-and-real-bend", resolve(mapOf("riding" to Road(600, 2300, geometry)), manual) ==
            (listOf("riding") to true))
        ordinaryEvent.put("routeToNext", obj("mode" to "walking", "label" to "步行"))
        record("legacy-labelled-mode-is-explicit", mapSnapshot(unplanned, firstSelection)!!
            .content.paths.single().preview?.input?.mode == "walking")
        val drivingGeometry = listOf(listOf(GeoPoint(0.0, 0.0), GeoPoint(1.0, 1.0)))
        record("web-transit-vs-driving-selection", resolve(mapOf("transit" to Road(1400, 3200, geometry, 2),
            "driving" to Road(1200, 3200, drivingGeometry))) == (listOf("walking", "transit", "driving") to true) &&
            resolve(mapOf("transit" to Road(1400, 3200, geometry, 3),
                "driving" to Road(1200, 3200, drivingGeometry))) == (listOf("walking", "transit", "driving") to false))
        record("unavailable-preview-keeps-existing-dashed-path", resolve(emptyMap()) ==
            (listOf("walking", "transit", "driving") to false))

        val file = File(root, "workspace.json")
        writeAtomic(file, export(obj("activeTripId" to "map-trip", "trips" to JSONArray().put(trip))))
        val store = WorkspaceStore(file, File(root, "restore.json")) { error("must read saved fixture") }
        val job = SupervisorJob()
        val scope = CoroutineScope(Dispatchers.IO + job)
        try {
            val preferenceFile = File(root, "display.preferences_pb")
            val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = scope) { preferenceFile })
            val actions = NavigationActions(store, preferences)
            record("default-driving-before-explicit-choice", preferences.navigationMode.first() == "driving")
            check(preferences.setNavigationMode("walking").accepted)
            val target = day.selected!!.ref
            val single = actions.prepareNavigation(target, "M02")!!
            val request = (single.prepared as PreparedNavigation.Ready).request
            record("single-latest-id-coordinate-and-default", single.target == target && single.sourceRoute == "M02" && request.parameters["dlon"] == "0.0" &&
                request.parameters["dlat"] == "0.0" && request.parameters["t"] == "2" && request.packageName == "com.autonavi.minimap")
            record("needs-coordinate-keeps-original-id", actions.prepareNavigation(ActivityRef("map-trip", "map-day-b", "d", DetailOrigin.M02), "D_SHOW")?.let {
                it.prepared is PreparedNavigation.NeedsCoordinates && it.target.eventId == "d" && it.sourceRoute == "D_SHOW"
            } == true)
            var launched: Intent? = null
            val capturing = object : ContextWrapper(context) { override fun startActivity(intent: Intent) { launched = intent } }
            record("launch-fixed-package-only-ready", launchSingleNavigation(capturing, single) == SingleNavigationLaunch.Launched &&
                launched?.action == Intent.ACTION_VIEW && launched?.`package` == "com.autonavi.minimap" && launched?.dataString == request.uri)
            val missing = object : ContextWrapper(context) { override fun startActivity(intent: Intent) { throw ActivityNotFoundException("simulated missing app") } }
            record("activity-not-found-recovery-boundary", launchSingleNavigation(missing, single) == SingleNavigationLaunch.AppUnavailable, "simulated ActivityNotFoundException; real uninstalled UI still pending")
            launched = null
            val needs = actions.prepareNavigation(ActivityRef("map-trip", "map-day-b", "d", DetailOrigin.M02), "M02")!!
            record("non-ready-never-launched", launchSingleNavigation(capturing, needs) == SingleNavigationLaunch.NotReady && launched == null)
            val denied = object : ContextWrapper(context) { override fun startActivity(intent: Intent) { throw SecurityException("simulated denied operation") } }
            var securityPropagated = false
            try { launchSingleNavigation(denied, single) } catch (_: SecurityException) { securityPropagated = true }
            record("unrelated-launch-error-not-hidden", securityPropagated)
            record("single-launch-keeps-default", preferences.navigationMode.first() == "walking")
            check(preferences.setNavigationMode("riding").accepted)
            val riding = actions.prepareNavigation(target, "M02")!!.prepared as PreparedNavigation.Ready
            record("explicit-riding-applies-to-next-request", riding.request.parameters["t"] == "3" && riding.request.parameters["rideType"] == "bike")
            check(preferences.setNavigationMode("walking").accepted)
            val blocker = File(root, "blocked-preferences").apply { writeText("not a directory") }
            val failing = PreferencesStore(PreferenceDataStoreFactory.create(scope = scope) { File(blocker, "display.preferences_pb") })
            val before = failing.navigationMode.first()
            record("preference-save-failure-keeps-official", !failing.setNavigationMode("walking").accepted && failing.navigationMode.first() == before)

            val started = CompletableDeferred<Unit>()
            val delayed = object : DataStore<Preferences> {
                override val data: Flow<Preferences> = flow { started.complete(Unit); awaitCancellation() }
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences = error("no write expected")
            }
            val waiting = async { NavigationActions(store, PreferencesStore(delayed)).prepareNavigation(target, "M02") }
            withTimeout(5_000) { started.await() }
            waiting.cancelAndJoin()
            record("cancelled-preparation-does-not-continue", waiting.isCancelled)

            val vault = CredentialStore(File(root, "vault").apply { mkdirs() })
            check(vault.writeCredential(Provider.AMapSdk, "synthetic-map-key").accepted)
            val initial = vault.revisions.value.getValue(Provider.AMapSdk)
            val sdk = AmapSdkSession { vault.withCredential(Provider.AMapSdk) { it } }
            val consent = AmapPrivacyConsent(true, true, true)
            sdk.prepare(consent, initial) { }
            check(vault.writeCredential(Provider.DeepSeek, "synthetic-other-key").accepted)
            record("real-vault-unrelated-revision-ignored", vault.revisions.value.getValue(Provider.AMapSdk) == initial && sdk.prepare(consent, initial) { } == AmapSdkState.Initialized)
            check(vault.writeCredential(Provider.AMapSdk, "synthetic-map-key").accepted)
            record("real-vault-same-value-revision-gated", sdk.prepare(consent, vault.revisions.value.getValue(Provider.AMapSdk)) { error("must not reinitialize") } == AmapSdkState.RestartRequired)
            val revision = vault.revisions.value.getValue(Provider.AMapSdk)
            val vaultFile = File(root, "vault/credentials.json")
            val vaultBefore = vaultFile.readBytes()
            val writeBlocker = File(vaultFile.path + ".new").apply {
                check(mkdirs())
                // openRead discards an empty .new entry before the write. Keep this fault present.
                File(this, "keep-nonempty").writeText("isolated write blocker")
            }
            try {
                val failedWrite = vault.writeCredential(Provider.AMapSdk, "synthetic-blocked")
                record("failed-vault-write-does-not-advance", failedWrite.status == MutationStatus.save_failed &&
                    vault.revisions.value.getValue(Provider.AMapSdk) == revision && vaultFile.readBytes().contentEquals(vaultBefore) &&
                    vault.withCredential(Provider.AMapSdk) { it == "synthetic-map-key" } == true,
                    "non-empty atomic .new fault; checks write status, revision and original synthetic vault")
            } finally { check(writeBlocker.renameTo(File(writeBlocker.parentFile, "vault-write-blocker"))) }

            store.mutate { core -> core.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0)
                .put("events", JSONArray().put(event("b", "shared"))); MutationStatus.applied }
            record("deleted-event-cannot-launch-another", actions.prepareNavigation(target, "M02") == null)
            val handoff = File(context.filesDir, "qa-map-handoff").apply { mkdirs() }
            writeAtomic(File(handoff, "resume.json"), obj("root" to root.name, "tripId" to "map-trip", "dayId" to "map-day-a", "eventId" to "b").toString())
        } finally { job.cancelAndJoin() }
        results
    }

    @JvmStatic fun reopen(context: Context): JSONArray = runBlocking {
        val saved = JSONObject(File(context.filesDir, "qa-map-handoff/resume.json").readText())
        val root = File(context.filesDir, saved.getString("root"))
        val store = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { error("must read previous process data") }
        val job = SupervisorJob()
        try {
            val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(root, "display.preferences_pb") })
            val actions = NavigationActions(store, preferences)
            val target = ActivityRef(saved.getString("tripId"), saved.getString("dayId"), saved.getString("eventId"), DetailOrigin.M02)
            val request = actions.prepareNavigation(target, "M02")
            JSONArray().put(obj("id" to "N01-process-reopen-default", "passed" to (preferences.navigationMode.first() == "walking")))
                .put(obj("id" to "N01-process-reopen-selection", "passed" to (actions.map(MapSelection(target.tripId, target.dayId, target.eventId))?.selected?.ref == target &&
                    (request?.prepared as? PreparedNavigation.Ready)?.request?.parameters?.get("t") == "2")))
        } finally { job.cancelAndJoin() }
    }
}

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
import me.travel.journal.ui.dayjourney.*
import org.json.JSONArray
import org.json.JSONObject

/** These exact production model/rule checks also run on Android. No file, SDK or Activity is used here. */
object DayJourneyRuleChecks {
    private fun input() = NavigationInput(listOf(
        NavigationStop("start", "origin", "出发点", Gcj02Coordinate(0.0, 0.0)),
        NavigationStop("one", "shared", "第一次到访", Gcj02Coordinate(1.0, 1.0)),
        NavigationStop("again", "shared", "再次到访", Gcj02Coordinate(1.0, 1.0)),
        NavigationStop("end", "finish", "终点", Gcj02Coordinate(2.0, 2.0))),
        listOf(NavigationLeg("walking"), NavigationLeg("driving"), NavigationLeg("riding")))

    @JvmStatic fun run(): Map<String, Boolean> {
        val results = linkedMapOf<String, Boolean>()
        val original = DayJourney("synthetic-queue", "trip", "day", input())
        results["N03-origin-and-repeated-nodes-kept"] = original.input.orderedStops.map { it.stopId } == listOf("start", "one", "again", "end") && original.total == 3
        results["N03-first-target-and-real-leg"] = original.currentStop?.stopId == "one" && original.currentLeg?.mode == "walking"
        val second = original.advance("one", JourneyStopOutcome.Visited)!!
        results["N03-confirm-only-one-leg"] = second.currentStop?.stopId == "again" && second.currentLeg?.mode == "driving" && second.outcomes == listOf(JourneyStopOutcome.Visited)
        results["N03-repeated-old-confirm-rejected"] = second.advance("one", JourneyStopOutcome.Visited) == null && second.outcomes.size == 1
        val last = second.advance("again", JourneyStopOutcome.Skipped)!!
        results["N03-skip-preserves-distinct-outcome"] = last.currentStop?.stopId == "end" && last.currentLeg?.mode == "riding" && last.outcomes.last() == JourneyStopOutcome.Skipped
        val completed = last.advance("end", JourneyStopOutcome.Visited)!!
        results["N03-last-confirm-completes-without-overflow"] = completed.status == JourneyStatus.Completed && completed.currentStop == null && completed.currentLeg == null && completed.outcomes.size == 3 && completed.advance("end", JourneyStopOutcome.Visited) == null
        results["N03-ended-queue-does-not-advance"] = second.copy(status = JourneyStatus.Ended).advance("again", JourneyStopOutcome.Visited) == null
        val renamed = original.input.copy(orderedStops = original.input.orderedStops.map { it.copy(name = "新名称 ${it.stopId}") })
        results["N03-name-only-does-not-expire-input"] = original.matchesPlan(renamed)
        val reordered = original.input.copy(orderedStops = listOf(original.input.orderedStops[0], original.input.orderedStops[2], original.input.orderedStops[1], original.input.orderedStops[3]))
        results["N03-repeat-location-reorder-expires-input"] = !original.matchesPlan(reordered)
        val changedCoordinate = original.input.copy(orderedStops = original.input.orderedStops.map { if (it.stopId == "end") it.copy(coordinate = Gcj02Coordinate(3.0, 3.0)) else it })
        val changedMode = original.input.copy(legs = original.input.legs.toMutableList().also { it[1] = NavigationLeg("walking") })
        val changedPreference = original.input.copy(legs = original.input.legs.toMutableList().also { it[1] = NavigationLeg("transit", "subway") })
        results["N03-coordinate-mode-preference-expire-input"] = listOf(changedCoordinate, changedMode, changedPreference).all { !original.matchesPlan(it) }
        return results
    }
    @JvmStatic fun main(args: Array<String>) {
        val results = run()
        results.forEach { (id, passed) -> println("$id: $passed") }
        check(results.values.all { it })
        println("${results.size}/${results.size} production journey-rule checks passed; Native/persistence/UI pending")
    }
}

/** Isolated real workspace/journey files and intercepted Intents. Does not launch AMap or invoke a supplier. */
object WarmDayJourneyChecks {
    private data class Fixture(val dir: File, val workspace: WorkspaceStore, val journeys: DayJourneyStore, val routes: DayRouteActions) {
        val actions = DayJourneyActions(workspace, routes, journeys)
    }
    private fun inputTrip(): JSONObject {
        val trip = trip("逐站导航合成行程", "合成城市").put("id", "journey-trip")
        trip.put("locations", obj(
            "origin" to obj("name" to "合成起点", "resolved" to true, "lnglat" to JSONArray(listOf(0, 0))),
            "shared" to obj("name" to "重复到访地点", "resolved" to true, "lnglat" to JSONArray(listOf(1, 1))),
            "finish" to obj("name" to "合成终点", "resolved" to true, "lnglat" to JSONArray(listOf(2, 2)))))
        val routeDay = day("实际测试日期").put("id", "journey-day")
        routeDay.put("events", JSONArray(listOf("one", "again").map { obj("id" to it, "title" to "活动$it", "locationId" to "shared", "note" to "") }))
        val modes = listOf("walking", "driving", "riding")
        val nodes = listOf("start", "one", "again", "end")
        routeDay.put("plan", obj("start" to obj("locationId" to "origin"), "end" to obj("locationId" to "finish"),
            "legs" to JSONArray(nodes.zipWithNext().mapIndexed { index, (from, to) -> obj("from" to from, "to" to to, "mode" to modes[index]) })))
        trip.put("days", JSONArray().put(routeDay).put(day("另一日").put("id", "other-day")))
        return trip
    }
    private fun fixture(dir: File, trip: JSONObject = inputTrip()): Fixture {
        dir.mkdirs()
        val file = File(dir, "workspace.json")
        writeAtomic(file, export(obj("activeTripId" to trip.getString("id"), "trips" to JSONArray().put(trip))))
        val workspace = WorkspaceStore(file, File(dir, "restore.json")) { error("must read native fixture") }
        return Fixture(dir, workspace, DayJourneyStore(dir), DayRouteActions(workspace))
    }
    private fun reopen(dir: File): Fixture {
        val workspace = WorkspaceStore(File(dir, "workspace.json"), File(dir, "restore.json")) { error("must read previous process workspace") }
        return Fixture(dir, workspace, DayJourneyStore(dir), DayRouteActions(workspace))
    }
    private fun start(f: Fixture): DayJourney {
        check(f.actions.startDayJourney("journey-trip", "journey-day").accepted)
        return f.journeys.state.value!!
    }
    private fun mutate(f: Fixture, change: (JSONObject, JSONObject) -> Unit) {
        check(f.workspace.mutate { core ->
            val trip = core.getJSONArray("trips").getJSONObject(0)
            change(trip, trip.getJSONArray("days").getJSONObject(0)); MutationStatus.applied
        }.accepted)
    }
    private fun block(dir: File) = File(dir, "day-journey.json.new").apply {
        check(mkdirs()); File(this, "keep-nonempty").writeText("isolated atomic write failure")
    }
    private fun unblock(blocker: File, name: String) { check(blocker.renameTo(File(blocker.parentFile, name))) }

    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: String = "isolated native queue/files; no external AMap") {
            results.put(obj("id" to "N03-$id", "passed" to passed, "observed" to observed))
        }
        DayJourneyRuleChecks.run().forEach { (id, passed) -> results.put(obj("id" to id, "passed" to passed, "observed" to "production journey rules on Android")) }
        val root = File(context.filesDir, "qa-day-journey-${uid()}").apply { mkdirs() }
        val main = fixture(File(root, "main"))
        val coreBefore = main.workspace.snapshot().toString()
        record("aggregate-or-missing-day-not-started", !main.actions.startDayJourney("journey-trip", null).accepted &&
            !main.actions.startDayJourney("journey-trip", "missing").accepted && main.journeys.state.value == null)
        val incomplete = fixture(File(root, "incomplete"), inputTrip().also {
            it.getJSONArray("days").getJSONObject(0).getJSONObject("plan").remove("start")
        })
        val endpointIssue = incomplete.actions.current("journey-trip", "journey-day").preparationIssue
        record("unselected-endpoint-explained-and-no-queue", endpointIssue?.contains("起点") == true &&
            incomplete.actions.startDayJourney("journey-trip", "journey-day").message == endpointIssue &&
            incomplete.journeys.state.value == null)
        mutate(incomplete) { _, day ->
            day.getJSONObject("plan").put("start", obj("locationId" to "origin")).remove("legs")
        }
        val transportIssue = incomplete.actions.current("journey-trip", "journey-day").preparationIssue
        record("missing-transport-explained-and-no-queue", transportIssue?.contains("交通方式") == true &&
            incomplete.actions.startDayJourney("journey-trip", "journey-day").message == transportIssue &&
            incomplete.journeys.state.value == null)
        val journey = start(main)
        record("formal-mixed-queue-kept", journey.input == main.routes.prepareDayRoute("journey-trip", "journey-day", drivingOverride = true)!!.formalInput &&
            journey.input.legs.map { it.mode } == listOf("walking", "driving", "riding") && journey.input.orderedStops.map { it.stopId } == listOf("start", "one", "again", "end"))
        record("matching-start-resumes-not-resets", main.actions.startDayJourney("journey-trip", "journey-day").status == MutationStatus.unchanged && main.journeys.state.value!!.id == journey.id)
        var launched: Intent? = null
        var launches = 0
        val capturing = object : ContextWrapper(context) { override fun startActivity(intent: Intent) { launched = intent; launches++ } }
        val launch = launchDayJourney(capturing, main.actions, "journey-trip", "journey-day", journey.id, "one")
        record("current-launch-fixed-package-and-no-progress", launch.state == DayJourneyLaunchState.Launched && launched?.action == Intent.ACTION_VIEW &&
            launched?.`package` == "com.autonavi.minimap" && launch.leg?.prepared.let { it as? PreparedNavigation.Ready }?.request?.parameters?.get("t") == "2" &&
            main.actions.current("journey-trip", "journey-day").journey!!.outcomes.isEmpty(), "intercepted ACTION_VIEW only; real external return remains UI validation")
        val missing = object : ContextWrapper(context) { override fun startActivity(intent: Intent) { throw ActivityNotFoundException("synthetic missing app") } }
        val unavailable = launchDayJourney(missing, main.actions, "journey-trip", "journey-day", journey.id, "one")
        record("uninstalled-boundary-keeps-current-stop", unavailable.state == DayJourneyLaunchState.AppUnavailable && unavailable.leg?.destination?.stopId == "one" && main.journeys.state.value!!.outcomes.isEmpty(),
            "simulated ActivityNotFoundException; real A_HANDOFF UI pending")
        check(main.actions.markStopVisited("journey-trip", "journey-day", journey.id, "one").accepted)
        val again = main.journeys.state.value!!
        record("confirm-repeat-key-and-current-mode", again.currentStop?.stopId == "again" && !main.actions.markStopVisited("journey-trip", "journey-day", journey.id, "one").accepted &&
            main.actions.nextLeg("journey-trip", "journey-day", journey.id, "again")?.mode == "driving" && again.outcomes.size == 1)
        record("wrong-day-never-advances-queue", !main.actions.markStopVisited("journey-trip", "other-day", journey.id, "again").accepted && main.journeys.state.value == again)
        check(main.actions.skipStop("journey-trip", "journey-day", journey.id, "again").accepted)
        val end = main.journeys.state.value!!
        record("skip-keeps-outcome-and-next-leg", end.currentStop?.stopId == "end" && end.outcomes == listOf(JourneyStopOutcome.Visited, JourneyStopOutcome.Skipped) &&
            main.actions.nextLeg("journey-trip", "journey-day", journey.id, "end")?.mode == "riding")
        check(main.actions.markStopVisited("journey-trip", "journey-day", journey.id, "end").accepted)
        record("last-stop-completes-no-repeat-overrun", main.journeys.state.value!!.status == JourneyStatus.Completed &&
            !main.actions.skipStop("journey-trip", "journey-day", journey.id, "end").accepted && main.actions.nextLeg("journey-trip", "journey-day", journey.id, "end") == null)
        check(main.actions.startDayJourney("journey-trip", "journey-day", journey.id).accepted)
        val restarted = main.journeys.state.value!!
        record("old-journey-id-cannot-affect-restart", restarted.id != journey.id && !main.actions.markStopVisited("journey-trip", "journey-day", journey.id, "one").accepted &&
            launchDayJourney(capturing, main.actions, "journey-trip", "journey-day", journey.id, "one").state == DayJourneyLaunchState.NotReady && launches == 1)
        record("queue-never-writes-core", main.workspace.snapshot().toString() == coreBefore && !main.workspace.raw.value.contains(restarted.id))

        val futureTrip = inputTrip().also { it.getJSONObject("locations").getJSONObject("finish").put("resolved", false) }
        val future = fixture(File(root, "future"), futureTrip)
        val futureQueue = start(future)
        record("future-missing-coordinate-does-not-block-current", future.actions.nextLeg("journey-trip", "journey-day", futureQueue.id, "one")?.prepared is PreparedNavigation.Ready)
        check(future.actions.markStopVisited("journey-trip", "journey-day", futureQueue.id, "one").accepted)
        check(future.actions.skipStop("journey-trip", "journey-day", futureQueue.id, "again").accepted)
        val futureEnd = future.actions.nextLeg("journey-trip", "journey-day", futureQueue.id, "end")!!
        record("missing-current-node-kept-not-launched", futureEnd.prepared is PreparedNavigation.NeedsCoordinates && future.journeys.state.value!!.input.orderedStops.size == 4 &&
            launchDayJourney(capturing, future.actions, "journey-trip", "journey-day", futureQueue.id, "end").state == DayJourneyLaunchState.NotReady && launches == 1)
        val preferenceTrip = inputTrip().also { trip ->
            trip.getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("mode", "transit").put("transitPreference", "subway")
        }
        val preference = fixture(File(root, "preference"), preferenceTrip)
        val preferenceQueue = start(preference)
        val preferenceState = preference.actions.nextLeg("journey-trip", "journey-day", preferenceQueue.id, "one")!!.prepared
        record("transit-preference-not-silently-dropped", preferenceState is PreparedNavigation.Unsupported && preferenceState.reason == NavigationLimitation.UnsupportedTransitPreference)

        val changes: List<Pair<String, (JSONObject, JSONObject) -> Unit>> = listOf(
            "reorder" to { _, day -> val events = day.getJSONArray("events"); day.put("events", JSONArray().put(events.getJSONObject(1)).put(events.getJSONObject(0))) },
            "delete" to { _, day -> day.put("events", JSONArray().put(day.getJSONArray("events").getJSONObject(1))) },
            "endpoint" to { _, day -> day.getJSONObject("plan").getJSONObject("end").put("locationId", "origin") },
            "coordinate" to { trip, _ -> trip.getJSONObject("locations").getJSONObject("finish").put("lnglat", JSONArray(listOf(3, 3))) },
            "mode" to { _, day -> day.getJSONObject("plan").getJSONArray("legs").getJSONObject(1).put("mode", "walking") })
        for ((name, change) in changes) {
            val changed = fixture(File(root, name))
            val queue = start(changed)
            mutate(changed, change)
            record("changed-$name-requires-new-queue", changed.actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.Stale &&
                changed.actions.nextLeg("journey-trip", "journey-day", queue.id, "one") == null &&
                !changed.actions.markStopVisited("journey-trip", "journey-day", queue.id, "one").accepted && changed.journeys.state.value!!.outcomes.isEmpty())
        }
        val rename = fixture(File(root, "renamed"))
        val renameQueue = start(rename)
        mutate(rename) { trip, day ->
            trip.getJSONObject("locations").getJSONObject("shared").put("name", "改名后的当前目的地")
            day.getJSONObject("plan").getJSONObject("start").put("minute", 600)
            day.getJSONObject("plan").getJSONObject("end").put("minute", 1200)
        }
        record("names-and-time-window-keep-progress", rename.actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.Active &&
            rename.actions.nextLeg("journey-trip", "journey-day", renameQueue.id, "one")?.destination?.name == "改名后的当前目的地")

        val failures = fixture(File(root, "save-failure"))
        val initialBlocker = block(failures.dir)
        try { record("prepare-save-failure-does-not-publish", failures.actions.startDayJourney("journey-trip", "journey-day").status == MutationStatus.save_failed && failures.journeys.state.value == null) }
        finally { unblock(initialBlocker, "prepare-write-blocker") }
        val saved = start(failures)
        val savedBytes = File(failures.dir, "day-journey.json").readBytes()
        val blocker = block(failures.dir)
        try {
            record("advance-save-failure-keeps-current", failures.actions.markStopVisited("journey-trip", "journey-day", saved.id, "one").status == MutationStatus.save_failed &&
                failures.journeys.state.value == saved && File(failures.dir, "day-journey.json").readBytes().contentEquals(savedBytes))
            record("end-save-failure-keeps-active", failures.actions.endDayJourney("journey-trip", "journey-day", saved.id, "one").status == MutationStatus.save_failed && failures.journeys.state.value == saved)
            record("clear-failure-is-not-successful-reset", !failures.actions.clearForWorkspaceReplacement().accepted && failures.journeys.state.value == saved)
        } finally { unblock(blocker, "progress-write-blocker") }
        check(failures.actions.markStopVisited("journey-trip", "journey-day", saved.id, "one").accepted)
        record("retry-persists-only-one-advance", failures.journeys.state.value!!.currentStop?.stopId == "again" && !failures.actions.markStopVisited("journey-trip", "journey-day", saved.id, "one").accepted)
        check(failures.actions.clearForWorkspaceReplacement().accepted)
        mutate(failures) { trip, _ -> trip.put("title", "同ID的新整库") }
        val cleared = reopen(failures.dir)
        record("replacement-clear-rejects-old-id-and-reopen", failures.actions.nextLeg("journey-trip", "journey-day", saved.id, "again") == null &&
            cleared.journeys.state.value == null && cleared.journeys.readError == null &&
            cleared.actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.NotStarted)

        val ended = fixture(File(root, "ended"))
        val endedQueue = start(ended)
        check(ended.workspace.replace(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL), false).accepted)
        record("missing-trip-cannot-navigate-but-can-end-bound-queue", ended.actions.nextLeg("journey-trip", "journey-day", endedQueue.id, "one") == null &&
            ended.actions.endDayJourney("journey-trip", "journey-day", endedQueue.id, "one").accepted && ended.journeys.state.value!!.status == JourneyStatus.Ended)
        val corrupt = fixture(File(root, "corrupt"))
        File(corrupt.dir, "day-journey.json").writeText("unreadable private queue")
        val corruptReopen = reopen(corrupt.dir)
        record("corrupt-progress-is-visible-not-auto-replaced", corruptReopen.actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.Unreadable &&
            File(corrupt.dir, "day-journey.json").readText() == "unreadable private queue")
        val wrongType = obj("formatVersion" to 1, "journey" to "invalid queue").toString()
        File(corrupt.dir, "day-journey.json").writeText(wrongType)
        record("wrong-type-progress-is-visible-not-auto-replaced", reopen(corrupt.dir).actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.Unreadable &&
            File(corrupt.dir, "day-journey.json").readText() == wrongType)

        val resume = fixture(File(root, "resume"))
        val resumeQueue = start(resume)
        check(resume.actions.markStopVisited("journey-trip", "journey-day", resumeQueue.id, "one").accepted)
        val completed = fixture(File(root, "completed"))
        val completeQueue = start(completed)
        check(completed.actions.markStopVisited("journey-trip", "journey-day", completeQueue.id, "one").accepted)
        check(completed.actions.skipStop("journey-trip", "journey-day", completeQueue.id, "again").accepted)
        check(completed.actions.markStopVisited("journey-trip", "journey-day", completeQueue.id, "end").accepted)
        val handoff = File(context.filesDir, "qa-day-journey-handoff").apply { mkdirs() }
        writeAtomic(File(handoff, "resume.json"), obj("root" to root.name, "activeId" to resumeQueue.id, "completedId" to completeQueue.id, "endedId" to endedQueue.id).toString())
        return results
    }

    @JvmStatic fun reopen(context: Context): JSONArray {
        val saved = JSONObject(File(context.filesDir, "qa-day-journey-handoff/resume.json").readText())
        val root = File(context.filesDir, saved.getString("root"))
        val active = reopen(File(root, "resume"))
        val completed = reopen(File(root, "completed"))
        val ended = reopen(File(root, "ended"))
        val cleared = reopen(File(root, "save-failure"))
        val view = active.actions.current("journey-trip", "journey-day")
        return JSONArray().put(obj("id" to "N03-process-reopen-active-progress", "passed" to (view.availability == DayJourneyAvailability.Active &&
            view.journey?.id == saved.getString("activeId") && view.journey?.currentStop?.stopId == "again" && view.journey?.outcomes == listOf(JourneyStopOutcome.Visited))))
            .put(obj("id" to "N03-process-reopen-current-real-leg", "passed" to (active.actions.nextLeg("journey-trip", "journey-day", saved.getString("activeId"), "again")?.mode == "driving")))
            .put(obj("id" to "N03-process-reopen-completed-and-ended", "passed" to (completed.journeys.state.value?.id == saved.getString("completedId") &&
                completed.journeys.state.value?.status == JourneyStatus.Completed && completed.journeys.state.value?.outcomes == listOf(JourneyStopOutcome.Visited, JourneyStopOutcome.Skipped, JourneyStopOutcome.Visited) &&
                ended.journeys.state.value?.id == saved.getString("endedId") && ended.journeys.state.value?.status == JourneyStatus.Ended)))
            .put(obj("id" to "N03-process-reopen-cleared-is-not-started", "passed" to (cleared.journeys.state.value == null && cleared.journeys.readError == null &&
                cleared.actions.current("journey-trip", "journey-day").availability == DayJourneyAvailability.NotStarted)))
    }
}

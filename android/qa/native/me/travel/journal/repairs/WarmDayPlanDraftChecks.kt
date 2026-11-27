package me.travel.journal.repairs

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Supplier
import kotlinx.coroutines.*
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.*
import me.travel.journal.ui.dayplan.*
import me.travel.journal.platform.PreparedNavigation
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Offline checks are synthetic. The separate live phase requires an authorized credential supplier. */
object WarmDayPlanDraftChecks {
    private val key = DayPlanKey("trip", "day")
    private fun fixture(): JSONObject {
        val locations = JSONObject()
        listOf("s", "a", "b", "e").forEachIndexed { i, id ->
            locations.put(id, obj("name" to id, "city" to "测试城", "lnglat" to JSONArray(listOf(i, i))))
        }
        val events = JSONArray(listOf("a", "b").map { id -> obj("id" to id, "title" to id, "locationId" to id,
            "note" to "原备注", "visit" to obj("min" to 30, "max" to 40), "fixedStart" to if (id == "a") 1530 else JSONObject.NULL) })
        val plan = obj("start" to obj("locationId" to "s", "minute" to 1380), "end" to obj("locationId" to "e", "minute" to 1680),
            "travelDate" to "2026-11-17", "legs" to JSONArray())
        val day = obj("id" to "day", "title" to "第一天", "events" to events, "plan" to plan)
        val trip = obj("id" to "trip", "title" to "原标题", "city" to "测试城", "locations" to locations,
            "days" to JSONArray().put(day).put(obj("id" to "other", "title" to "第二天", "events" to JSONArray())), "unscheduled" to JSONArray())
        syncDayPlan(trip, day)
        objects(plan.getJSONArray("legs")).forEachIndexed { index, leg ->
            leg.put("modeSource", "user").remove("queryState")
            leg.put("estimate", obj("status" to "real", "seconds" to 120, "distance" to 100, "paths" to JSONArray(), "query" to
                obj("mode" to "walking", "from" to JSONArray(listOf(index, index)), "to" to JSONArray(listOf(index + 1, index + 1)),
                    "fromCity" to "测试城", "toCity" to "测试城", "transitPreference" to "")))
        }
        return obj("trips" to JSONArray().put(trip), "activeTripId" to "trip")
    }
    private fun store(directory: File, seed: JSONObject = fixture()) = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { export(seed) }
    private fun snapshot(actions: DayPlanActions) = actions.snapshot(key)!!
    private fun checks() = mutableListOf<Pair<String, Boolean>>()

    private suspend fun pureChecks(): List<Pair<String, Boolean>> = coroutineScope {
        val out = checks()
        fun check(id: String, value: Boolean) { out.add(id to value) }
        val source = store(File("output/android-warm-dayplan-20261117/host-unwritten-${uid()}"))
        val actions = DayPlanActions(source)
        val draft = DayScheduleDraft(key)
        val before = source.raw.value
        var view = actions.project(snapshot(actions), draft)
        check("B03-n-plus-one-with-both-boundaries", actions.legs(view).size == 3 && actions.legs(view).all(::realRoad))
        check("B03-no-implicit-first-day", actions.snapshot(key.copy(dayId = "")) == null && actions.snapshot(key.copy(tripId = "other-trip")) == null)
        check("B03-projection-never-writes", source.raw.value == before)
        val first = actions.legs(view).first()
        val legKey = actions.legKey(first)
        val ticket = actions.ticket(view, first)
        check("B03-zero-coordinate-kept", ticket.input.from == AmapCoordinate(0.0, 0.0))
        draft.roads[ticket] = AmapResult.Pending
        draft.mode(legKey, "driving")
        view = actions.project(snapshot(actions), draft)
        check("B03-stale-pending-not-stuck", draft.roads.values.none { it == AmapResult.Pending })
        check("B03-mode-invalidates-only-affected-leg", !realRoad(actions.legs(view).first()) && actions.legs(view).drop(1).all(::realRoad))
        check("B03-ticket-full-input-match", !actions.accepts(view, ticket))
        draft.preference(legKey, "subway"); draft.mode(legKey, "walking")
        view = actions.project(snapshot(actions), draft)
        check("B03-leaving-transit-clears-subway", actions.legs(view).first().optString("transitPreference").isEmpty())
        val incomplete = fixture().also { it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0)
            .getJSONObject("plan").getJSONArray("legs").getJSONObject(0).put("queryState", "changed") }
        val staleActions = DayPlanActions(store(File("output/android-warm-dayplan-20261117/host-unwritten-${uid()}"), incomplete))
        val oldDraft = DayScheduleDraft(key)
        val oldView = staleActions.project(snapshot(staleActions), oldDraft)
        val oldLeg = staleActions.legs(oldView).first()
        val oldTicket = staleActions.ticket(oldView, oldLeg)
        oldDraft.roads[oldTicket] = AmapResult.Ready(AmapRoadFacts(oldTicket.input, Road(120, 100, emptyList())))
        check("B03-matching-fact-adopted", realRoad(staleActions.legs(staleActions.project(snapshot(staleActions), oldDraft)).first()))
        oldDraft.mode(legKey, "driving"); staleActions.project(snapshot(staleActions), oldDraft)
        oldDraft.mode(legKey, "walking")
        check("B03-a-b-a-does-not-revive-obsolete-fact", !realRoad(staleActions.legs(staleActions.project(snapshot(staleActions), oldDraft)).first()) && oldDraft.roads.isEmpty())
        val changed = snapshot(actions)
        changed.trip.getJSONObject("locations").getJSONObject("s").put("city", "另一城")
        check("B03-city-input-mismatch", !actions.accepts(actions.project(changed, DayScheduleDraft(key)), ticket))
        check("B03-cross-day-minutes", parseDayMinute("01:30", true) == 1530 && parseDayMinute("01:30", false) == 90 && parseDayMinute("24:00", false) == null)
        val slot = AmapRequestSlot<DayRoadTicket, AmapRoadFacts>(this)
        val release = CompletableDeferred<Unit>()
        slot.submit(ticket) { withContext(NonCancellable) { release.await() }; AmapResult.Ready(AmapRoadFacts(it.input, Road(1, 1, emptyList()))) }
        yield()
        val nextDay = ticket.copy(key = key.copy(dayId = "other"))
        slot.submit(nextDay) { AmapResult.Cancelled }; yield(); release.complete(Unit); yield()
        check("B03-late-road-cannot-cross-day", slot.state.value.input == nextDay && slot.state.value.result == AmapResult.Cancelled)
        out
    }

    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, value: Boolean) { results.put(obj("id" to id, "passed" to value)) }
        pureChecks().forEach { (id, passed) -> check(id, passed) }
        val directory = File(context.filesDir, "qa-dayplan-${uid()}").apply { mkdirs() }
        val workspace = store(directory)
        val actions = DayPlanActions(workspace)
        val original = actions.boundaries(snapshot(actions))
        check("B03-date-legacy-offset-readback", original.departureDate.toString() == "2026-11-17" &&
            original.deadlineDate.toString() == "2026-11-18" && original.deadlineNextDay)
        val undated = fixture().also { it.getJSONArray("trips").getJSONObject(0)
            .getJSONArray("days").getJSONObject(0).getJSONObject("plan").remove("travelDate") }
        val calendarStore = store(File(directory, "calendar").apply { mkdirs() }, undated)
        val calendar = DayPlanActions(calendarStore)
        val undatedBoundary = calendar.boundaries(snapshot(calendar))
        check("B03-date-undated-legacy-readback", undatedBoundary.departureDate == null &&
            undatedBoundary.deadlineDate == null && undatedBoundary.deadline == "04:00" && undatedBoundary.deadlineNextDay)
        val december = LocalDate.of(2026, 12, 31)
        val crossYear = undatedBoundary.copy(departureDate = december, deadlineDate = december.plusDays(1))
        val savedYear = calendar.saveBoundaries(key, DayBoundaryDraft(undatedBoundary, crossYear))
        val yearPlan = snapshot(calendar).day.getJSONObject("plan")
        val reopened = calendar.boundaries(snapshot(calendar))
        check("B03-date-cross-year-save", savedYear.accepted && yearPlan.getString("travelDate") == "2026-12-31" &&
            yearPlan.getJSONObject("end").getInt("minute") == 1680 && reopened.deadlineDate == LocalDate.of(2027, 1, 1))
        val leap = LocalDate.of(2028, 2, 29)
        val leapDay = reopened.copy(departure = "08:30", departureDate = leap, deadline = "20:00",
            deadlineNextDay = false, deadlineDate = leap)
        val savedLeap = calendar.saveBoundaries(key, DayBoundaryDraft(reopened, leapDay))
        val leapReadback = calendar.boundaries(snapshot(calendar))
        check("B03-date-leap-same-day", savedLeap.accepted && leapReadback.departureDate == leap &&
            leapReadback.deadlineDate == leap && !leapReadback.deadlineNextDay && leapReadback.departure == "08:30")
        val beforeInvalidDate = calendarStore.raw.value
        val invalidDate = leapReadback.copy(deadline = "08:00")
        val invalidSave = calendar.saveBoundaries(key, DayBoundaryDraft(leapReadback, invalidDate))
        val outside = leapReadback.copy(deadlineDate = leap.plusDays(2))
        val outsideSave = calendar.saveBoundaries(key, DayBoundaryDraft(leapReadback, outside))
        check("B03-date-order-and-range-no-partial-write", invalidSave.message == "结束时间须晚于出发时间" &&
            outsideSave.message == "目标结束最晚可选出发次日" && calendarStore.raw.value == beforeInvalidDate)
        calendarStore.mutate { core ->
            core.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONObject("plan")
                .getJSONObject("end").put("minute", 1260)
            MutationStatus.applied
        }
        val dateOnly = leapReadback.copy(deadlineDate = leap.plusDays(1), deadlineNextDay = true)
        val savedDateOnly = calendar.saveBoundaries(key, DayBoundaryDraft(leapReadback, dateOnly))
        val combined = calendar.boundaries(snapshot(calendar))
        check("B03-date-only-preserves-concurrent-clock", savedDateOnly.accepted && combined.deadline == "21:00" &&
            combined.deadlineDate == leap.plusDays(1))
        calendarStore.mutate { core ->
            val plan = core.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONObject("plan")
            plan.getJSONObject("start").put("minute", 1500)
            plan.getJSONObject("end").put("minute", 1560)
            MutationStatus.applied
        }
        val legacyNext = calendar.boundaries(snapshot(calendar))
        val beforeLegacy = calendarStore.raw.value
        val overflow = calendar.saveBoundaries(key, DayBoundaryDraft(legacyNext,
            legacyNext.copy(deadlineDate = legacyNext.deadlineDate!!.plusDays(1))))
        check("B03-date-end-only-preserves-legacy-next-day-anchor", overflow.status == MutationStatus.invalid_input &&
            calendarStore.raw.value == beforeLegacy)
        val movedNext = legacyNext.copy(departureDate = december.plusDays(1), deadlineDate = december.plusDays(1))
        val moved = calendar.saveBoundaries(key, DayBoundaryDraft(legacyNext, movedNext))
        val movedPlan = snapshot(calendar).day.getJSONObject("plan")
        check("B03-date-reanchor-preserves-legacy-offset", moved.accepted && movedPlan.getString("travelDate") == "2026-12-31" &&
            movedPlan.getJSONObject("start").getInt("minute") == 1500 &&
            movedPlan.getJSONObject("end").getInt("minute") == 1560)
        var boundary = DayBoundaryDraft(original, original.copy(start = actions.locations(snapshot(actions)).first { it.id == "b" }))
        boundary = boundary.copy(value = boundary.value.copy(end = original.start))
        val beforeCancel = workspace.raw.value
        // Editing either draft endpoint is not a store operation; cancellation discards this value.
        check("B03-cross-edit-cancel-no-write", boundary.value.start?.id == "b" && boundary.value.end?.id == "s" && workspace.raw.value == beforeCancel)
        val schedule = DayScheduleDraft(key).apply { visit("a", "min", "99") }
        workspace.mutate { core ->
            val trip = core.getJSONArray("trips").getJSONObject(0)
            trip.put("title", "并发标题")
            val day = trip.getJSONArray("days").getJSONObject(0)
            day.getJSONArray("events").getJSONObject(0).put("note", "并发备注")
            day.getJSONObject("plan").getJSONObject("start").put("minute", 1320)
            MutationStatus.applied
        }
        val merged = actions.saveBoundaries(key, DayBoundaryDraft(original, original.copy(deadline = "22:30", deadlineNextDay = false)))
        var stored = snapshot(actions)
        check("B03-boundary-patch-validates-current-merge", merged.accepted && stored.day.getJSONObject("plan").getJSONObject("start").getInt("minute") == 1320 &&
            stored.day.getJSONObject("plan").getJSONObject("end").getInt("minute") == 1350)
        check("B03-boundary-only-does-not-save-stay", stored.day.getJSONArray("events").getJSONObject(0).getJSONObject("visit").getInt("min") == 30 && schedule.eventEdits.isNotEmpty())
        check("B03-time-only-keeps-current-roads", actions.legs(stored).all(::realRoad))
        check("B03-concurrent-unedited-fields-preserved", stored.trip.title() == "并发标题" && stored.day.getJSONArray("events").getJSONObject(0).getString("note") == "并发备注")
        val edit = DayScheduleDraft(key).apply { visit("a", "min", "45"); appointment("a", "", false) }
        workspace.mutate { core -> core.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events")
            .getJSONObject(0).getJSONObject("visit").put("max", 90); MutationStatus.applied }
        val saved = actions.saveSchedule(edit)
        stored = snapshot(actions)
        val event = stored.day.getJSONArray("events").getJSONObject(0)
        check("B03-stay-exact-fields-one-commit", saved.accepted && event.getJSONObject("visit").getInt("min") == 45 && event.getJSONObject("visit").getInt("max") == 90 && event.isNull("fixedStart"))
        val arrival = DayScheduleDraft(key).apply { appointment("a", "00:15", true) }
        check("UI-92-enabled-arrival-stores-next-day-offset", actions.saveSchedule(arrival).accepted &&
            snapshot(actions).day.getJSONArray("events").getJSONObject(0).getInt("fixedStart") == 1455)
        val disabled = DayScheduleDraft(key).apply { appointment("a", "00:15", true, enabled = false) }
        val formalBeforeDisable = workspace.raw.value
        val disabledEvent = actions.project(snapshot(actions), disabled).day.getJSONArray("events").getJSONObject(0)
        check("UI-92-disabled-appointment-retains-minute-in-draft", disabledEvent.getInt("fixedStart") == 1455 &&
            disabled.eventEdits.getValue("a").values.getString("fixedText") == "00:15" &&
            disabled.eventEdits.getValue("a").values.getBoolean("fixedNextDay") && workspace.raw.value == formalBeforeDisable)
        check("UI-92-off-commit-clears-fixed-start-without-changing-visit", actions.saveSchedule(disabled).accepted &&
            snapshot(actions).day.getJSONArray("events").getJSONObject(0).let { it.isNull("fixedStart") &&
                it.getJSONObject("visit").getInt("min") == 45 && it.getJSONObject("visit").getInt("max") == 90 })
        val invalid = DayScheduleDraft(key).apply { visit("a", "min", "-1"); mode(DayLegKey("start", "a"), "driving") }
        val beforeInvalid = workspace.raw.value
        check("B03-invalid-no-half-save", actions.saveSchedule(invalid).status == MutationStatus.invalid_input && workspace.raw.value == beforeInvalid)
        val legDraft = DayScheduleDraft(key).apply { mode(DayLegKey("start", "a"), "driving") }
        actions.saveSchedule(legDraft)
        val confirm = DayScheduleDraft(key).apply { confirmTransport(DayLegKey("start", "a")) }
        actions.saveSchedule(confirm)
        check("B03-confirm-does-not-revive-stale-road", !realRoad(actions.legs(snapshot(actions)).first()))
        val fresh = actions.newPlace(AmapPlace("poi", "新起点", "真实测试地址", "", "测试城", AmapCoordinate(4.0, 4.0)))
        val currentBoundary = actions.boundaries(snapshot(actions))
        val placeSave = actions.saveBoundaries(key, DayBoundaryDraft(currentBoundary, currentBoundary.copy(start = fresh)))
        check("B03-new-place-and-boundary-same-transaction", placeSave.accepted && snapshot(actions).trip.getJSONObject("locations").has(fresh.id) &&
            snapshot(actions).day.getJSONObject("plan").getJSONObject("start").getString("locationId") == fresh.id)
        val blocker = File(directory, "not-a-directory").apply { writeText("blocked") }
        val brokenStore = store(blocker)
        val brokenActions = DayPlanActions(brokenStore)
        val brokenBoundary = brokenActions.boundaries(snapshot(brokenActions))
        val prior = brokenStore.raw.value
        check("B03-io-failure-keeps-formal-and-draft", brokenActions.saveBoundaries(key, DayBoundaryDraft(brokenBoundary,
            brokenBoundary.copy(deadline = "05:00", deadlineNextDay = true))).status == MutationStatus.save_failed && brokenStore.raw.value == prior)

        onMain {
            val owner = ViewModelStore()
            val handle = SavedStateHandle()
            val model = DayPlanDraftModel(handle).also { owner.put("day", it) }
            val keyReads = AtomicInteger()
            val amap = AmapClient({ keyReads.incrementAndGet(); null })
            model.bind(actions, amap, key)
            val beforeFocus = workspace.raw.value
            val middle = model.focusTransportFromEvent("a")
            val middleSelected = model.legIndex() == 1 && middle == DayLegKey("a", "b")
            model.moveLeg(1)
            model.bind(actions, amap, key, DayPlanPageKind.transport)
            check("B03-event-transport-focus-middle-and-no-focus-retains-selection", middleSelected && model.legIndex() == 2 &&
                workspace.raw.value == beforeFocus && keyReads.get() == 0)
            check("B03-event-transport-focus-last-to-end", model.focusTransportFromEvent("b") == DayLegKey("b", "end") && model.legIndex() == 2)
            check("UI-93-recovery-focuses-start-and-exact-adjacency", model.focusTransportLeg(DayLegKey("start", "a")) == DayLegKey("start", "a") &&
                model.legIndex() == 0 && model.focusTransportLeg(DayLegKey("a", "end")) == null && model.legIndex() == -1 &&
                workspace.raw.value == beforeFocus && keyReads.get() == 0)
            check("B03-missing-event-focus-no-first-leg", model.focusTransportFromEvent("missing") == null && model.legIndex() == -1 &&
                model.page == DayPlanPageKind.transport && workspace.raw.value == beforeFocus && keyReads.get() == 0)
            model.bind(actions, amap, key, DayPlanPageKind.boundaries)
            check("B03-same-day-explicit-entry", model.page == DayPlanPageKind.boundaries && model.boundary() != null)
            model.editBoundary(model.boundary()!!.value.copy(departure = "0"))
            model.bind(actions, amap, key, DayPlanPageKind.boundaries)
            check("B03-rotation-bind-keeps-half-input", model.boundary()!!.value.departure == "0")
            val beforePointCancel = workspace.raw.value
            model.choosePoint(DayPointTarget.end)
            val originalPoint = model.boundary()!!.value.end
            model.cancelPoint()
            check("B03-point-cancel-keeps-target-field", model.boundary()!!.value.end == originalPoint && workspace.raw.value == beforePointCancel)
            val restoredState = handle.keys().associateWith { handle.get<Any?>(it) }
            val restored = DayPlanDraftModel(SavedStateHandle(restoredState)).also { owner.put("restored", it) }
            restored.bind(actions, amap, key, DayPlanPageKind.boundaries)
            check("B03-savedstate-fields-no-query-replay", restored.boundary()!!.value.departure == "0" && keyReads.get() == 0)
            model.visit("a", "min", "77")
            model.navigate(DayPlanPageKind.overview)
            model.release()
            model.bind(actions, amap, key, DayPlanPageKind.stay)
            check("B03-result-release-preserves-draft", model.draft()!!.eventEdits.getValue("a").visit.getString("min") == "77")
            var enteredStay = model.page == DayPlanPageKind.stay
            repeat(2) {
                model.back() // The arrangements return to the existing overview without an intermediate bind.
                model.release() // The actual page does this before onAssess navigates to A_RESULT.
                model.bind(actions, amap, key, DayPlanPageKind.stay)
                enteredStay = enteredStay && model.page == DayPlanPageKind.stay
            }
            check("B03-repeated-result-arrange-enters-stay", enteredStay)
            handle["unrelated-ui"] = "keep"
            val replacement = workspace.snapshot()!!
            replacement.getJSONArray("trips").getJSONObject(0).apply {
                put("title", "同ID替换后的行程")
                getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0).put("visit", obj("min" to 15, "max" to 20))
            }
            workspace.replace(replacement, false)
            val formalBeforeReset = workspace.raw.value
            model.resetForWorkspaceReplacement()
            model.bind(actions, amap, key, DayPlanPageKind.stay)
            check("B03-workspace-reset-same-id-clears-session", model.draft()!!.eventEdits.isEmpty() && model.boundary() == null && model.snapshot!!.trip.title() == "同ID替换后的行程" &&
                model.snapshot!!.day.getJSONArray("events").getJSONObject(0).getJSONObject("visit").getInt("min") == 15 &&
                workspace.raw.value == formalBeforeReset && handle.get<String>("unrelated-ui") == "keep")
            val stateAfterReset = handle.keys().associateWith { handle.get<Any?>(it) }
            val reopened = DayPlanDraftModel(SavedStateHandle(stateAfterReset)).also { owner.put("after-reset", it) }
            reopened.bind(actions, amap, key, DayPlanPageKind.boundaries)
            check("B03-workspace-reset-clears-saved-draft", reopened.draft()!!.eventEdits.isEmpty() && reopened.boundary()!!.value.departure != "0" &&
                keyReads.get() == 0)
            owner.clear()
        }
        verifyPlaceSelection(directory).forEach { (id, passed) -> check(id, passed) }
        results
    }

    private suspend fun verifyPlaceSelection(directory: File): List<Pair<String, Boolean>> {
        val workspace = store(File(directory, "online-place"))
        val actions = DayPlanActions(workspace)
        val before = workspace.raw.value
        val owner = ViewModelStore()
        val candidate = AmapPlace("current", "线上起点", "测试路", "测试区", "测试城", null)
        val lateCall = AtomicReference<Call>()
        val lateReleased = AtomicInteger()
        val gate = CountDownLatch(1)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val id = requireNotNull(chain.request().url.queryParameter("id"))
            if (id == "late") {
                lateCall.set(chain.call())
                gate.await()
                lateReleased.incrementAndGet()
            }
            val body = obj("status" to "1", "pois" to JSONArray().put(obj(
                "id" to id, "name" to candidate.name, "address" to candidate.address, "location" to "116.3,39.9"
            )))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Test POI")
                .body(body.toString().toResponseBody("application/json".toMediaType())).build()
        }.build()
        val model = mainValue { DayPlanDraftModel(SavedStateHandle()).also { owner.put("places", it) } }
        return try {
            withContext(Dispatchers.Main) {
                model.bind(actions, AmapClient({ "local-poi-test" }, http), key, DayPlanPageKind.boundaries)
                model.choosePoint(DayPointTarget.start)
                model.searchText(candidate.name)
                model.resolvePlace(candidate)
            }
            awaitClosure { mainValue { model.page == DayPlanPageKind.boundaries } }
            val selected = mainValue {
                model.boundary()?.value?.start?.name == candidate.name &&
                    model.boundary()?.value?.end?.id == "e" && workspace.raw.value == before
            }
            val queryCleared = mainValue {
                model.choosePoint(DayPointTarget.end)
                model.resolvePlace(candidate.copy(id = "late"))
                model.query.isEmpty()
            }
            awaitClosure { lateCall.get() != null }
            withContext(Dispatchers.Main) { model.cancelPoint() }
            gate.countDown()
            awaitClosure { lateReleased.get() == 1 }
            val unchanged = mainValue {
                lateCall.get().isCanceled() && model.page == DayPlanPageKind.boundaries &&
                    model.boundary()?.value?.start?.name == candidate.name &&
                    model.boundary()?.value?.end?.id == "e" && workspace.raw.value == before
            }
            listOf(
                "B03-online-candidate-returns-and-only-fills-target-draft" to selected,
                "B03-start-and-end-search-inputs-are-independent" to queryCleared,
                "B03-cancelled-poi-never-fills-the-target" to unchanged
            )
        } finally {
            gate.countDown()
            withContext(Dispatchers.Main) { owner.clear() }
        }
    }

    /** Only the previously unverified B03 combinations. Existing 34 checks remain unchanged. */
    private fun closureFixture(): JSONObject = fixture().apply {
        val locations = getJSONArray("trips").getJSONObject(0).getJSONObject("locations")
        locations.keys().forEach { locations.getJSONObject(it).put("resolved", true) }
    }
    @JvmStatic fun runClosure(context: Context): JSONArray = runBlocking {
        val results = JSONArray()
        val evidence = File(context.filesDir, "qa-dayplan-closure").apply { mkdirs() }
        fun record(id: String, passed: Boolean, observed: JSONObject) {
            results.put(obj("id" to id, "passed" to passed, "observed" to observed, "provider" to "controlled-synthetic"))
        }
        val cutStore = store(File(evidence, uid()).apply { mkdirs() }, closureFixture())
        val cuts = DayPlanActions(cutStore)
        val service = DayPlanService(cutStore)
        val routes = DayRouteActions(cutStore)
        val before = cuts.boundaries(snapshot(cuts))
        val assessmentBefore = service.evaluateDay("trip", "day")
        val preparedBefore = routes.prepareDayRoute("trip", "day")!!
        val oldTickets = cuts.legs(snapshot(cuts)).map { cuts.ticket(snapshot(cuts), it) }
        val saved = cuts.saveBoundaries(key, DayBoundaryDraft(before, before.copy(deadline = "01:30", deadlineNextDay = true)))
        val assessmentAfter = service.evaluateDay("trip", "day")
        val preparedAfter = routes.prepareDayRoute("trip", "day", preparedFor = preparedBefore)!!
        record("B03-cutoff-recomputes-preserves-matching-road-navigation",
            saved.accepted && assessmentBefore.deadlineSeconds == 1680.0 * 60 && assessmentAfter.deadlineSeconds == 1530.0 * 60 &&
                assessmentBefore.marginSeconds != assessmentAfter.marginSeconds && cuts.legs(snapshot(cuts)).all(::realRoad) &&
                oldTickets.all { cuts.accepts(snapshot(cuts), it) } && preparedBefore.input == preparedAfter.input &&
                preparedBefore.input.orderedStops.all { it.coordinate != null } &&
                // This fixture is a supported walking route with two waypoints.
                preparedBefore.prepared is PreparedNavigation.Ready &&
                preparedAfter.prepared == preparedBefore.prepared,
            obj("beforeAssessment" to assessmentBefore.toJson(), "afterAssessment" to assessmentAfter.toJson(),
                "roadsStillCurrent" to cuts.legs(snapshot(cuts)).all(::realRoad), "navigationInputSame" to (preparedBefore.input == preparedAfter.input),
                "navigationBefore" to preparedBefore.prepared.toString(), "navigationAfter" to preparedAfter.prepared.toString()))
        for (target in DayPointTarget.entries) {
            val changedStore = store(File(evidence, uid()).apply { mkdirs() }, closureFixture())
            val changedActions = DayPlanActions(changedStore)
            val nav = DayRouteActions(changedStore)
            val original = changedActions.boundaries(snapshot(changedActions))
            val oldNavigation = nav.prepareDayRoute("trip", "day")!!
            val old = changedActions.legs(snapshot(changedActions)).map { changedActions.ticket(snapshot(changedActions), it) }
            val other = changedActions.locations(snapshot(changedActions)).first { it.id == if (target == DayPointTarget.start) "b" else "a" }
            val value = if (target == DayPointTarget.start) original.copy(start = other) else original.copy(end = other)
            val actual = changedActions.saveBoundaries(key, DayBoundaryDraft(original, value))
            val current = changedActions.legs(snapshot(changedActions))
            val affected = if (target == DayPointTarget.start) 0 else current.lastIndex
            val stillCurrent = current.map(::realRoad)
            val stale = nav.prepareDayRoute("trip", "day", preparedFor = oldNavigation)!!.prepared
            val confirmed = changedActions.saveSchedule(DayScheduleDraft(key).apply { confirmTransport(changedActions.legKey(current[affected])) })
            record("B03-" + target.name + "-change-invalidates-only-own-road-and-old-navigation",
                actual.accepted && current.size == 3 && !stillCurrent[affected] &&
                    stillCurrent.filterIndexed { index, _ -> index != affected }.all { it } &&
                    !changedActions.accepts(snapshot(changedActions), old[affected]) && stale is PreparedNavigation.Stale &&
                    confirmed.accepted && !realRoad(changedActions.legs(snapshot(changedActions))[affected]),
                obj("roadCurrent" to JSONArray(stillCurrent), "affectedIndex" to affected,
                    "navigationState" to stale.javaClass.simpleName, "confirmationDidNotRevive" to !realRoad(changedActions.legs(snapshot(changedActions))[affected])))
        }
        for (change in listOf("mode", "day", "back")) {
            val controlled = ControlledRoads()
            val raw = closureFixture().apply { getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0)
                .getJSONObject("plan").getJSONArray("legs").let(::objects).forEach { it.put("queryState", "changed") } }
            val source = store(File(evidence, uid()).apply { mkdirs() }, raw)
            val actions = DayPlanActions(source)
            val owner = ViewModelStore()
            val model = mainValue { DayPlanDraftModel(SavedStateHandle()).also {
                owner.put("closure", it); it.bind(actions, controlled.client, key, DayPlanPageKind.transport); it.queryRoads()
            } }
            val originalCore = source.raw.value
            val originalDraft = mainValue { model.draft()!! }
            try {
                awaitClosure { controlled.inputs.size == 3 }
                if (change == "mode") {
                    val issued = controlled.inputs.map { it.getString("origin") + ">" + it.getString("destination") }.toSet()
                    record("B03-controller-queries-including-first-and-last",
                        issued == setOf("0.0,0.0>1.0,1.0", "1.0,1.0>2.0,2.0", "2.0,2.0>3.0,3.0") && originalCore == source.raw.value,
                        obj("inputs" to JSONArray(controlled.inputs), "formalUnchanged" to (originalCore == source.raw.value)))
                    mainValue { model.mode(DayLegKey("start", "a"), "driving") }
                } else if (change == "day") mainValue { model.bind(actions, controlled.client, key.copy(dayId = "other"), DayPlanPageKind.transport) }
                else mainValue { model.back() }
                controlled.release()
                awaitClosure { controlled.returned.get() == 3 }
                awaitClosure { controlled.http.dispatcher.runningCallsCount() == 0 }
                if (change == "mode") {
                    awaitClosure { mainValue { model.draft()!!.roads.values.count { it is AmapResult.Ready } == 2 } }
                    val refused = mainValue { !realRoad(actions.legs(model.snapshot!!).first()) &&
                        actions.legs(model.snapshot!!).drop(1).all(::realRoad) && source.raw.value == originalCore }
                    mainValue { model.queryRoads() }
                    awaitClosure { mainValue { actions.legs(model.snapshot!!).all(::realRoad) } }
                    mainValue { model.saveSchedule() }
                    awaitClosure { mainValue { !model.busy && model.page == DayPlanPageKind.overview } }
                    val actual = actions.legs(snapshot(actions))
                    record("B03-controller-mode-rejects-late-then-saves-current",
                        refused && controlled.inputs.size == 4 && actual.all(::realRoad) && actual.first().getString("mode") == "driving" &&
                            controlled.startCall().isCanceled(),
                        obj("refusedOldInput" to refused, "inputs" to JSONArray(controlled.inputs), "formalLegs" to JSONArray(actual),
                            "originalFirstCallCancelled" to controlled.startCall().isCanceled()))
                } else {
                    val current = mainValue {
                        model.refresh()
                        obj("dayId" to model.snapshot?.key?.dayId, "page" to model.page.name,
                            "readyFacts" to model.draft()!!.roads.values.count { it is AmapResult.Ready },
                            "originalDayReadyFacts" to originalDraft.roads.values.count { it is AmapResult.Ready })
                    }
                    val clean = current.getInt("readyFacts") == 0 && current.getInt("originalDayReadyFacts") == 0 &&
                        source.raw.value == originalCore && controlled.calls.all { it.isCanceled() }
                    record("B03-controller-" + change + "-rejects-late-no-auto-replay",
                        clean && controlled.inputs.size == 3 && if (change == "day") current.getString("dayId") == "other"
                            else current.getString("page") == DayPlanPageKind.overview.name,
                        current.put("formalUnchanged", source.raw.value == originalCore).put("inputs", JSONArray(controlled.inputs))
                            .put("cancelledCalls", controlled.calls.count { it.isCanceled() }))
                }
            } finally {
                controlled.release()
                onMain { owner.clear() }
                controlled.http.dispatcher.executorService.shutdown()
            }
        }
        val ui = closureFixture()
        val trip = ui.getJSONArray("trips").getJSONObject(0).put("title", "B03受控五页验证")
        val names = mapOf("s" to "B03起点酒店", "a" to "B03第一活动", "b" to "B03第二活动", "e" to "B03终点酒店")
        names.forEach { (id, name) -> trip.getJSONObject("locations").getJSONObject(id).put("name", name) }
        objects(trip.getJSONArray("days").getJSONObject(0).getJSONArray("events")).forEach { it.put("title", names.getValue(it.getString("id"))) }
        val uiFile = File(evidence, "ui-workspace.json")
        writeAtomic(uiFile, export(ui))
        results.getJSONObject(0).put("uiFixturePath", uiFile.absolutePath)
        results
    }
    /** One isolated day, two sequential real Web requests. The integration owns credential delivery. */
    @JvmStatic fun runLive(context: Context, webKey: Supplier<String?>): JSONArray = runBlocking {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: JSONObject) {
            results.put(obj("id" to id, "passed" to passed, "observed" to observed))
        }

        val dayKey = DayPlanKey("b03-live-trip", "b03-live-day")
        val untouchedKey = dayKey.copy(dayId = "b03-live-other")
        val departure = 9 * 60
        val deadline = 12 * 60
        val stay = 20
        // Reuse the packaged Beijing example's public, resolved GCJ-02 points.
        val sample = context.assets.open("beijing.json").bufferedReader().use { parse(it.readText()) }
        val sourcePlaces = sample.getJSONArray("trips").getJSONObject(0).getJSONObject("locations")
        val ids = listOf("liangmahe", "solana", "chaoyangpark")
        val locations = JSONObject()
        ids.forEach { id -> locations.put(id, sourcePlaces.getJSONObject(id)) }
        val day = obj("id" to dayKey.dayId, "title" to "真实道路验证日",
            "events" to JSONArray().put(obj("id" to "visit", "title" to locations.getJSONObject(ids[1]).getString("name"),
                "locationId" to ids[1], "visit" to obj("min" to stay, "max" to stay))),
            "plan" to obj("start" to obj("locationId" to ids[0], "minute" to departure),
                "end" to obj("locationId" to ids[2], "minute" to deadline)))
        val other = obj("id" to untouchedKey.dayId, "title" to "未参与查询", "events" to JSONArray())
        val trip = obj("id" to dayKey.tripId, "title" to "B03 两段真实道路", "city" to "北京市",
            "locations" to locations, "days" to JSONArray().put(day).put(other), "unscheduled" to JSONArray())
        syncDayPlan(trip, day)
        objects(day.getJSONObject("plan").getJSONArray("legs")).forEach { it.put("modeSource", "user") }
        val seed = obj("trips" to JSONArray().put(trip), "activeTripId" to dayKey.tripId)
        val directory = File(context.filesDir, "qa-dayplan-live/" + uid()).apply { mkdirs() }
        val source = store(directory, seed)
        val actions = DayPlanActions(source)
        val before = checkNotNull(actions.snapshot(dayKey))
        val untouched = checkNotNull(actions.snapshot(untouchedKey))
        val assessmentBefore = DayPlanService(source).evaluateDay(dayKey.tripId, dayKey.dayId)
        val tickets = actions.legs(before).map { actions.ticket(before, it) }
        val topology = tickets.map { it.leg } == listOf(DayLegKey("start", "visit"), DayLegKey("visit", "end")) &&
            tickets.map { it.fromLocationId to it.toLocationId } == ids.zipWithNext() &&
            tickets.all { it.key == dayKey && it.input.mode == "walking" && it.input.from != null && it.input.to != null &&
                it.input.from != it.input.to && actions.accepts(before, it) && !actions.accepts(untouched, it) } &&
            actions.legs(before).none(::realRoad) && assessmentBefore.status == "incomplete"
        val requests = JSONArray()
        val observed = obj("tripId" to dayKey.tripId, "dayId" to dayKey.dayId,
            "baselineStatus" to assessmentBefore.status, "expectedLegs" to 2, "topologyMatched" to topology,
            "source" to "existing Android AmapClient / AMap Web", "requests" to requests)
        if (!topology) {
            record("B03-live-first-and-last", false, observed)
            return@runBlocking results
        }

        val client = AmapClient(webKey = webKey::get)
        val draft = DayScheduleDraft(dayKey)
        val baseline = source.raw.value
        for (ticket in tickets) {
            val row = obj("from" to ticket.leg.from, "to" to ticket.leg.to, "fromLocationId" to ticket.fromLocationId,
                "toLocationId" to ticket.toLocationId, "input" to ticket.input.query())
            requests.put(row)
            val result = client.queryRoad(ticket.input)
            val ready = (result as? AmapResult.Ready)?.value
            val matches = ready != null && ready.input == ticket.input && ready.road.seconds > 0 &&
                ready.road.meters > 0 && ready.road.geometry.isNotEmpty() &&
                actions.accepts(checkNotNull(actions.snapshot(dayKey)), ticket)
            row.put("state", result.javaClass.simpleName).put("currentUsable", matches)
            if (ready != null) {
                row.put("seconds", ready.road.seconds).put("meters", ready.road.meters)
                    .put("geometrySegments", ready.road.geometry.size)
            }
            if (result is AmapResult.Failed) row.put("reason", result.reason).put("code", result.code ?: JSONObject.NULL)
            if (!matches) {
                record("B03-live-first-and-last", false, observed.put("formalUnchanged", source.raw.value == baseline))
                return@runBlocking results
            }
            draft.roads[ticket] = result
        }
        val cleanDraft = source.raw.value == baseline
        record("B03-live-first-and-last", cleanDraft, observed.put("formalUnchanged", cleanDraft))
        if (!cleanDraft) return@runBlocking results

        val saved = actions.saveSchedule(draft)
        val reopened = store(directory, seed)
        val persisted = DayPlanActions(reopened)
        val after = checkNotNull(persisted.snapshot(dayKey))
        val legs = persisted.legs(after)
        val seconds = tickets.map { (draft.roads.getValue(it) as AmapResult.Ready).value.road.seconds }
        val currentFactsSaved = legs.size == tickets.size && legs.zip(tickets).all { (leg, ticket) ->
            val expected = (draft.roads.getValue(ticket) as AmapResult.Ready).value.estimate()
            realRoad(leg) && persisted.ticket(after, leg) == ticket && leg.getJSONObject("estimate").toString() == expected.toString()
        }
        val otherDayUnchanged = persisted.snapshot(untouchedKey)?.day?.toString() == untouched.day.toString()
        record("B03-live-save-current-facts", saved.status == MutationStatus.applied && source.file.isFile &&
            currentFactsSaved && otherDayUnchanged,
            obj("saveStatus" to saved.status.name, "diskFilePresent" to source.file.isFile, "savedCurrent" to currentFactsSaved,
                "otherDayUnchanged" to otherDayUnchanged, "persistedLegs" to JSONArray(legs.map { leg ->
                    val estimate = leg.optJSONObject("estimate")
                    obj("from" to leg.getString("from"), "to" to leg.getString("to"), "mode" to leg.getString("mode"),
                        "status" to estimate?.optString("status"), "seconds" to estimate?.optInt("seconds"),
                        "queryState" to (leg.opt("queryState") ?: JSONObject.NULL))
                })))

        val assessment = DayPlanService(reopened).evaluateDay(dayKey.tripId, dayKey.dayId)
        val expectedCompletion = (departure + stay) * 60.0 + seconds.sum()
        val expectedMargin = deadline * 60.0 - expectedCompletion
        record("B03-live-assessment-consumes-both-roads", currentFactsSaved && assessment.complete &&
            assessment.tripId == dayKey.tripId && assessment.dayId == dayKey.dayId && assessment.missing.isEmpty() &&
            assessment.completionSeconds == AssessmentRange(expectedCompletion, expectedCompletion) &&
            assessment.marginSeconds == AssessmentRange(expectedMargin, expectedMargin),
            obj("roadSeconds" to JSONArray(seconds), "departureSeconds" to departure * 60, "staySeconds" to stay * 60,
                "expectedCompletionSeconds" to expectedCompletion, "expectedMarginSeconds" to expectedMargin,
                "assessment" to assessment.toJson()))
        results
    }

    private class ControlledRoads {
        private data class Request(val input: JSONObject, val call: Call)
        private val gate = CountDownLatch(1)
        private val requests = CopyOnWriteArrayList<Request>()
        val inputs get() = requests.map { it.input }
        val calls get() = requests.map { it.call }
        val returned = AtomicInteger()
        @Volatile private var holding = true
        val http = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor { chain ->
            val url = chain.request().url
            val origin = requireNotNull(url.queryParameter("origin"))
            val destination = requireNotNull(url.queryParameter("destination"))
            requests.add(Request(obj("origin" to origin, "destination" to destination, "mode" to url.encodedPath.substringAfterLast('/')), chain.call()))
            if (holding) gate.await()
            returned.incrementAndGet()
            val body = obj("status" to "1", "route" to obj("paths" to JSONArray().put(obj("duration" to "120", "distance" to "100",
                "steps" to JSONArray().put(obj("polyline" to (origin + ";" + destination)))))))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("B03 controlled input, no supplier")
                .body(body.toString().toResponseBody("application/json".toMediaType())).build()
        }.build()
        val client = AmapClient({ "b03-synthetic-no-provider-key" }, http)
        fun startCall(): Call = requests.first { it.input.getString("origin") == "0.0,0.0" && it.input.getString("mode") == "walking" }.call
        fun release() { holding = false; gate.countDown() }
    }
    private suspend fun awaitClosure(predicate: () -> Boolean) = withTimeout(8000) { while (!predicate()) delay(10) }
    private fun <T> mainValue(action: () -> T): T = AtomicReference<T>().also { result -> onMain { result.set(action()) } }.get()

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) { action(); return }
        val latch = CountDownLatch(1)
        var failure: Throwable? = null
        Handler(Looper.getMainLooper()).post { try { action() } catch (error: Throwable) { failure = error } finally { latch.countDown() } }
        latch.await()
        failure?.let { throw it }
    }
    @JvmStatic fun main(args: Array<String>) = runBlocking {
        val results = pureChecks()
        println(JSONArray(results.map { (id, passed) -> obj("id" to id, "passed" to passed) }))
        check(results.all { it.second })
    }
}

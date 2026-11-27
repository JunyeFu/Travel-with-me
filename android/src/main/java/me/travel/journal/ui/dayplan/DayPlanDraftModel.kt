package me.travel.journal.ui.dayplan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.MutationResult
import me.travel.journal.services.*
import org.json.JSONArray
import org.json.JSONObject

enum class DayPlanPageKind { overview, boundaries, place, stay, transport }
private data class PlaceSearch(val key: DayPlanKey, val target: DayPointTarget, val input: AmapPlaceInput)
private data class PlaceResolve(val key: DayPlanKey, val target: DayPointTarget, val candidate: AmapPlace)
private class DaySession(val draft: DayScheduleDraft) {
    var boundary: DayBoundaryDraft? = null
    var page = DayPlanPageKind.overview
    var eventIndex = 0
    var legIndex = 0
}

/** Per-day fields survive rotation and SavedState restoration. Network calls are never replayed. */
class DayPlanDraftModel(private val saved: SavedStateHandle) : ViewModel() {
    private val sessions = mutableMapOf<DayPlanKey, DaySession>()
    private var actions: DayPlanActions? = null
    private var amap: AmapClient? = null
    private var current: DayPlanKey? = null
    private var watch: Job? = null
    private var saveJob: Job? = null
    private var workspaceGeneration = 0
    private var boundEntry: DayPlanPageKind? = null
    private val roads = mutableMapOf<DayLegKey, AmapRequestSlot<DayRoadTicket, AmapRoadFacts>>()
    private val roadCollectors = mutableMapOf<DayLegKey, Job>()
    private val search = AmapRequestSlot<PlaceSearch, List<AmapPlace>>(viewModelScope)
    private val resolve = AmapRequestSlot<PlaceResolve, AmapPlace>(viewModelScope)
    var snapshot by mutableStateOf<DayPlanSnapshot?>(null); private set
    var page by mutableStateOf(DayPlanPageKind.overview); private set
    var message by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var revision by mutableIntStateOf(0); private set
    var target by mutableStateOf<DayPointTarget?>(null); private set
    var query by mutableStateOf(""); private set
    var suggestions by mutableStateOf<AmapResult<List<AmapPlace>>>(AmapResult.Ready(emptyList())); private set
    var selectionStatus by mutableStateOf<Pair<AmapPlace, AmapResult<AmapPlace>>?>(null); private set

    init {
        viewModelScope.launch { search.state.collect { state ->
            val input = state.input
            if (input != null && input.key == current && input.target == target) suggestions = state.result
        } }
        viewModelScope.launch { resolve.state.collect { state ->
            val input = state.input
            if (input != null && input.key == current && input.target == target) {
                when (val result = state.result) {
                    is AmapResult.Ready -> actions?.let { acceptPoint(it.newPlace(result.value)) }
                    else -> selectionStatus = input.candidate to result
                }
            }
        } }
    }
    private fun session() = current?.let { sessions[it] }
    // Observe the draft in its actual field/pager composition, including strongly skipped children.
    fun draft(): DayScheduleDraft? { revision; return session()?.draft }
    fun boundary(): DayBoundaryDraft? { revision; return session()?.boundary }
    fun eventIndex(): Int { revision; return session()?.eventIndex ?: 0 }
    fun legIndex(): Int { revision; return session()?.legIndex ?: 0 }
    fun hasEdits(): Boolean = draft()?.let { it.eventEdits.isNotEmpty() || it.legEdits.isNotEmpty() || it.roads.isNotEmpty() } == true

    fun bind(value: DayPlanActions, client: AmapClient, key: DayPlanKey, entry: DayPlanPageKind = DayPlanPageKind.overview) {
        if (current == key && actions === value) {
            refresh()
            if (boundEntry != entry) {
                boundEntry = entry
                if (entry == DayPlanPageKind.boundaries) openBoundaries() else navigate(entry)
            }
            return
        }
        stopQueries(); watch?.cancel()
        actions = value; amap = client; current = key; boundEntry = entry
        val session = sessions.getOrPut(key) { restore(key) }
        page = session.page
        // A restored point-selection page has no automatic network operation or unbound target.
        if (page == DayPlanPageKind.place) { page = DayPlanPageKind.boundaries; session.page = page }
        target = null; query = ""; message = ""
        refresh()
        if (entry == DayPlanPageKind.boundaries && session.boundary == null) openBoundaries()
        else if (session.page == DayPlanPageKind.overview && entry != DayPlanPageKind.overview) navigate(entry)
        watch = viewModelScope.launch { value.workspace.raw.collect { refresh() } }
    }
    fun refresh() {
        val key = current ?: return
        val client = actions ?: return
        val source = client.snapshot(key)
        snapshot = source?.let { client.project(it, session()!!.draft) }
        val view = snapshot
        roads.forEach { (_, slot) ->
            val ticket = slot.state.value.input
            if (ticket != null && (view == null || !client.accepts(view, ticket))) slot.cancel()
        }
        if (view == null) { stopQueries(); message = "该日期已不存在，请返回选择具体日期" }
        revision++
    }
    fun navigate(destination: DayPlanPageKind) {
        if (busy) return
        stopQueries(); cancelSearch()
        session()?.page = destination; page = destination; message = ""; persist()
    }
    /** Date switches from the stay tab keep each day's edits and choose that same tab. */
    fun prepareStayDate(key: DayPlanKey) {
        val session = sessions.getOrPut(key) { restore(key) }
        session.page = DayPlanPageKind.stay
        persist(key, session)
    }
    fun openBoundaries() {
        val source = current?.let { actions?.snapshot(it) } ?: return
        val value = actions!!.boundaries(source)
        session()!!.boundary = DayBoundaryDraft(value, value)
        navigate(DayPlanPageKind.boundaries)
    }
    fun editBoundary(value: DayBoundaryInput) {
        if (busy) return
        val session = session() ?: return
        session.boundary = session.boundary?.copy(value = value)
        message = ""; changed()
    }
    fun choosePoint(value: DayPointTarget) {
        navigate(DayPlanPageKind.place); target = value; query = ""
    }
    fun cancelPoint() { cancelSearch(); target = null; navigate(DayPlanPageKind.boundaries) }
    fun acceptPoint(place: DayPlace) {
        val boundary = boundary()?.value ?: return
        when (target) {
            DayPointTarget.start -> editBoundary(boundary.copy(start = place))
            DayPointTarget.end -> editBoundary(boundary.copy(end = place))
            null -> return
        }
        cancelPoint()
    }
    fun searchText(value: String) {
        cancelSearch(); query = value
    }
    fun searchPlaces() {
        val key = current ?: return
        val target = target ?: return
        val client = amap ?: return
        val input = PlaceSearch(key, target, AmapPlaceInput(query, snapshot?.trip?.optString("city").orEmpty()))
        search.submit(input) { client.suggestPlaces(it.input) }
    }
    fun resolvePlace(place: AmapPlace) {
        val key = current ?: return
        val target = target ?: return
        val client = amap ?: return
        resolve.submit(PlaceResolve(key, target, place)) { client.resolvePlace(it.candidate) }
    }
    fun moveEvent(delta: Int) {
        val session = session() ?: return
        session.eventIndex = (session.eventIndex + delta).coerceIn(0, (snapshot?.day?.getJSONArray("events")?.length()?.minus(1) ?: 0).coerceAtLeast(0))
        changed()
    }
    fun moveLeg(delta: Int) {
        val session = session() ?: return
        session.legIndex = (session.legIndex + delta).coerceIn(0, (snapshot?.let { actions?.legs(it)?.size }?.minus(1) ?: 0).coerceAtLeast(0))
        changed()
    }
    /** An explicit event transport slot selects its outgoing leg in the current projected day. */
    fun focusTransportFromEvent(eventId: String): DayLegKey? = focusTransport { it.from == eventId }
    fun focusTransportLeg(leg: DayLegKey): DayLegKey? = focusTransport { it == leg }

    private fun focusTransport(matches: (DayLegKey) -> Boolean): DayLegKey? {
        refresh()
        val client = actions ?: return null
        val legs = snapshot?.let(client::legs).orEmpty()
        val index = legs.indexOfFirst { matches(client.legKey(it)) }
        session()?.legIndex = index
        navigate(DayPlanPageKind.transport)
        changed()
        if (index < 0) message = "原路段已不存在，请返回重新选择"
        return legs.getOrNull(index)?.let(client::legKey)
    }
    fun visit(id: String, bound: String, text: String) { if (!busy) { draft()?.visit(id, bound, text); changed() } }
    fun appointment(id: String, text: String, nextDay: Boolean, enabled: Boolean = text.isNotBlank()) {
        if (!busy) { draft()?.appointment(id, text, nextDay, enabled); changed() }
    }
    fun mode(leg: DayLegKey, mode: String) { if (!busy) { draft()?.mode(leg, mode); refresh(); changed() } }
    fun preference(leg: DayLegKey, value: String) { if (!busy) { draft()?.preference(leg, value); refresh(); changed() } }
    fun confirmTransport(leg: DayLegKey) { if (!busy) { draft()?.confirmTransport(leg); refresh(); changed() } }

    /** Explicit user action; each complete input owns a cancellable C02 slot. */
    fun queryRoads() {
        if (busy) return
        val view = snapshot ?: return
        val client = actions ?: return
        client.legs(view).filter { !realRoad(it) }.forEach { queryRoad(client.ticket(view, it)) }
    }
    private fun queryRoad(ticket: DayRoadTicket) {
        val client = amap ?: return
        val draft = draft() ?: return
        val slot = roads.getOrPut(ticket.leg) { AmapRequestSlot(viewModelScope) }
        if (roadCollectors[ticket.leg] == null) roadCollectors[ticket.leg] = viewModelScope.launch {
            slot.state.collect { state ->
                val input = state.input ?: return@collect
                val currentView = current?.let { actions?.snapshot(it) }?.let { actions!!.project(it, draft) }
                if (current == input.key && currentView != null && actions!!.accepts(currentView, input)) {
                    draft.roads[input] = state.result
                    refresh(); changed()
                }
            }
        }
        slot.submit(ticket) { client.queryRoad(it.input) }
    }
    fun saveBoundary(done: () -> Unit = {}) {
        val key = current ?: return
        val draft = boundary() ?: return
        val client = actions ?: return
        save({ client.saveBoundaries(key, draft) }) {
            session()?.boundary = null; navigate(DayPlanPageKind.overview); done()
        }
    }
    fun saveSchedule(done: () -> Unit = {}) {
        val draft = draft() ?: return
        val client = actions ?: return
        stopQueries()
        save({ client.saveSchedule(draft) }) {
            session()?.let { sessions[draft.key] = DaySession(DayScheduleDraft(draft.key)) }
            navigate(DayPlanPageKind.overview)
            done()
        }
    }
    private fun save(write: () -> MutationResult, done: () -> Unit) {
        if (busy) return
        val requested = current
        val owner = actions
        val generation = workspaceGeneration
        busy = true
        saveJob = viewModelScope.launch {
            val result = try { withContext(Dispatchers.IO) { write() } }
                finally { if (workspaceGeneration == generation) busy = false }
            if (workspaceGeneration != generation || current != requested || actions !== owner) return@launch
            if (result.accepted) { refresh(); done(); persist() }
            else message = result.message.ifBlank { "保存失败或日程已变化，草稿仍保留；请核对后重试" }
        }
    }
    /** True at the overview so the root can return to the exact source route. */
    fun back(): Boolean {
        if (busy) return false
        when (page) {
            DayPlanPageKind.place -> cancelPoint()
            DayPlanPageKind.boundaries -> { session()?.boundary = null; navigate(DayPlanPageKind.overview) }
            DayPlanPageKind.stay, DayPlanPageKind.transport -> navigate(DayPlanPageKind.overview)
            DayPlanPageKind.overview -> { stopQueries(); cancelSearch(); persist(); return true }
        }
        return false
    }
    fun stopQueries() {
        roadCollectors.values.forEach(Job::cancel); roadCollectors.clear()
        roads.values.forEach { slot ->
            val input = slot.state.value.input
            if (input != null && slot.state.value.result == AmapResult.Pending) draft()?.roads?.set(input, AmapResult.Cancelled)
            slot.cancel()
        }
        roads.clear()
        revision++
    }
    fun release() { stopQueries(); cancelSearch(); persist(); watch?.cancel(); current = null; boundEntry = null; snapshot = null; page = DayPlanPageKind.overview }
    /** Only the root's successful whole-workspace replacement calls this; cancellation/rotation do not. */
    fun resetForWorkspaceReplacement() {
        workspaceGeneration++
        saveJob?.cancel(); saveJob = null
        release()
        sessions.clear()
        saved.keys().filter { it.startsWith("day-draft:") }.forEach { saved.remove<Any?>(it) }
        actions = null; amap = null; busy = false; message = ""; target = null; query = ""
    }
    private fun cancelSearch() { search.clear(); resolve.clear(); suggestions = AmapResult.Ready(emptyList()); selectionStatus = null }
    private fun changed() { revision++; persist() }
    private fun savedKey(key: DayPlanKey) = "day-draft:" + JSONArray(listOf(key.tripId, key.dayId)).toString()
    private fun persist() {
        val key = current ?: return
        val session = session() ?: return
        persist(key, session)
    }
    private fun persist(key: DayPlanKey, session: DaySession) {
        val eventEdits = JSONObject().apply { session.draft.eventEdits.forEach { (id, edit) -> put(id, obj("values" to edit.values, "visit" to edit.visit)) } }
        val legEdits = JSONArray(session.draft.legEdits.map { (key, fields) -> obj("from" to key.from, "to" to key.to, "fields" to fields) })
        saved[savedKey(key)] = obj("page" to session.page.name, "eventIndex" to session.eventIndex, "legIndex" to session.legIndex,
            "events" to eventEdits, "legs" to legEdits).also { root -> session.boundary?.let {
                root.put("original", boundaryJson(it.original)).put("boundary", boundaryJson(it.value))
            } }.toString()
    }
    private fun restore(key: DayPlanKey): DaySession {
        val session = DaySession(DayScheduleDraft(key))
        val text = saved.get<String>(savedKey(key)) ?: return session
        val root = JSONObject(text)
        session.page = DayPlanPageKind.valueOf(root.getString("page"))
        session.eventIndex = root.getInt("eventIndex"); session.legIndex = root.getInt("legIndex")
        val events = root.getJSONObject("events")
        events.keys().forEach { id -> events.getJSONObject(id).let { session.draft.eventEdits[id] = DayEventTimeEdit(it.getJSONObject("values"), it.getJSONObject("visit")) } }
        objects(root.getJSONArray("legs")).forEach { session.draft.legEdits[DayLegKey(it.getString("from"), it.getString("to"))] = it.getJSONObject("fields") }
        root.optJSONObject("boundary")?.let { session.boundary = DayBoundaryDraft(boundaryValue(root.getJSONObject("original")), boundaryValue(it)) }
        return session
    }
    private fun boundaryJson(value: DayBoundaryInput): JSONObject {
        fun place(p: DayPlace?) = p?.let { obj("id" to it.id, "data" to it.data, "new" to it.isNew) }
        return obj("start" to place(value.start), "departure" to value.departure, "departureNextDay" to value.departureNextDay,
            "end" to place(value.end), "deadline" to value.deadline, "deadlineNextDay" to value.deadlineNextDay,
            "departureDate" to value.departureDate?.toString(), "deadlineDate" to value.deadlineDate?.toString())
    }
    private fun boundaryValue(root: JSONObject): DayBoundaryInput {
        fun place(key: String) = root.optJSONObject(key)?.let { DayPlace(it.getString("id"), it.getString("data"), it.getBoolean("new")) }
        return DayBoundaryInput(place("start"), root.getString("departure"), root.getBoolean("departureNextDay"),
            place("end"), root.getString("deadline"), root.getBoolean("deadlineNextDay"),
            readBoundaryDate(root.optString("departureDate")), readBoundaryDate(root.optString("deadlineDate")))
    }
}

fun realRoad(leg: JSONObject): Boolean = leg.optString("mode") in modes && leg.optString("queryState") !in listOf("changed", "pending", "cancelled", "failed") &&
    leg.optString("transitPreference") != "subway" && leg.optJSONObject("estimate")?.let {
        it.optString("status") == "real" && jsonNumber(it.opt("seconds"))?.let { seconds -> seconds >= 0 } == true
    } == true

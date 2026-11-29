package me.travel.journal.ui.itinerary

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle
import kotlinx.coroutines.launch
import me.travel.journal.*
import me.travel.journal.application.EventEdit
import me.travel.journal.application.WorkspaceActions
import me.travel.journal.data.*
import me.travel.journal.services.*
import org.json.JSONObject

enum class DetailOrigin { H01, M02 }
data class ActivityRef(val tripId: String, val dayId: String, val eventId: String, val detailOrigin: DetailOrigin = DetailOrigin.H01)
enum class ItineraryPage { H01, D_SHOW, D_EDIT, E04, A_ICONS, A_CUSTOM, A_SEARCH, A_TIME, A_APPOINTMENT, A_MENU, A_ADD, A_TEXT, A_NOTE, A_STAY }
enum class IconTarget { activity, custom }
enum class CustomEditField { NAME, CONTENT }
enum class TimeCaller { activity, appointment }
data class LocatedActivity(val dayId: String, val event: JSONObject)

data class ActivityForm(
    val tripId: String, val eventId: String?, val sourceDayId: String, val dayId: String,
    val anchorId: String?, val origin: DetailOrigin, val original: String,
    val title: String, val note: String, val icon: String, val slot: String,
    val placeName: String, val originalPlaceName: String, val location: String? = null,
    val minimum: String, val maximum: String, val fixedEnabled: Boolean, val fixedMinute: Double?,
)
data class CustomForm(val tripId: String, val eventId: String, val id: String, val icon: String, val name: String, val value: String)
data class ActivityTimeForm(val caller: TimeCaller, val dayId: String, val start: Double?, val end: Double?)
data class AppointmentForm(val enabled: Boolean, val minute: Double?)

/** Draft fields and entity IDs only. Workspace/presentation remain the two official stores. */
class ItineraryViewModel(
    private val saved: SavedStateHandle,
    val actions: WorkspaceActions,
    val presentation: PresentationStore,
    private val places: AmapClient,
) : ViewModel() {
    val workspace = actions.store.raw
    val extensions = presentation.raw
    var page by mutableStateOf(ItineraryPage.H01); private set
    var target by mutableStateOf<ActivityRef?>(null); private set
    var form by mutableStateOf<ActivityForm?>(null); private set
    var custom by mutableStateOf<CustomForm?>(null); private set
    var customEditorField by mutableStateOf<CustomEditField?>(null); private set
    var time by mutableStateOf<ActivityTimeForm?>(null); private set
    var appointment by mutableStateOf<AppointmentForm?>(null); private set
    var message by mutableStateOf(""); private set
    var query by mutableStateOf(""); private set
    var addDayId by mutableStateOf<String?>(null); private set
    var addTripId by mutableStateOf(""); private set
    var addAnchorId by mutableStateOf<String?>(null); private set
    var deleteConfirmation by mutableStateOf(false); private set
    private var iconTarget = IconTarget.custom
    private var iconReturn = ItineraryPage.D_SHOW
    private var discardCustomOnIconCancel = false
    private var searchReturn = ItineraryPage.E04
    private var editorReturn = ItineraryPage.D_SHOW
    private var menuReturn = ItineraryPage.H01
    private var addReturn = ItineraryPage.H01
    private var addOrigin = DetailOrigin.H01
    val suggestions = AmapRequestSlot<AmapPlaceInput, List<AmapPlace>>(viewModelScope)
    val resolution = AmapRequestSlot<AmapPlace, AmapPlace>(viewModelScope)

    init {
        saved.get<Bundle>("itinerary")?.let(::restore)
        viewModelScope.launch {
            resolution.state.collect { state ->
                val result = state.result
                if (page == ItineraryPage.A_SEARCH && result is AmapResult.Ready) {
                    val selected = result.value
                    if (selected.coordinate == null) message = "这个地点还没有核实坐标，请换一个候选或保留原始名称"
                    else form?.let { current ->
                        updateForm { current.copy(placeName = selected.name, location = selected.location().toString(),
                            title = if (current.eventId == null && current.title.isBlank()) selected.name else current.title) }
                        suggestions.clear(); resolution.clear(); page = ItineraryPage.E04; rememberState()
                    }
                }
            }
        }
    }

    fun trip(tripId: String): JSONObject? = actions.store.snapshot()?.getJSONArray("trips")?.let(::objects)
        ?.find { it.getString("id") == tripId }
    fun locate(tripId: String, eventId: String): LocatedActivity? {
        val trip = trip(tripId) ?: return null
        objects(trip.getJSONArray("days")).forEach { day ->
            objects(day.getJSONArray("events")).find { it.getString("id") == eventId }?.let { return LocatedActivity(day.getString("id"), it) }
        }
        return objects(trip.getJSONArray("unscheduled")).find { it.getString("id") == eventId }?.let { LocatedActivity("", it) }
    }
    fun currentActivity(): LocatedActivity? = target?.let { locate(it.tripId, it.eventId) }
    fun openDetail(ref: ActivityRef) {
        cancelRequests(); target = ref; custom = null; form = null; page = ItineraryPage.D_SHOW
        customEditorField = null
        message = if (locate(ref.tripId, ref.eventId) == null) "该活动已不存在，请返回来源页面" else ""
        rememberState()
    }
    fun openMenu(ref: ActivityRef, returnPage: ItineraryPage = ItineraryPage.H01) {
        target = ref; menuReturn = returnPage; page = ItineraryPage.A_MENU; message = ""; rememberState()
    }
    fun beginAdd(tripId: String, dayId: String?, afterEventId: String? = null,
        origin: DetailOrigin = DetailOrigin.H01, returnPage: ItineraryPage = ItineraryPage.H01) {
        cancelRequests(); form = null; custom = null; addTripId = tripId; addDayId = dayId; addAnchorId = afterEventId
        addOrigin = origin; addReturn = returnPage
        page = ItineraryPage.A_ADD; message = ""; rememberState()
    }
    fun addAfterCurrent() {
        val ref = target ?: return
        val actual = locate(ref.tripId, ref.eventId) ?: run { fail("该活动已不存在"); return }
        beginAdd(ref.tripId, actual.dayId, ref.eventId, ref.detailOrigin, menuReturn)
    }
    fun selectAddDay(dayId: String) { if (addDayId != dayId) addAnchorId = null; addDayId = dayId; rememberState() }
    fun startManual(): Boolean {
        val selectedDay = addDayId ?: return fail("请先选择具体日期或未排期")
        form = ActivityForm(tripId = addTripId, eventId = null, sourceDayId = selectedDay, dayId = selectedDay,
            anchorId = addAnchorId, origin = addOrigin, original = "{}", title = "", note = "", icon = "place", slot = "",
            placeName = "", originalPlaceName = "", minimum = "", maximum = "", fixedEnabled = false, fixedMinute = null)
        editorReturn = ItineraryPage.A_ADD; page = ItineraryPage.E04; message = ""; rememberState(); return true
    }
    fun editCurrent() {
        val ref = target ?: return
        val located = locate(ref.tripId, ref.eventId) ?: run { fail("该活动已不存在"); return }
        val event = located.event
        val locationName = trip(ref.tripId)?.getJSONObject("locations")?.optJSONObject(event.optString("locationId"))?.optString("name").orEmpty()
        val original = JSONObject()
        listOf("title", "note", "icon", "timeSlot", "visit", "fixedStart").forEach { if (event.has(it)) original.put(it, event.get(it)) }
        form = ActivityForm(ref.tripId, ref.eventId, located.dayId, located.dayId, null, ref.detailOrigin, original.toString(),
            event.title(), event.optString("note"), event.optString("icon", "place"), event.optString("timeSlot"), locationName, locationName,
            minimum = numberText(event.optJSONObject("visit")?.opt("min")), maximum = numberText(event.optJSONObject("visit")?.opt("max")),
            fixedEnabled = jsonNumber(event.opt("fixedStart")) != null, fixedMinute = jsonNumber(event.opt("fixedStart")))
        editorReturn = page; page = ItineraryPage.E04; message = ""; rememberState()
    }
    fun updateForm(change: (ActivityForm) -> ActivityForm) { form = form?.let(change); message = ""; rememberState() }
    fun openActivityName() {
        page = ItineraryPage.A_TEXT
        rememberState()
    }
    fun finishActivityName(name: String) = finishActivityField { it.copy(title = name) }
    fun openActivityNote() { page = ItineraryPage.A_NOTE; rememberState() }
    fun openActivityDuration() { page = ItineraryPage.A_STAY; rememberState() }
    fun finishActivityNote(note: String) = finishActivityField { it.copy(note = note) }
    fun finishActivityDuration(minimum: String, maximum: String) =
        finishActivityField { it.copy(minimum = minimum, maximum = maximum) }

    private fun finishActivityField(change: (ActivityForm) -> ActivityForm) {
        updateForm(change)
        page = ItineraryPage.E04
        rememberState()
    }
    fun chooseFormDay(id: String) = updateForm { it.copy(dayId = id, anchorId = it.anchorId.takeIf { _ -> id == it.sourceDayId }) }
    fun saveActivity(): MutationResult {
        val draft = form ?: return MutationResult(MutationStatus.unchanged)
        if (draft.title.isBlank()) return failed("请填写活动名称")
        fun duration(text: String) = text.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
        val minimum = duration(draft.minimum)
        val maximum = duration(draft.maximum)
        if ((draft.minimum.isNotBlank() && minimum == null) || (draft.maximum.isNotBlank() && maximum == null) ||
            (minimum != null && maximum != null && maximum < minimum)) return failed("请检查停留时长：上限不能小于下限")
        if (draft.fixedEnabled && draft.fixedMinute == null) return failed("请选择固定到达时间")
        val before = JSONObject(draft.original)
        val fields = JSONObject()
        fun field(key: String, value: String) {
            val original = if (key == "icon") before.optString(key, "place") else before.optString(key)
            if (draft.eventId == null || value != original) fields.put(key, value)
        }
        field("title", draft.title); field("note", draft.note); field("icon", draft.icon); field("timeSlot", draft.slot)
        val priorVisit = before.optJSONObject("visit")
        if (minimum != jsonNumber(priorVisit?.opt("min")) || maximum != jsonNumber(priorVisit?.opt("max"))) {
            fields.put("visit", if (minimum == null && maximum == null) JSONObject.NULL else
                JSONObject(priorVisit?.toString() ?: "{}").put("min", minimum ?: JSONObject.NULL)
                    .put("max", maximum ?: JSONObject.NULL).put("source", "user"))
        }
        val fixed = draft.fixedMinute.takeIf { draft.fixedEnabled }
        if (fixed != jsonNumber(before.opt("fixedStart"))) fields.put("fixedStart", fixed ?: JSONObject.NULL)
        val source = draft.eventId?.let { locate(draft.tripId, it) }
        if (draft.eventId != null && source == null) return failed("该活动已不存在，草稿已保留", MutationStatus.missing_entity)
        val sourceDay = source?.dayId ?: draft.sourceDayId
        val destination = draft.dayId.takeIf { it != draft.sourceDayId }
        val location = draft.location?.let(::JSONObject) ?: if (draft.placeName != draft.originalPlaceName)
            obj("name" to draft.placeName, "query" to draft.placeName, "resolved" to false) else null
        val result = actions.saveEvent(draft.tripId, EventEdit(sourceDay, draft.eventId, fields, destination, location,
            insertAfterEventId = draft.anchorId.takeIf { draft.eventId == null }))
        message = result.message
        if (result.accepted) {
            target = ActivityRef(draft.tripId, destination ?: sourceDay, checkNotNull(result.entityId), draft.origin)
            form = null; page = ItineraryPage.D_SHOW
        }
        rememberState(); return result
    }

    fun openCustom(infoId: String, fullPage: Boolean = false) {
        val ref = target ?: return
        if (custom != null && custom?.id != infoId && !commitCustom().accepted) return
        val info = presentation.customInfo(ref.tripId, ref.eventId).find { it.getString("id") == infoId } ?: return
        custom = CustomForm(ref.tripId, ref.eventId, infoId, info.optString("iconId", "note"), info.getString("name"), info.optString("value"))
        customEditorField = null
        page = if (fullPage) ItineraryPage.A_CUSTOM else ItineraryPage.D_EDIT; message = ""; rememberState()
    }
    fun openCustomEditor(field: CustomEditField) {
        if (page != ItineraryPage.D_EDIT || custom == null) return
        customEditorField = field
        page = ItineraryPage.A_CUSTOM
        rememberState()
    }
    fun addCustom() {
        val ref = target ?: return
        if (custom != null && !commitCustom().accepted) return
        custom = CustomForm(ref.tripId, ref.eventId, uid(), "note", "", "")
        iconTarget = IconTarget.custom; iconReturn = ItineraryPage.D_EDIT; discardCustomOnIconCancel = true
        page = ItineraryPage.A_ICONS; message = ""; rememberState()
    }
    fun updateCustom(change: (CustomForm) -> CustomForm) { custom = custom?.let(change); message = ""; rememberState() }
    fun commitCustom(): MutationResult {
        val draft = custom ?: return MutationResult(MutationStatus.unchanged)
        val result = actions.upsertCustomInfo(draft.tripId, draft.eventId, CustomInfo(draft.id, draft.icon, draft.name, draft.value))
        message = result.message.ifBlank { if (!result.accepted) "详情未保存，输入已保留" else "" }
        if (result.accepted) { custom = null; customEditorField = null; page = ItineraryPage.D_SHOW }
        rememberState(); return result
    }
    fun openIcons(target: IconTarget) {
        iconTarget = target; iconReturn = page; discardCustomOnIconCancel = false; page = ItineraryPage.A_ICONS; rememberState()
    }
    fun selectedIcon(): String = if (iconTarget == IconTarget.activity) form?.icon.orEmpty() else custom?.icon.orEmpty()
    fun availableIcons(): List<ItineraryIcon> = if (iconTarget == IconTarget.custom) ItineraryIcons.customItems else ItineraryIcons.items
    fun chooseIcon(id: String) {
        if (id !in ItineraryIcons.items.map { it.id }) return
        if (iconTarget == IconTarget.activity) updateForm { it.copy(icon = id) } else updateCustom { it.copy(icon = id) }
        discardCustomOnIconCancel = false; page = iconReturn; rememberState()
    }

    fun openSearch(fromAdd: Boolean = false): Boolean {
        if (fromAdd && !startManual()) return false
        if (form == null) return false
        searchReturn = if (fromAdd) ItineraryPage.A_ADD else ItineraryPage.E04
        cancelRequests(); query = form!!.placeName; page = ItineraryPage.A_SEARCH; message = ""; rememberState(); return true
    }
    fun search(value: String) {
        query = value; resolution.clear(); message = ""
        if (value.isBlank()) suggestions.clear() else suggestions.submit(AmapPlaceInput(value, trip(form!!.tripId)?.optString("city").orEmpty()), places::suggestPlaces)
        rememberState()
    }
    fun resolve(place: AmapPlace) { resolution.submit(place, places::resolvePlace) }
    fun useUnmatchedName() {
        if (query.isBlank()) { fail("请先输入地点名称"); return }
        val value = query
        updateForm { it.copy(placeName = value, location = obj("name" to value, "query" to value, "resolved" to false).toString(),
            title = if (it.eventId == null && it.title.isBlank()) value else it.title) }
        cancelRequests(); page = ItineraryPage.E04; rememberState()
    }
    fun clearSearch() { query = ""; cancelRequests(); rememberState() }
    fun cancelPlaceRequest() { suggestions.cancel(); resolution.cancel() }
    private fun cancelRequests() { suggestions.clear(); resolution.clear() }

    /** Called only after a successful whole-workspace replacement, including replacement with the same IDs. */
    fun workspaceReplaced() {
        cancelRequests()
        page = ItineraryPage.H01; target = null; form = null; custom = null; time = null; appointment = null
        customEditorField = null
        message = ""; query = ""; addTripId = ""; addDayId = null; addAnchorId = null; deleteConfirmation = false
        iconTarget = IconTarget.custom; iconReturn = ItineraryPage.D_SHOW; discardCustomOnIconCancel = false
        searchReturn = ItineraryPage.E04; editorReturn = ItineraryPage.D_SHOW; menuReturn = ItineraryPage.H01
        addReturn = ItineraryPage.H01; addOrigin = DetailOrigin.H01
        saved.remove<Bundle>("itinerary")
    }

    fun openTime(caller: TimeCaller) {
        val draft = form ?: return
        val start = if (caller == TimeCaller.appointment) appointment?.minute else draft.fixedMinute.takeIf { draft.fixedEnabled }
        val exact = jsonNumber(draft.minimum.toDoubleOrNull())?.takeIf { it >= 0 && it == jsonNumber(draft.maximum.toDoubleOrNull()) }
        time = ActivityTimeForm(caller, draft.dayId, start, if (caller == TimeCaller.activity && start != null && exact != null) start + exact else null)
        page = ItineraryPage.A_TIME; message = ""; rememberState()
    }
    fun updateTime(change: (ActivityTimeForm) -> ActivityTimeForm) { time = time?.let(change); message = ""; rememberState() }
    fun applyTimeDay() {
        val draft = time ?: return
        if (draft.caller != TimeCaller.activity) return
        time = null
        page = ItineraryPage.E04
        chooseFormDay(draft.dayId)
    }
    fun applyTime(): Boolean {
        val draft = time ?: return false
        val start = draft.start ?: return fail("请选择开始或到达时间")
        if (draft.caller == TimeCaller.appointment) {
            appointment = appointment?.copy(minute = start); page = ItineraryPage.A_APPOINTMENT
        } else {
            val end = draft.end ?: return fail("请选择结束时间")
            if (end <= start || end >= 2880) return fail("结束须晚于开始；跨午夜请明确选择次日")
            updateForm { it.copy(dayId = draft.dayId, anchorId = it.anchorId.takeIf { _ -> draft.dayId == it.sourceDayId },
                fixedEnabled = true, fixedMinute = start, minimum = numberText(end - start), maximum = numberText(end - start)) }
            page = ItineraryPage.E04
        }
        time = null; rememberState(); return true
    }
    fun openAppointment() { form?.let { appointment = AppointmentForm(it.fixedEnabled, it.fixedMinute) }; page = ItineraryPage.A_APPOINTMENT; rememberState() }
    fun updateAppointment(change: (AppointmentForm) -> AppointmentForm) { appointment = appointment?.let(change); rememberState() }
    fun applyAppointment(): Boolean {
        val draft = appointment ?: return false
        if (draft.enabled && draft.minute == null) return fail("请选择固定到达时间")
        updateForm { it.copy(fixedEnabled = draft.enabled, fixedMinute = draft.minute) }
        appointment = null; page = ItineraryPage.E04; rememberState(); return true
    }
    fun createDate(label: String): MutationResult {
        val id = form?.tripId ?: addTripId
        val result = actions.addDay(id, label)
        message = result.message
        if (result.accepted) result.entityId?.let { dayId ->
            if (time != null) updateTime { it.copy(dayId = dayId) }
            else if (form != null) chooseFormDay(dayId) else selectAddDay(dayId)
        }
        rememberState(); return result
    }
    fun requestDelete() { deleteConfirmation = true; rememberState() }
    fun cancelDelete() { deleteConfirmation = false; rememberState() }
    fun deleteActivity(): MutationResult {
        val ref = target ?: return MutationResult(MutationStatus.missing_entity)
        val actual = locate(ref.tripId, ref.eventId) ?: return failed("该活动已不存在", MutationStatus.missing_entity)
        val result = actions.removeEvent(ref.tripId, actual.dayId, ref.eventId)
        message = result.message
        if (result.accepted) { target = null; form = null; custom = null; deleteConfirmation = false; page = ItineraryPage.H01 }
        rememberState(); return result
    }
    fun shift(delta: Int): MutationResult {
        val ref = target ?: return MutationResult(MutationStatus.missing_entity)
        val actual = locate(ref.tripId, ref.eventId) ?: return failed("该活动已不存在", MutationStatus.missing_entity)
        val result = actions.shiftEvent(ref.tripId, actual.dayId, ref.eventId, delta)
        message = result.message
        if (result.accepted && page == ItineraryPage.A_MENU) page = menuReturn
        rememberState(); return result
    }
    fun dismissMissing(): DetailOrigin {
        val origin = target?.detailOrigin ?: form?.origin ?: DetailOrigin.H01
        cancelRequests(); target = null; form = null; custom = null; page = ItineraryPage.H01; message = ""
        rememberState(); return origin
    }
    fun back(): DetailOrigin? {
        val origin = target?.detailOrigin ?: form?.origin ?: DetailOrigin.H01
        when (page) {
            ItineraryPage.A_ICONS -> {
                page = iconReturn
                if (discardCustomOnIconCancel) { custom = null; page = ItineraryPage.D_SHOW }
                discardCustomOnIconCancel = false
            }
            ItineraryPage.A_CUSTOM -> {
                val callingRow = custom?.id.takeIf { customEditorField != null }
                custom = null; customEditorField = null; page = ItineraryPage.D_SHOW
                if (callingRow != null) openCustom(callingRow)
            }
            ItineraryPage.D_EDIT -> { custom = null; page = ItineraryPage.D_SHOW }
            ItineraryPage.A_SEARCH -> { cancelRequests(); page = searchReturn; if (searchReturn == ItineraryPage.A_ADD) form = null }
            ItineraryPage.A_TIME -> { page = if (time?.caller == TimeCaller.appointment) ItineraryPage.A_APPOINTMENT else ItineraryPage.E04; time = null }
            ItineraryPage.A_APPOINTMENT -> { appointment = null; page = ItineraryPage.E04 }
            ItineraryPage.A_TEXT, ItineraryPage.A_NOTE, ItineraryPage.A_STAY -> page = ItineraryPage.E04
            ItineraryPage.E04 -> { form = null; page = editorReturn }
            ItineraryPage.A_MENU -> page = menuReturn
            ItineraryPage.A_ADD -> { form = null; page = addReturn }
            ItineraryPage.D_SHOW -> { page = ItineraryPage.H01; target = null; rememberState(); return origin }
            ItineraryPage.H01 -> return null
        }
        message = ""; rememberState(); return null
    }
    private fun fail(text: String): Boolean { message = text; rememberState(); return false }
    private fun failed(text: String, status: MutationStatus = MutationStatus.invalid_input): MutationResult {
        fail(text); return MutationResult(status, text)
    }

    private fun rememberState() {
        saved["itinerary"] = Bundle().apply {
            putString("page", page.name); putString("message", message); putString("query", query)
            putString("addTrip", addTripId); putString("addDay", addDayId); putString("anchor", addAnchorId)
            putString("iconTarget", iconTarget.name); putString("iconReturn", iconReturn.name)
            putString("customEditorField", customEditorField?.name)
            putBoolean("discardCustomOnIconCancel", discardCustomOnIconCancel)
            putString("searchReturn", searchReturn.name); putString("editorReturn", editorReturn.name); putString("menuReturn", menuReturn.name)
            putString("addReturn", addReturn.name); putString("addOrigin", addOrigin.name)
            putBoolean("delete", deleteConfirmation)
            target?.let { putBundle("target", Bundle().apply { putString("trip", it.tripId); putString("day", it.dayId); putString("event", it.eventId); putString("origin", it.detailOrigin.name) }) }
            form?.let { f -> putBundle("form", Bundle().apply {
                putString("trip", f.tripId); putString("event", f.eventId); putString("sourceDay", f.sourceDayId); putString("day", f.dayId)
                putString("anchor", f.anchorId); putString("origin", f.origin.name); putString("original", f.original)
                putString("title", f.title); putString("note", f.note); putString("icon", f.icon); putString("slot", f.slot)
                putString("place", f.placeName); putString("originalPlace", f.originalPlaceName); putString("location", f.location)
                putString("min", f.minimum); putString("max", f.maximum); putBoolean("fixed", f.fixedEnabled); putString("minute", f.fixedMinute?.toString())
            }) }
            custom?.let { c -> putBundle("custom", Bundle().apply { putString("trip", c.tripId); putString("event", c.eventId); putString("id", c.id)
                putString("icon", c.icon); putString("name", c.name); putString("value", c.value) }) }
            time?.let { t -> putBundle("time", Bundle().apply { putString("caller", t.caller.name); putString("day", t.dayId)
                putString("start", t.start?.toString()); putString("end", t.end?.toString()) }) }
            appointment?.let { a -> putBundle("appointment", Bundle().apply { putBoolean("enabled", a.enabled); putString("minute", a.minute?.toString()) }) }
        }
    }
    private fun restore(state: Bundle) {
        page = ItineraryPage.valueOf(state.getString("page")!!); message = state.getString("message")!!; query = state.getString("query")!!
        addTripId = state.getString("addTrip")!!; addDayId = state.getString("addDay"); addAnchorId = state.getString("anchor")
        iconTarget = IconTarget.valueOf(state.getString("iconTarget")!!); iconReturn = ItineraryPage.valueOf(state.getString("iconReturn")!!)
        customEditorField = state.getString("customEditorField")?.let(CustomEditField::valueOf)
        discardCustomOnIconCancel = state.getBoolean("discardCustomOnIconCancel")
        searchReturn = ItineraryPage.valueOf(state.getString("searchReturn")!!); editorReturn = ItineraryPage.valueOf(state.getString("editorReturn")!!)
        menuReturn = ItineraryPage.valueOf(state.getString("menuReturn")!!); deleteConfirmation = state.getBoolean("delete")
        addReturn = ItineraryPage.valueOf(state.getString("addReturn")!!); addOrigin = DetailOrigin.valueOf(state.getString("addOrigin")!!)
        state.getBundle("target")?.let { target = ActivityRef(it.getString("trip")!!, it.getString("day")!!, it.getString("event")!!, DetailOrigin.valueOf(it.getString("origin")!!)) }
        state.getBundle("form")?.let { f -> form = ActivityForm(f.getString("trip")!!, f.getString("event"), f.getString("sourceDay")!!,
            f.getString("day")!!, f.getString("anchor"), DetailOrigin.valueOf(f.getString("origin")!!), f.getString("original")!!,
            f.getString("title")!!, f.getString("note")!!, f.getString("icon")!!, f.getString("slot")!!, f.getString("place")!!,
            f.getString("originalPlace")!!, f.getString("location"), f.getString("min")!!, f.getString("max")!!, f.getBoolean("fixed"), f.getString("minute")?.toDouble()) }
        state.getBundle("custom")?.let { c -> custom = CustomForm(c.getString("trip")!!, c.getString("event")!!, c.getString("id")!!,
            c.getString("icon")!!, c.getString("name")!!, c.getString("value")!!) }
        state.getBundle("time")?.let { t -> time = ActivityTimeForm(TimeCaller.valueOf(t.getString("caller")!!), t.getString("day")!!,
            t.getString("start")?.toDouble(), t.getString("end")?.toDouble()) }
        state.getBundle("appointment")?.let { a -> appointment = AppointmentForm(a.getBoolean("enabled"), a.getString("minute")?.toDouble()) }
    }
    companion object {
        fun factory(actions: WorkspaceActions, presentation: PresentationStore, places: AmapClient) = viewModelFactory {
            initializer { ItineraryViewModel(createSavedStateHandle(), actions, presentation, places) }
        }
    }
}

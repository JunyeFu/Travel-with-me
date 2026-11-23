package me.travel.journal

import android.os.Bundle
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import org.json.JSONObject

class EventDraft private constructor(val sourceDayId: String, val original: JSONObject?, val originalLocation: JSONObject?) {
    constructor(t: JSONObject, e: JSONObject?, dayId: String) : this(dayId,
        e?.let { JSONObject(it.toString()) },
        t.getJSONObject("locations").optJSONObject(e?.optString("locationId").orEmpty())?.let { JSONObject(it.toString()) })
    private val e get() = original
    var title by mutableStateOf(e?.title().orEmpty())
    var note by mutableStateOf(e?.optString("note").orEmpty())
    var slot by mutableStateOf(e?.optString("timeSlot").orEmpty())
    var destinationDayId by mutableStateOf(sourceDayId)
    var mode by mutableStateOf(e?.let(::eventMode) ?: "walking")
    var modeEdited by mutableStateOf(false)
    var place by mutableStateOf(originalLocation?.optString("name").orEmpty())
    var selected by mutableStateOf<JSONObject?>(null)
    var visit by mutableStateOf(numberText(e?.optJSONObject("visit")?.opt("min")))
    var maxVisit by mutableStateOf(numberText(e?.optJSONObject("visit")?.opt("max")))
    var fixed by mutableStateOf(jsonNumber(e?.opt("fixedStart"))?.let { dayClock(it * 60) }.orEmpty())

    fun snapshot() = Bundle().apply {
        putString("sourceDayId", sourceDayId); putString("original", original?.toString())
        putString("originalLocation", originalLocation?.toString())
        putString("title", title); putString("note", note); putString("slot", slot)
        putString("destinationDayId", destinationDayId); putString("mode", mode); putBoolean("modeEdited", modeEdited)
        putString("place", place); putString("selected", selected?.toString())
        putString("visit", visit); putString("maxVisit", maxVisit); putString("fixed", fixed)
    }

    companion object {
        fun restore(state: Bundle) = EventDraft(state.getString("sourceDayId")!!,
            state.getString("original")?.let(::JSONObject), state.getString("originalLocation")?.let(::JSONObject)).apply {
            title = state.getString("title")!!; note = state.getString("note")!!; slot = state.getString("slot")!!
            destinationDayId = state.getString("destinationDayId")!!; mode = state.getString("mode")!!
            modeEdited = state.getBoolean("modeEdited"); place = state.getString("place")!!
            selected = state.getString("selected")?.let(::JSONObject)
            visit = state.getString("visit")!!; maxVisit = state.getString("maxVisit")!!; fixed = state.getString("fixed")!!
        }
    }

    fun applyFields(target: JSONObject, minimum: Double?, maximum: Double?, fixedMinute: Double?) {
        val before = original
        if (before == null || title != before.title()) target.put("title", title)
        if (before == null || note != before.optString("note")) target.put("note", note)
        if (before == null || slot != before.optString("timeSlot")) target.put("timeSlot", slot)
        if (before == null || modeEdited) target.put("routeToNext", obj("mode" to mode, "manual" to true))
        val priorVisit = before?.optJSONObject("visit")
        if (before == null || minimum != jsonNumber(priorVisit?.opt("min")) || maximum != jsonNumber(priorVisit?.opt("max"))) {
            if (minimum == null && maximum == null) target.remove("visit")
            else target.put("visit", JSONObject(priorVisit?.toString() ?: "{}").put("min", minimum).put("max", maximum).put("source", "user"))
        }
        if (before == null || fixedMinute != jsonNumber(before.opt("fixedStart"))) {
            if (fixedMinute == null) target.remove("fixedStart") else target.put("fixedStart", fixedMinute)
        }
    }

    fun fields(minimum: Double?, maximum: Double?, fixedMinute: Double?): JSONObject {
        val candidate = JSONObject(original?.toString() ?: "{}")
        applyFields(candidate, minimum, maximum, fixedMinute)
        val patch = JSONObject()
        for (key in listOf("title", "note", "timeSlot", "visit", "fixedStart", "routeToNext")) {
            if (candidate.opt(key)?.toString() != original?.opt(key)?.toString()) patch.put(key, candidate.opt(key) ?: JSONObject.NULL)
        }
        return patch
    }
}

class JournalDrafts(state: SavedStateHandle) : ViewModel() {
    private val restored = state.get<Bundle>("eventDraft")
    private var key: Triple<String, String?, String>? = restored?.getString("tripId")?.let {
        Triple(it, restored.getString("eventId"), restored.getString("sourceDayId")!!)
    }
    private var event: EventDraft? = if (key != null) EventDraft.restore(restored!!) else null
    init {
        state.setSavedStateProvider("eventDraft") {
            event?.snapshot()?.apply {
                putString("tripId", key!!.first); putString("eventId", key!!.second)
            } ?: Bundle()
        }
    }
    fun edit(t: JSONObject, e: JSONObject?, dayId: String): EventDraft {
        val next = Triple(t.getString("id"), e?.getString("id"), dayId)
        if (key != next || event == null) {
            key = next
            event = EventDraft(t, e, dayId)
        }
        return event!!
    }
    fun clear() { key = null; event = null }
}

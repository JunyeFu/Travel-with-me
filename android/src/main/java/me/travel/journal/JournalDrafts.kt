package me.travel.journal

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import org.json.JSONObject

class EventDraft(t: JSONObject, e: JSONObject?, dayId: String) {
    var title by mutableStateOf(e?.title().orEmpty())
    var note by mutableStateOf(e?.optString("note").orEmpty())
    var slot by mutableStateOf(e?.optString("timeSlot").orEmpty())
    var destinationDayId by mutableStateOf(dayId)
    var mode by mutableStateOf(e?.let(::eventMode) ?: "walking")
    var modeEdited by mutableStateOf(false)
    var place by mutableStateOf(t.getJSONObject("locations").optJSONObject(e?.optString("locationId").orEmpty())?.optString("name").orEmpty())
    var selected by mutableStateOf<JSONObject?>(null)
    var visit by mutableStateOf(numberText(e?.optJSONObject("visit")?.opt("min")))
    var maxVisit by mutableStateOf(numberText(e?.optJSONObject("visit")?.opt("max")))
    var fixed by mutableStateOf(jsonNumber(e?.opt("fixedStart"))?.let { dayClock(it * 60) }.orEmpty())
}

class JournalDrafts : ViewModel() {
    private var key: Pair<String, String?>? = null
    private var event: EventDraft? = null
    fun edit(t: JSONObject, e: JSONObject?, dayId: String): EventDraft {
        val next = t.getString("id") to e?.getString("id")
        if (key != next || event == null) {
            key = next
            event = EventDraft(t, e, dayId)
        }
        return event!!
    }
    fun clear() { key = null; event = null }
}

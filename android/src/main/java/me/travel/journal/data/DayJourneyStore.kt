package me.travel.journal.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.obj
import me.travel.journal.objects
import me.travel.journal.platform.*
import me.travel.journal.writeAtomic
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class JourneyStatus { Active, Completed, Ended }
enum class JourneyStopOutcome { Visited, Skipped }

/** Only route identity/facts and acknowledged progress; no workspace, credentials or Intent. */
data class DayJourney(
    val id: String,
    val tripId: String,
    val dayId: String,
    val input: NavigationInput,
    val outcomes: List<JourneyStopOutcome> = emptyList(),
    val status: JourneyStatus = JourneyStatus.Active,
) {
    val targetIndex get() = outcomes.size + 1
    val currentStop get() = if (status == JourneyStatus.Active) input.orderedStops.getOrNull(targetIndex) else null
    val currentLeg get() = if (status == JourneyStatus.Active) input.legs.getOrNull(outcomes.size) else null
    val total get() = input.legs.size

    fun matchesPlan(current: NavigationInput): Boolean =
        NavigationHandoff.prepareDayRoute(current, input) !is PreparedNavigation.Stale

    fun advance(expectedStopId: String, outcome: JourneyStopOutcome): DayJourney? {
        if (status != JourneyStatus.Active || currentStop?.stopId != expectedStopId) return null
        val next = outcomes + outcome
        return copy(outcomes = next, status = if (next.size == total) JourneyStatus.Completed else JourneyStatus.Active)
    }
}

class DayJourneyStore(directory: File) {
    private val file = File(directory, "day-journey.json")
    private val lock = Any()
    private var error: String? = null
    private val current = MutableStateFlow(read())
    val state = current.asStateFlow()
    val readError get() = synchronized(lock) { error }

    internal fun commit(journey: DayJourney?): MutationResult = synchronized(lock) {
        try {
            writeAtomic(file, obj("formatVersion" to 1, "journey" to journey?.let(::encode)).toString())
            error = null
            current.value = journey
            MutationResult(MutationStatus.applied, entityId = journey?.id)
        } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "导航进度未能保存，当前站保持不变，请重试。") }
    }

    private fun read(): DayJourney? {
        if (!file.exists() && !File(file.path + ".bak").exists()) return null
        return try {
            val root = AtomicFile(file).openRead().bufferedReader().use { JSONObject(it.readText()) }
            require(root.getInt("formatVersion") == 1)
            if (!root.has("journey") || root.isNull("journey")) return null
            val saved = root.getJSONObject("journey")
            val route = saved.getJSONObject("input")
            val stops = objects(route.getJSONArray("stops")).map { stop ->
                val point = stop.optJSONArray("coordinate")?.let {
                    require(it.length() == 2)
                    Gcj02Coordinate(it.getDouble(0), it.getDouble(1)).also { value ->
                        require(value.longitude.isFinite() && value.latitude.isFinite() && value.longitude in -180.0..180.0 && value.latitude in -90.0..90.0)
                    }
                }
                NavigationStop(stop.getString("stopId"), stop.getString("locationId"), stop.getString("name"), point)
            }
            val legs = objects(route.getJSONArray("legs")).map { NavigationLeg(it.getString("mode"), it.getString("transitPreference")) }
            val outcomes = saved.getJSONArray("outcomes").let { values -> (0 until values.length()).map { JourneyStopOutcome.valueOf(values.getString(it)) } }
            val journey = DayJourney(saved.getString("id"), saved.getString("tripId"), saved.getString("dayId"),
                NavigationInput(stops, legs), outcomes, JourneyStatus.valueOf(saved.getString("status")))
            require(UUID.fromString(journey.id).toString() == journey.id && journey.tripId.isNotEmpty() && journey.dayId.isNotEmpty())
            require(stops.size >= 2 && stops.all { it.stopId.isNotEmpty() } && stops.map { it.stopId }.distinct().size == stops.size && legs.size == stops.size - 1)
            require(outcomes.size <= legs.size)
            require(when (journey.status) { JourneyStatus.Active -> outcomes.size < legs.size; JourneyStatus.Completed -> outcomes.size == legs.size; JourneyStatus.Ended -> true })
            journey
        } catch (_: IOException) { unreadable() }
          catch (_: JSONException) { unreadable() }
          catch (_: IllegalArgumentException) { unreadable() }
    }

    private fun unreadable(): DayJourney? {
        error = "本机导航进度无法读取，请明确重新准备当天队列。"
        return null
    }
    private fun encode(journey: DayJourney) = obj("id" to journey.id, "tripId" to journey.tripId, "dayId" to journey.dayId,
        "status" to journey.status.name, "outcomes" to JSONArray(journey.outcomes.map { it.name }),
        "input" to obj("stops" to JSONArray(journey.input.orderedStops.map { stop ->
            obj("stopId" to stop.stopId, "locationId" to stop.locationId, "name" to stop.name,
                "coordinate" to stop.coordinate?.let { JSONArray(listOf(it.longitude, it.latitude)) })
        }), "legs" to JSONArray(journey.input.legs.map { obj("mode" to it.mode, "transitPreference" to it.transitPreference) })))
}

package me.travel.journal.application

import me.travel.journal.objects
import me.travel.journal.title
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.platform.*
import org.json.JSONObject

data class DayRoutePreview(
    val key: DayPlanKey,
    val tripTitle: String,
    val dayTitle: String,
    val dayNumber: Int,
    val formalInput: NavigationInput,
    val input: NavigationInput,
    val drivingOverride: Boolean,
    val prepared: PreparedNavigation,
)

/** Reads formal day facts only. Does not query roads, write a preference or launch an Activity. */
class DayRouteActions(private val store: WorkspaceStore) {
    val workspace = store.raw

    fun prepareDayRoute(tripId: String, dayId: String?, preparedFor: DayRoutePreview? = null,
        drivingOverride: Boolean = false): DayRoutePreview? = store.withSnapshot { core ->
        if (dayId.isNullOrEmpty()) return@withSnapshot null
        val trip = core?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == tripId }
            ?: return@withSnapshot null
        val days = objects(trip.getJSONArray("days"))
        val dayIndex = days.indexOfFirst { it.getString("id") == dayId }
        if (dayIndex < 0) return@withSnapshot null
        val day = days[dayIndex]
        val key = DayPlanKey(tripId, dayId)
        val formal = dayRouteInput(trip, day)
        val mixed = formal.legs.map { it.mode }.distinct().size > 1
        val input = if (drivingOverride && !mixed)
            formal.copy(legs = List(formal.orderedStops.size - 1) { NavigationLeg("driving") }) else formal
        val checked = NavigationHandoff.prepareDayRoute(formal, preparedFor?.formalInput)
        val prepared = when {
            preparedFor != null && preparedFor.key != key -> PreparedNavigation.Stale(input)
            checked is PreparedNavigation.Stale -> PreparedNavigation.Stale(input)
            !drivingOverride || mixed -> checked
            else -> NavigationHandoff.prepareDayRoute(input, preparedFor?.input)
        }
        DayRoutePreview(key, trip.title(), day.title(), dayIndex + 1, formal, input, drivingOverride, prepared)
    }
}

private fun dayRouteInput(trip: JSONObject, day: JSONObject): NavigationInput {
    val plan = day.optJSONObject("plan")
    val locations = trip.getJSONObject("locations")
    fun stop(id: String, locationId: String, fallback: String): NavigationStop {
        val location = locations.optJSONObject(locationId)
        val coordinate = verifiedMapCoordinate(location)?.let { Gcj02Coordinate(it.lng, it.lat) }
        return NavigationStop(id, locationId, location?.optString("name")?.takeIf { it.isNotBlank() } ?: fallback, coordinate)
    }
    val stops = listOf(stop("start", plan?.optJSONObject("start")?.optString("locationId").orEmpty(), "起点未设置")) +
        objects(day.getJSONArray("events")).map { stop(it.getString("id"), it.optString("locationId"), it.title()) } +
        stop("end", plan?.optJSONObject("end")?.optString("locationId").orEmpty(), "终点未设置")
    val saved = plan?.optJSONArray("legs")?.let(::objects).orEmpty()
    val matches = saved.size == stops.size - 1 && saved.indices.all { index ->
        saved[index].optString("from") == stops[index].stopId && saved[index].optString("to") == stops[index + 1].stopId
    }
    val legs = if (matches) saved.map { NavigationLeg(it.optString("mode"), it.optString("transitPreference")) } else emptyList()
    return NavigationInput(stops, legs)
}

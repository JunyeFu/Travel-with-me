package me.travel.journal.application

import kotlinx.coroutines.flow.first
import me.travel.journal.*
import me.travel.journal.data.PreferencesStore
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.platform.*
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.services.AmapRoadInput
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.DetailOrigin
import me.travel.journal.ui.map.AmapMapContent
import me.travel.journal.ui.map.AmapMarker
import me.travel.journal.ui.map.AmapRoutePath
import me.travel.journal.ui.map.MapPreviewSegment
import org.json.JSONObject

data class MapSelection(val tripId: String, val dayId: String?, val eventId: String? = null)
data class MapDay(val id: String, val label: String)
data class MapPlace(val ref: ActivityRef, val title: String, val name: String, val address: String,
    val time: String, val stay: String, val coordinate: AmapCoordinate?, val icon: String)
data class MapSnapshot(val selection: MapSelection, val title: String, val days: List<MapDay>,
    val hasUnscheduled: Boolean, val places: List<MapPlace>, val content: AmapMapContent) {
    val selected get() = if (selection.eventId == null) places.firstOrNull() else places.find { it.ref.eventId == selection.eventId }
    val next get() = selected?.let { current -> places.getOrNull(places.indexOf(current) + 1) }
}
data class SingleNavigation(val target: ActivityRef, val sourceRoute: String, val name: String,
    val mode: String, val prepared: PreparedNavigation)

/** Reads the one workspace; no road requests, Intent launch, journey progress or preference writes. */
class NavigationActions(private val store: WorkspaceStore, private val preferences: PreferencesStore) {
    val workspace = store.raw

    fun map(selection: MapSelection): MapSnapshot? = store.withSnapshot { core ->
        val trip = core?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == selection.tripId }
            ?: return@withSnapshot null
        mapSnapshot(trip, selection)
    }

    suspend fun prepareNavigation(target: ActivityRef, sourceRoute: String): SingleNavigation? {
        val mode = preferences.navigationMode.first()
        return store.withSnapshot { core ->
            val trip = core?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == target.tripId }
                ?: return@withSnapshot null
            val days = objects(trip.getJSONArray("days"))
            val found = days.firstNotNullOfOrNull { day -> objects(day.getJSONArray("events"))
                .find { it.getString("id") == target.eventId }?.let { day.getString("id") to it } }
                ?: objects(trip.getJSONArray("unscheduled")).find { it.getString("id") == target.eventId }?.let { "" to it }
                ?: return@withSnapshot null
            val event = found.second
            val locationId = event.optString("locationId")
            val location = trip.getJSONObject("locations").optJSONObject(locationId)
            val coordinate = verifiedMapCoordinate(location)?.let { Gcj02Coordinate(it.lng, it.lat) }
            val name = location?.optString("name")?.takeIf { it.isNotBlank() } ?: event.title()
            val stop = NavigationStop(event.getString("id"), locationId, name, coordinate)
            SingleNavigation(target.copy(dayId = found.first), sourceRoute, name, mode, NavigationHandoff.prepareNavigation(stop, mode))
        }
    }
}

/** resolved is the existing v6 flag set by the AMap POI binding paths, not inferred from a bare array. */
fun verifiedMapCoordinate(location: JSONObject?): AmapCoordinate? =
    if (location?.optBoolean("resolved") == true)
        AmapCoordinate.fromLocation(location) else null

fun mapSnapshot(trip: JSONObject, selection: MapSelection): MapSnapshot? {
    if (trip.getString("id") != selection.tripId) return null
    val days = objects(trip.getJSONArray("days"))
    if (!selection.dayId.isNullOrEmpty() && days.none { it.getString("id") == selection.dayId }) return null
    val included = days.filter { selection.dayId == null || it.getString("id") == selection.dayId }
    val dayFacts = included.associate { it.getString("id") to currentMapFacts(trip, it, selection.dayId != null) }
    val entries = included.flatMap { day -> objects(day.getJSONArray("events")).map { day.getString("id") to it } } +
        if (selection.dayId == null || selection.dayId == "") objects(trip.getJSONArray("unscheduled")).map { "" to it } else emptyList()
    val locations = trip.getJSONObject("locations")
    val places = entries.map { (day, event) ->
        val location = locations.optJSONObject(event.optString("locationId"))
        val time = dayFacts[day]?.times?.get(event.getString("id"))
            ?: jsonNumber(event.opt("fixedStart"))?.let { "预约 ${clockText(it.toInt())}" } ?: "时间未安排"
        val visit = event.optJSONObject("visit")
        val lo = jsonNumber(visit?.opt("min")); val hi = jsonNumber(visit?.opt("max"))
        val stay = if (lo != null && hi != null && lo >= 0 && hi >= lo)
            "停留${numberText(lo)}${if (hi == lo) "" else "—${numberText(hi)}"}分钟" else "停留待安排"
        MapPlace(ActivityRef(selection.tripId, day, event.getString("id"), DetailOrigin.M02), event.title(),
            location?.optString("name")?.takeIf { it.isNotBlank() } ?: "地点未匹配", location?.optString("addr").orEmpty(),
            time, stay, verifiedMapCoordinate(location), event.optString("icon"))
    }
    val markers = places.mapNotNull { place -> place.coordinate?.let { AmapMarker(place.ref.eventId, place.title, it) } }
    val focusId = selection.eventId ?: places.firstOrNull()?.ref?.eventId
    val paths = selection.dayId?.let { dayFacts[it]?.paths }.orEmpty()
    return MapSnapshot(selection, trip.title(), days.mapIndexed { index, day -> MapDay(day.getString("id"), "Day ${index + 1}") },
        trip.getJSONArray("unscheduled").length() > 0,
        places, AmapMapContent(markers, paths, markers.find { it.eventId == focusId }?.coordinate, focusId))
}

private data class MapDayFacts(val paths: List<AmapRoutePath>, val times: Map<String, String> = emptyMap())

/** Draw saved real roads and show assessed times only while their query matches current endpoints/options. */
private fun currentMapFacts(trip: JSONObject, day: JSONObject, allowPreview: Boolean): MapDayFacts {
    val plan = day.optJSONObject("plan")
    val events = objects(day.getJSONArray("events"))
    val nodes = listOf("start" to plan?.optJSONObject("start")?.optString("locationId").orEmpty()) +
        events.map { it.getString("id") to it.optString("locationId") } +
        ("end" to plan?.optJSONObject("end")?.optString("locationId").orEmpty())
    val legs = plan?.optJSONArray("legs")?.let(::objects).orEmpty()
        .takeIf { it.size == nodes.size - 1 }.orEmpty()
    val locations = trip.getJSONObject("locations")
    val city = trip.optString("city")
    var allReady = legs.isNotEmpty()
    val paths = nodes.zipWithNext().flatMapIndexed { index, (from, to) ->
        val leg = legs.getOrNull(index)
        val a = locations.optJSONObject(from.second); val b = locations.optJSONObject(to.second)
        val fromPoint = verifiedMapCoordinate(a)
        val toPoint = verifiedMapCoordinate(b)
        val estimate = leg?.optJSONObject("estimate"); val query = estimate?.optJSONObject("query")
        val ready = leg != null && leg.optString("from") == from.first && leg.optString("to") == to.first &&
            leg.optString("mode") in modes && leg.optString("transitPreference") != "subway" &&
            leg.optString("queryState") !in listOf("pending", "failed", "cancelled", "changed") &&
            estimate?.optString("status") == "real" && jsonNumber(estimate.opt("seconds"))?.let { it >= 0 } == true &&
            fromPoint != null && toPoint != null && query != null &&
            query.optString("mode") == leg.optString("mode") && query.optJSONArray("from")?.toString() == a?.optJSONArray("lnglat")?.toString() &&
            query.optJSONArray("to")?.toString() == b?.optJSONArray("lnglat")?.toString() &&
            query.optString("fromCity") == a?.optString("city", trip.optString("city")) && query.optString("toCity") == b?.optString("city", trip.optString("city")) &&
            query.optString("transitPreference") == leg.optString("transitPreference") &&
            query.opt("strategy").takeUnless { it == JSONObject.NULL } == leg.opt("strategy").takeUnless { it == JSONObject.NULL }
        if (!ready) allReady = false
        val road = if (ready) estimate?.optJSONArray("paths")?.let { paths ->
            (0 until paths.length()).mapNotNull { pathIndex ->
                val path = paths.optJSONArray(pathIndex) ?: return@mapNotNull null
                if (path.length() < 2) return@mapNotNull null
                val points = (0 until path.length()).map { path.optJSONArray(it) }
                if (points.any { it == null || !validCoordinates(it) }) null else points.map { AmapCoordinate(it!!.getDouble(0), it.getDouble(1)) }
            }
        }.orEmpty() else emptyList()
        val color = webMapRouteColor(events.getOrNull(index - 1))
        when {
            road.isNotEmpty() -> road.map { AmapRoutePath(it, color) }
            index in 1 until events.size && fromPoint != null && toPoint != null && fromPoint != toPoint -> {
                val route = events[index - 1].optJSONObject("routeToNext")
                val preview = if (allowPreview && plan == null) {
                    val explicit = route?.opt("manual") == true || !route?.optString("label").isNullOrBlank() ||
                        route?.optJSONArray("legs")?.let { parts ->
                            (0 until parts.length()).any { !parts.optJSONObject(it)?.optString("label").isNullOrBlank() }
                        } == true
                    val mode = if (explicit) route?.optString("mode")?.takeIf { it in modes } ?: "driving" else ""
                    val input = AmapRoadInput(fromPoint, toPoint, mode, a?.optString("city").orEmpty().ifBlank { city },
                        b?.optString("city").orEmpty().ifBlank { city })
                    MapPreviewSegment(day.getString("id"), from.first, to.first, from.second, to.second, input)
                } else null
                listOf(AmapRoutePath(listOf(fromPoint, toPoint), color, schematic = true, preview = preview))
            }
            else -> emptyList()
        }
    }
    if (!allReady) return MapDayFacts(paths)
    val assessment = evaluateDayPlan(day)
    if (assessment.optString("status") == "incomplete") return MapDayFacts(paths)
    val scenarios = objects(assessment.getJSONArray("scenarios"))
    val times = events.mapIndexedNotNull { index, event ->
        val arrivals = scenarios.mapNotNull { jsonNumber(it.getJSONArray("stops").getJSONObject(index).opt("arrival")) }
        val departures = scenarios.mapNotNull { jsonNumber(it.getJSONArray("stops").getJSONObject(index).opt("departure")) }
        if (arrivals.size != 2 || departures.size != 2) null else {
            fun range(values: List<Double>) = dayClock(values.first()) + if (values.first() == values.last()) "" else "—${dayClock(values.last())}"
            event.getString("id") to "预计到达 ${range(arrivals)} · 离开 ${range(departures)}"
        }
    }.toMap()
    return MapDayFacts(paths, times)
}

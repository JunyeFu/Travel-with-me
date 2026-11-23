package me.travel.journal.repairs

import java.net.URI
import java.net.URLDecoder
import me.travel.journal.platform.*

object WarmNavigationChecks {
    @JvmStatic fun run(): Map<String, Boolean> {
        val results = linkedMapOf<String, Boolean>()
        fun record(id: String, passed: Boolean) { results["V04-$id"] = passed }
        fun stop(id: String, lon: Double, lat: Double, name: String = id) =
            NavigationStop(id, "location-$id", name, Gcj02Coordinate(lon, lat))
        // Synthetic GCJ-02-shaped coordinates check protocol semantics, not real POI verification.
        val start = stop("start", 116.39560823, 39.92848272, "出发点")
        val a = stop("a", 116.8, 39.5, "中文 + & = ? # % 空格")
        val b = stop("b", 116.5, 39.7, "途经点二")
        val end = stop("end", 116.47560823, 39.98848272, "终点 + & = ? # % 空格")
        fun route(stops: List<NavigationStop>, mode: String = "driving") =
            NavigationInput(stops, List(stops.size - 1) { NavigationLeg(mode) })

        for ((mode, type) in mapOf("driving" to "0", "transit" to "1", "walking" to "2", "riding" to "3")) {
            val single = NavigationHandoff.prepareNavigation(end, mode) as PreparedNavigation.Ready
            record("single-$mode", single.request.parameters["t"] == type &&
                "slat" !in single.request.parameters && "slon" !in single.request.parameters &&
                single.request.packageName == "com.autonavi.minimap")
        }
        val single = (NavigationHandoff.prepareNavigation(end, "walking") as PreparedNavigation.Ready).request
        val decoded = URI(single.uri).rawQuery.split('&').associate {
            val parts = it.split('=', limit = 2)
            parts[0] to URLDecoder.decode(parts[1], "UTF-8")
        }
        record("unicode-query-boundaries", decoded == single.parameters && decoded["dname"] == end.name &&
            single.uri.startsWith("amapuri://route/plan/?") && "%E7%BB%88" in single.uri && "%20" in single.uri)
        record("axis-gcj02-no-key", decoded["dlon"] == "116.47560823" && decoded["dlat"] == "39.98848272" &&
            decoded["dev"] == "0" && "key" !in decoded && "m" !in decoded && "style" !in decoded)
        record("riding-bicycle", (NavigationHandoff.prepareNavigation(end, "riding") as PreparedNavigation.Ready)
            .request.parameters["rideType"] == "bike")
        record("unknown-mode-no-fallback", (NavigationHandoff.prepareNavigation(end, "subway") as PreparedNavigation.Unsupported)
            .reason == NavigationLimitation.UnsupportedMode)

        val hotel = NavigationStop("hotel-start", "hotel", "默认酒店", null)
        val incomplete = route(listOf(hotel, a, b, end, hotel.copy(stopId = "hotel-end")))
        val missing = NavigationHandoff.prepareDayRoute(incomplete) as PreparedNavigation.NeedsCoordinates
        record("hotel-not-dropped", missing.stops.map { it.stopId } == listOf("hotel-start", "hotel-end"))
        record("single-unverified-coordinate", NavigationHandoff.prepareNavigation(hotel, "walking") is PreparedNavigation.NeedsCoordinates)
        record("invalid-external-coordinate", NavigationHandoff.prepareNavigation(end.copy(coordinate = Gcj02Coordinate(999.0, 39.0)), "walking") is PreparedNavigation.NeedsCoordinates &&
            NavigationHandoff.prepareNavigation(end.copy(coordinate = Gcj02Coordinate(116.0, Double.NaN)), "walking") is PreparedNavigation.NeedsCoordinates)

        val complete = route(listOf(start, a, b, end))
        val routeRequest = (NavigationHandoff.prepareDayRoute(complete) as PreparedNavigation.Ready).request
        val params = routeRequest.parameters
        val unverified = route(listOf(start, a, end))
        val multi = NavigationHandoff.prepareDayRoute(unverified) as PreparedNavigation.Unsupported
        record("multi-unverified-not-ready", multi.reason == NavigationLimitation.ViaPointsNotVerified && multi.input == unverified)
        record("ordered-start-via-end", params["slon"] == "116.39560823" && params["slat"] == "39.92848272" &&
            params["dlon"] == "116.47560823" && params["dlat"] == "39.98848272" &&
            params["vian"] == "2" && params["vialons"] == "116.8|116.5" && params["vialats"] == "39.5|39.7" &&
            params["vianames"] == "${a.name}|${b.name}" && routeRequest.input.orderedStops == complete.orderedStops)
        record("via-unicode-encoding", URI(routeRequest.uri).rawQuery.split('&').associate {
            val parts = it.split('=', limit = 2)
            parts[0] to URLDecoder.decode(parts[1], "UTF-8")
        } == params)
        val longer = route(listOf(start, a, b, a.copy(stopId = "a-again"), b.copy(stopId = "b-again"), end))
        val longRequest = (NavigationHandoff.prepareDayRoute(longer) as PreparedNavigation.Ready).request
        record("no-invented-count-or-deduplication", longRequest.parameters["vian"] == "4" &&
            longRequest.parameters["vianames"] == "${a.name}|${b.name}|${a.name}|${b.name}" && longRequest.input == longer)
        val mixed = complete.copy(legs = listOf(NavigationLeg("driving"), NavigationLeg("walking"), NavigationLeg("transit")))
        val mixedResult = NavigationHandoff.prepareDayRoute(mixed) as PreparedNavigation.Unsupported
        record("mixed-modes-preserved", mixedResult.reason == NavigationLimitation.MixedModes && mixedResult.input == mixed && mixedResult.testCandidate == null)
        val subway = route(listOf(start, end), "transit").copy(legs = listOf(NavigationLeg("transit", "subway")))
        record("subway-not-general-transit", (NavigationHandoff.prepareDayRoute(subway) as PreparedNavigation.Unsupported).reason == NavigationLimitation.UnsupportedTransitPreference)
        val ambiguousName = complete.copy(orderedStops = listOf(start, a.copy(name = "东|西门"), b, end))
        record("via-delimiter-not-extra-stop", (NavigationHandoff.prepareDayRoute(ambiguousName) as PreparedNavigation.Unsupported).reason == NavigationLimitation.AmbiguousViaName)

        val reordered = complete.copy(orderedStops = listOf(start, b, a, end))
        val changedCoordinate = complete.copy(orderedStops = listOf(start, a, b, end.copy(coordinate = Gcj02Coordinate(116.4, 39.9))))
        val changedIdentity = complete.copy(orderedStops = listOf(start, a, b, end.copy(locationId = "other-location")))
        val changedMode = route(complete.orderedStops, "walking")
        record("stale-order-coordinate-identity-mode", listOf(reordered, changedCoordinate, changedIdentity, changedMode).all {
            NavigationHandoff.prepareDayRoute(it, complete) is PreparedNavigation.Stale
        })
        val pair = route(listOf(start, end), "walking")
        val renamed = pair.copy(orderedStops = listOf(start.copy(name = "新起点名"), end.copy(name = "新终点名")))
        val renamedResult = NavigationHandoff.prepareDayRoute(renamed, pair) as PreparedNavigation.Ready
        record("name-change-current-facts-still-ready", renamedResult.request.parameters["dname"] == "新终点名" &&
            renamedResult.request.parameters["sname"] == "新起点名" && "vian" !in renamedResult.request.parameters)
        record("missing-leg-not-guessed", (NavigationHandoff.prepareDayRoute(complete.copy(legs = emptyList())) as PreparedNavigation.Unsupported).reason == NavigationLimitation.MissingLegModes)
        record("missing-endpoints-not-guessed", (NavigationHandoff.prepareDayRoute(NavigationInput(emptyList(), emptyList())) as PreparedNavigation.Unsupported).reason == NavigationLimitation.MissingEndpoints)
        return results
    }

    @JvmStatic fun main(args: Array<String>) {
        val results = run()
        results.forEach { (id, passed) -> println("$id: $passed") }
        check(results.values.all { it }) { "Navigation protocol checks failed" }
        println("${results.size}/${results.size} pure Kotlin checks passed; no external AMap launch performed")
    }
}

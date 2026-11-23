package me.travel.journal.platform

import java.net.URLEncoder

/** Construct only from verified GCJ-02 facts, in longitude/latitude order. No conversion is performed. */
data class Gcj02Coordinate(val longitude: Double, val latitude: Double)

data class NavigationStop(
    val stopId: String,
    val locationId: String,
    val name: String,
    val coordinate: Gcj02Coordinate?,
)

data class NavigationLeg(val mode: String, val transitPreference: String = "")

/** Day routes contain the actual start, every scheduled stop, and end, including repeated locations. */
data class NavigationInput(val orderedStops: List<NavigationStop>, val legs: List<NavigationLeg>)

data class AmapNavigationRequest(
    val input: NavigationInput,
    val parameters: Map<String, String>,
) {
    val packageName: String get() = "com.autonavi.minimap"
    val uri: String get() = "amapuri://route/plan/?" + parameters.entries.joinToString("&") { (key, value) ->
        key + "=" + URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}

enum class NavigationLimitation {
    MissingEndpoints, MissingLegModes, UnsupportedMode, UnsupportedTransitPreference,
    MixedModes, AmbiguousViaName, ViaPointsNotVerified,
}

sealed interface PreparedNavigation {
    data class Ready(val request: AmapNavigationRequest) : PreparedNavigation
    data class NeedsCoordinates(val stops: List<NavigationStop>) : PreparedNavigation
    data class Stale(val current: NavigationInput) : PreparedNavigation
    data class Unsupported(
        val reason: NavigationLimitation,
        val input: NavigationInput,
        /** For serial device verification only; this is not a launchable Ready result. */
        val testCandidate: AmapNavigationRequest? = null,
    ) : PreparedNavigation
}

/** Prepares the fixed AMap protocol only. The UI owns Intent, installation recovery and user progress. */
object NavigationHandoff {
    private val routeTypes = mapOf("driving" to "0", "transit" to "1", "walking" to "2", "riding" to "3")

    /** AMap supplies the current location. All modes open route planning; starting live navigation is not promised. */
    fun prepareNavigation(destination: NavigationStop, mode: String): PreparedNavigation {
        val input = NavigationInput(listOf(destination), listOf(NavigationLeg(mode)))
        missingCoordinates(input)?.let { return it }
        if (mode !in routeTypes) return PreparedNavigation.Unsupported(NavigationLimitation.UnsupportedMode, input)
        return PreparedNavigation.Ready(parameters(input, explicitStart = false))
    }

    /** preparedFor is the old preview input, compared with freshly read current facts before handoff. */
    fun prepareDayRoute(current: NavigationInput, preparedFor: NavigationInput? = null): PreparedNavigation {
        if (preparedFor != null && !sameRoute(preparedFor, current)) return PreparedNavigation.Stale(current)
        if (current.orderedStops.size < 2)
            return PreparedNavigation.Unsupported(NavigationLimitation.MissingEndpoints, current)
        if (current.legs.size != current.orderedStops.size - 1)
            return PreparedNavigation.Unsupported(NavigationLimitation.MissingLegModes, current)
        missingCoordinates(current)?.let { return it }
        if (current.legs.any { it.mode !in routeTypes })
            return PreparedNavigation.Unsupported(NavigationLimitation.UnsupportedMode, current)
        if (current.legs.any { it.transitPreference.isNotEmpty() })
            return PreparedNavigation.Unsupported(NavigationLimitation.UnsupportedTransitPreference, current)
        if (current.legs.map { it.mode }.distinct().size != 1)
            return PreparedNavigation.Unsupported(NavigationLimitation.MixedModes, current)
        val via = current.orderedStops.drop(1).dropLast(1)
        if (via.any { '|' in it.name })
            return PreparedNavigation.Unsupported(NavigationLimitation.AmbiguousViaName, current)
        val request = parameters(current, explicitStart = true)
        // W-V04 on vivo API 34 verified these exact combinations, including repeated driving stops.
        val verified = via.size == 0 || via.size == 2 ||
            (via.size == 4 && current.legs.first().mode == "driving")
        return if (verified) PreparedNavigation.Ready(request)
        else PreparedNavigation.Unsupported(NavigationLimitation.ViaPointsNotVerified, current, request)
    }

    private fun missingCoordinates(input: NavigationInput): PreparedNavigation.NeedsCoordinates? {
        val missing = input.orderedStops.filter { stop ->
            val coordinate = stop.coordinate
            coordinate == null || !coordinate.longitude.isFinite() || !coordinate.latitude.isFinite() ||
                coordinate.longitude !in -180.0..180.0 || coordinate.latitude !in -90.0..90.0
        }
        return if (missing.isEmpty()) null else PreparedNavigation.NeedsCoordinates(missing)
    }

    private fun sameRoute(old: NavigationInput, current: NavigationInput): Boolean =
        old.legs == current.legs && old.orderedStops.map { Triple(it.stopId, it.locationId, it.coordinate) } ==
            current.orderedStops.map { Triple(it.stopId, it.locationId, it.coordinate) }

    private fun parameters(input: NavigationInput, explicitStart: Boolean): AmapNavigationRequest {
        val destination = input.orderedStops.last()
        val coordinate = destination.coordinate!!
        val parameters = linkedMapOf(
            "sourceApplication" to "Travel With Me",
            "dlat" to coordinate.latitude.toString(),
            "dlon" to coordinate.longitude.toString(),
            "dname" to destination.name,
            "dev" to "0",
            "t" to routeTypes.getValue(input.legs.first().mode),
        )
        if (input.legs.first().mode == "riding") parameters["rideType"] = "bike"
        if (explicitStart) {
            val start = input.orderedStops.first()
            parameters["slat"] = start.coordinate!!.latitude.toString()
            parameters["slon"] = start.coordinate.longitude.toString()
            parameters["sname"] = start.name
            val via = input.orderedStops.drop(1).dropLast(1)
            if (via.isNotEmpty()) {
                parameters["vian"] = via.size.toString()
                parameters["vialons"] = via.joinToString("|") { it.coordinate!!.longitude.toString() }
                parameters["vialats"] = via.joinToString("|") { it.coordinate!!.latitude.toString() }
                parameters["vianames"] = via.joinToString("|") { it.name }
            }
        }
        return AmapNavigationRequest(input, parameters)
    }
}

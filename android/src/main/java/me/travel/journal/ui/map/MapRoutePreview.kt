package me.travel.journal.ui.map

import kotlin.math.roundToInt
import me.travel.journal.Road
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.services.AmapResult
import me.travel.journal.services.AmapRoadFacts
import me.travel.journal.services.AmapRoadInput
import org.osmdroid.util.GeoPoint

/** Map-only preview. The assessment owns its saved estimates and transport choices. */
internal suspend fun queryMapPreview(
    input: AmapRoadInput,
    query: suspend (AmapRoadInput) -> AmapResult<AmapRoadFacts>,
): List<List<AmapCoordinate>> {
    suspend fun road(mode: String): Road? =
        (query(input.copy(mode = mode, strategy = "0".takeIf { mode == "transit" })) as? AmapResult.Ready)
            ?.value?.road?.takeIf { it.geometry.isNotEmpty() }

    val chosen = if (input.mode.isNotEmpty()) road(input.mode) else {
        val walking = road("walking")
        if (walking != null && walking.seconds <= 30 * 60) walking else {
            val transit = road("transit")
            val driving = road("driving")
            val from = requireNotNull(input.from)
            val to = requireNotNull(input.to)
            val driveSeconds = driving?.seconds ?: (GeoPoint(from.lat, from.lng)
                .distanceToAsDouble(GeoPoint(to.lat, to.lng)) / (22_000.0 / 3600)).roundToInt().coerceAtLeast(60)
            if (transit != null && transit.transitBoardings < 3 &&
                (transit.seconds == 0 || driveSeconds == 0 ||
                    (transit.seconds - driveSeconds < 15 * 60 && transit.seconds < driveSeconds * 1.6))) transit else driving
        }
    }
    return chosen?.geometry.orEmpty().map { path -> path.map { AmapCoordinate(it.longitude, it.latitude) } }
}

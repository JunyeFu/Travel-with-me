package me.travel.journal.ui.map

import java.io.IOException
import me.travel.journal.Road
import me.travel.journal.services.AmapCoordinate
import org.json.JSONObject

data class AmapMarker(val eventId: String, val title: String, val coordinate: AmapCoordinate)
data class AmapRoutePath(val points: List<AmapCoordinate>, val color: Int, val schematic: Boolean = false)
data class AmapMapContent(val markers: List<AmapMarker>, val paths: List<AmapRoutePath>, val focus: AmapCoordinate?,
    val selectedEventId: String? = null)

/** Derived only from the caller's current workspace facts; never creates a second location store. */
fun amapMapContent(trip: JSONObject, events: List<JSONObject>, roads: List<Road>, focusEventId: String?): AmapMapContent {
    val locations = trip.getJSONObject("locations")
    val markers = events.mapNotNull { event ->
        AmapCoordinate.fromLocation(locations.optJSONObject(event.optString("locationId")))?.let { point ->
            AmapMarker(event.getString("id"), event.optString("title"), point)
        }
    }
    return AmapMapContent(markers, roads.flatMap { road -> road.geometry.map { path ->
        AmapRoutePath(path.map { AmapCoordinate(it.longitude, it.latitude) }, 0xff6e6a63.toInt())
    } }, markers.firstOrNull { it.eventId == focusEventId }?.coordinate, focusEventId)
}

data class AmapPrivacyConsent(val shown: Boolean, val includesAmapPolicy: Boolean, val agreed: Boolean) {
    val accepted: Boolean get() = shown && includesAmapPolicy && agreed
}

enum class AmapSdkState { NotConfigured, RequiresConfiguration, PrivacyRequired, Initialized, InitializationFailed, RestartRequired }

/** One instance per process, owned with the clients. Key never enters map content or saved UI state. */
class AmapSdkSession(private val sdkKey: () -> String?) {
    private var initializedKey: String? = null
    private var initializedRevision: Int? = null
    private var changed = false

    fun prepare(privacy: AmapPrivacyConsent, initialize: (String) -> Unit): AmapSdkState = prepareCurrent(privacy, null, initialize)

    fun prepare(privacy: AmapPrivacyConsent, credentialRevision: Int, initialize: (String) -> Unit): AmapSdkState =
        prepareCurrent(privacy, credentialRevision, initialize)

    private fun prepareCurrent(privacy: AmapPrivacyConsent, revision: Int?, initialize: (String) -> Unit): AmapSdkState {
        val secret = try { sdkKey()?.takeIf(String::isNotBlank) }
            catch (_: IOException) { return AmapSdkState.RequiresConfiguration }
        if (initializedKey != null && secret != initializedKey) changed = true
        if (initializedRevision != null && revision != null && initializedRevision != revision) changed = true
        if (secret == null) return AmapSdkState.NotConfigured
        if (changed) return AmapSdkState.RestartRequired
        if (!privacy.accepted) return AmapSdkState.PrivacyRequired
        if (initializedKey == null) {
            initialize(secret)
            initializedKey = secret
            initializedRevision = revision
        }
        if (initializedRevision == null && revision != null) initializedRevision = revision
        return AmapSdkState.Initialized
    }
}

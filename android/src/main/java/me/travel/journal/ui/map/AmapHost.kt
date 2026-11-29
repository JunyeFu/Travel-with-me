package me.travel.journal.ui.map

import java.io.IOException
import me.travel.journal.data.AmapSdkConsent
import me.travel.journal.Road
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.services.AmapRoadInput
import org.json.JSONObject

data class AmapMarker(val eventId: String, val title: String, val coordinate: AmapCoordinate)
data class MapPreviewSegment(val dayId: String, val fromEventId: String, val toEventId: String,
    val fromLocationId: String, val toLocationId: String, val input: AmapRoadInput)
data class AmapRoutePath(val points: List<AmapCoordinate>, val color: Int, val schematic: Boolean = false,
    val preview: MapPreviewSegment? = null)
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

internal const val AmapPrivacyTitle = "高德地图隐私说明"
internal const val AmapPrivacyPolicy = "https://lbs.amap.com/pages/privacy/"
internal const val AmapPrivacyPolicyLabel = "高德地图开放平台隐私权政策"
internal const val AmapPrivacyExplanation =
    "高德地图 Android SDK 由北京高德图强科技有限公司提供，用于显示地图和地点。主动验证 SDK Key 时会向高德发送固定测试地名。SDK 按其隐私政策处理应用、设备及网络信息。"

internal fun AmapSdkConsent.sdkPrivacy() = AmapPrivacyConsent(
    shown = this != AmapSdkConsent.Unanswered,
    includesAmapPolicy = true,
    agreed = this == AmapSdkConsent.Granted,
)

enum class AmapSdkState { NotConfigured, RequiresConfiguration, PrivacyRequired, Offline, Initialized, InitializationFailed, RestartRequired }

/** One instance per process, owned with the clients. Key never enters map content or saved UI state. */
class AmapSdkSession(private val networkAllowed: () -> Boolean = { true }, private val sdkKey: () -> String?) {
    val hasStarted get() = activeKey != null
    internal fun allowsNetwork() = networkAllowed()
    private var activeKey: String? = null
    private var activeRevision: Int? = null
    private var mapInitialized = false
    private var changed = false

    fun prepare(privacy: AmapPrivacyConsent, initialize: (String) -> Unit): AmapSdkState = prepareMap(privacy, null, initialize)

    fun prepare(privacy: AmapPrivacyConsent, credentialRevision: Int, initialize: (String) -> Unit): AmapSdkState =
        prepareMap(privacy, credentialRevision, initialize)

    private fun prepareMap(privacy: AmapPrivacyConsent, revision: Int?, initialize: (String) -> Unit): AmapSdkState =
        withKey(privacy, revision) { key ->
            if (!mapInitialized) {
                initialize(key)
                mapInitialized = true
            }
        }

    internal fun withKey(privacy: AmapPrivacyConsent, revision: Int?, use: (String) -> Unit): AmapSdkState {
        if (!allowsNetwork()) return AmapSdkState.Offline
        val secret = try { sdkKey()?.takeIf(String::isNotBlank) }
            catch (_: IOException) { return AmapSdkState.RequiresConfiguration }
        if (activeKey != null && secret != activeKey) changed = true
        if (activeRevision != null && revision != null && activeRevision != revision) changed = true
        if (secret == null) return AmapSdkState.NotConfigured
        if (changed) return AmapSdkState.RestartRequired
        if (!privacy.accepted) return AmapSdkState.PrivacyRequired
        use(secret)
        activeKey = secret
        if (activeRevision == null) activeRevision = revision
        return AmapSdkState.Initialized
    }
}

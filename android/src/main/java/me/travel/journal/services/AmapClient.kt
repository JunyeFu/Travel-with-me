package me.travel.journal.services

import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import me.travel.journal.Road
import me.travel.journal.obj
import me.travel.journal.objects
import me.travel.journal.parseRoad
import me.travel.journal.validCoordinates
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val AMAP_WEB_SOURCE = "amap-web-service"

sealed interface AmapResult<out T> {
    data class Ready<T>(val value: T) : AmapResult<T>
    data object Pending : AmapResult<Nothing>
    data object NotConfigured : AmapResult<Nothing>
    data object Cancelled : AmapResult<Nothing>
    data class NeedsInput(val fields: List<String>) : AmapResult<Nothing>
    data class Unsupported(val reason: String) : AmapResult<Nothing>
    data class Failed(val reason: String, val code: String? = null) : AmapResult<Nothing> {
        val provider: String get() = "AMapWeb"
    }
}

/** Coordinates remain longitude first; SDK conversion belongs at the map boundary. */
data class AmapCoordinate(val lng: Double, val lat: Double) {
    init { require(lng.isFinite() && lat.isFinite() && lng in -180.0..180.0 && lat in -90.0..90.0) }
    fun json() = JSONArray(listOf(lng, lat))
    fun parameter() = "$lng,$lat"

    companion object {
        fun fromLocation(location: JSONObject?): AmapCoordinate? {
            val value = location?.optJSONArray("lnglat") ?: return null
            return if (validCoordinates(value)) AmapCoordinate(value.getDouble(0), value.getDouble(1)) else null
        }
    }
}

data class AmapPlaceInput(val keywords: String, val city: String = "")
data class AmapPlace(
    val id: String, val name: String, val address: String, val district: String,
    val city: String, val coordinate: AmapCoordinate?,
) {
    /** Only resolved facts may be bound to a workspace location. No name-based guessing. */
    fun location(): JSONObject {
        val point = requireNotNull(coordinate) { "候选地点尚无坐标" }
        return obj("name" to name, "addr" to address, "city" to city, "poiId" to id,
            "lnglat" to point.json(), "resolved" to true, "source" to AMAP_WEB_SOURCE)
    }
}

data class AmapRoadInput(
    val from: AmapCoordinate?, val to: AmapCoordinate?, val mode: String,
    val fromCity: String = "", val toCity: String = "",
    val transitPreference: String = "", val strategy: String? = null,
) {
    fun query(): JSONObject = obj("mode" to mode, "from" to from?.json(), "to" to to?.json(),
        "fromCity" to fromCity, "toCity" to toCity, "transitPreference" to transitPreference)
        .also { if (strategy != null) it.put("strategy", strategy) }
}

data class AmapRoadFacts(val input: AmapRoadInput, val road: Road) {
    fun estimate(): JSONObject = obj("status" to "real", "seconds" to road.seconds, "distance" to road.meters,
        "paths" to JSONArray(road.geometry.map { path -> JSONArray(path.map { point ->
            JSONArray(listOf(point.longitude, point.latitude))
        }) }), "query" to input.query())
        .also { if (road.geometry.isNotEmpty()) it.put("source", AMAP_WEB_SOURCE) }
}

/** No BFF, credentials, retry or workspace writes hidden in the result types. */
class AmapClient(
    private val webKey: () -> String?,
    client: OkHttpClient = OkHttpClient(),
    private val networkAllowed: () -> Boolean = { true },
) {
    private val http = client.newBuilder().retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).build()

    suspend fun suggestPlaces(input: AmapPlaceInput): AmapResult<List<AmapPlace>> {
        if (input.keywords.isBlank()) return AmapResult.Ready(emptyList())
        return request("v3/assistant/inputtips", buildMap {
            put("keywords", input.keywords)
            put("datatype", "poi")
            if (input.city.isNotBlank()) { put("city", input.city); put("citylimit", "true") }
        }) { body -> objects(body.getJSONArray("tips")).map { parsePlace(it, input.city) } }
    }

    suspend fun resolvePlace(candidate: AmapPlace): AmapResult<AmapPlace> {
        if (candidate.id.isBlank()) return if (candidate.coordinate != null) AmapResult.Ready(candidate)
            else AmapResult.NeedsInput(listOf("请选择有POI标识或坐标的地点"))
        return request("v3/place/detail", mapOf("id" to candidate.id, "extensions" to "base")) { body ->
            val place = objects(body.getJSONArray("pois")).firstOrNull { it.optString("id") == candidate.id }
                ?: error("POI标识不匹配")
            parsePlace(place, candidate.city).also { requireNotNull(it.coordinate) { "POI尚无坐标" } }
        }
    }

    suspend fun queryRoad(input: AmapRoadInput): AmapResult<AmapRoadFacts> {
        val from = input.from ?: return AmapResult.NeedsInput(listOf("起点坐标"))
        val to = input.to ?: return AmapResult.NeedsInput(listOf("终点坐标"))
        val path = when (input.mode) {
            "walking" -> "v3/direction/walking"
            "riding" -> "v4/direction/bicycling"
            "driving" -> "v3/direction/driving"
            "transit" -> "v3/direction/transit/integrated"
            else -> return AmapResult.Unsupported("交通方式不受支持")
        }
        if (input.mode == "transit") {
            if (input.fromCity.isBlank() || input.toCity.isBlank()) return AmapResult.NeedsInput(listOf("公交起终点城市"))
            if (input.transitPreference == "subway") return AmapResult.Unsupported("仅地铁查询尚未接入")
        }
        // Same-point zero travel is the established RouteMap.road rule, not a straight-line estimate.
        if (from == to) return AmapResult.Ready(AmapRoadFacts(input, Road(0, 0, emptyList())))
        return request(path, buildMap {
            put("origin", from.parameter()); put("destination", to.parameter())
            if (input.mode == "transit") { put("city", input.fromCity); put("cityd", input.toCity) }
            if (input.strategy != null) put("strategy", input.strategy)
        }, input.mode == "riding") { body ->
            AmapRoadFacts(input, parseRoad(body.getJSONObject(if (input.mode == "riding") "data" else "route"), input.mode))
        }
    }

    private suspend fun <T> request(
        path: String, params: Map<String, String>, cycling: Boolean = false, parse: (JSONObject) -> T,
    ): AmapResult<T> {
        if (!networkAllowed()) return AmapResult.Failed("仅离线使用，高德服务已暂停")
        val secret = try { webKey()?.takeIf { it.isNotBlank() } }
            catch (_: IOException) { return AmapResult.Failed("凭据无法读取，请重新配置") }
            ?: return AmapResult.NotConfigured
        val url = HttpUrl.Builder().scheme("https").host("restapi.amap.com").addPathSegments(path)
            .addQueryParameter("key", secret).addQueryParameter("output", "JSON")
            .apply { params.forEach { (name, value) -> addQueryParameter(name, value) } }.build()
        return suspendCancellableCoroutine { continuation ->
            val call = http.newCall(Request.Builder().url(url).build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resume(AmapResult.Failed("高德网络请求失败"))
                }
                override fun onResponse(call: Call, response: Response) {
                    val result = response.use {
                        if (!it.isSuccessful) AmapResult.Failed("高德HTTP请求失败", it.code.toString())
                        else try {
                            val body = JSONObject(it.body?.string().orEmpty())
                            val success = if (cycling) body.optInt("errcode", -1) == 0 else body.optString("status") == "1"
                            if (!success) AmapResult.Failed("高德服务拒绝请求", body.optString(if (cycling) "errcode" else "infocode")
                                .takeIf { code -> code.isNotEmpty() && code.all(Char::isDigit) })
                            else AmapResult.Ready(parse(body))
                        } catch (_: IOException) { AmapResult.Failed("高德响应读取失败") }
                          catch (_: JSONException) { AmapResult.Failed("高德响应格式无效") }
                          catch (_: IllegalArgumentException) { AmapResult.Failed("高德地点或路线事实不完整") }
                          catch (_: IllegalStateException) { AmapResult.Failed("高德地点或路线事实不完整") }
                    }
                    if (continuation.isActive) continuation.resume(result)
                }
            })
        }
    }
}

/** AMap uses [] for some absent text/location fields. Malformed nonempty coordinates are errors. */
internal fun parsePlace(place: JSONObject, city: String): AmapPlace {
    fun text(key: String) = (place.opt(key) as? String).orEmpty()
    val location = text("location")
    val point = if (location.isBlank()) null else {
        val values = location.split(',')
        require(values.size == 2)
        AmapCoordinate(values[0].toDouble(), values[1].toDouble())
    }
    return AmapPlace(text("id"), place.getString("name"), text("address"), text("district"),
        text("cityname").ifBlank { city }, point)
}

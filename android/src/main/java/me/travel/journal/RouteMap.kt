package me.travel.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import org.json.JSONArray
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.*
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.*

data class Road(val seconds: Int, val meters: Int, val geometry: List<List<GeoPoint>>, val transitBoardings: Int = 0)

// Web route-guidance.js daylight colors and time-slots.js representative hours.
private val webRouteHourColors = intArrayOf(0xff31566b.toInt(), 0xff3b657b.toInt(), 0xff47768c.toInt(), 0xff53879b.toInt(), 0xff6196a8.toInt())
private val webRouteHourBands = intArrayOf(0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 3, 4, 4, 4, 3, 3, 2, 1, 0, 0, 0, 0, 0, 0)
private val webRouteSlotHours = mapOf("morning" to 9, "noon" to 12, "afternoon" to 15, "evening" to 20)

internal fun webMapRouteColor(event: JSONObject?): Int {
    val minute = jsonNumber(event?.opt("fixedStart")) ?: jsonNumber(event?.optJSONObject("sourceFacts")?.opt("arrival"))
    val hour = minute?.let { Math.floorMod(kotlin.math.floor(it / 60).toInt(), 24) } ?: webRouteSlotHours[event?.optString("timeSlot")]
    return if (hour == null) 0xff6e6a63.toInt() else webRouteHourColors[webRouteHourBands[hour]]
}

fun xy(l: JSONObject?) =
    l?.optJSONArray("lnglat")?.let {
        if (validCoordinates(it))
            GeoPoint(it.getDouble(1), it.getDouble(0))
        else null
    }

fun validCoordinates(value: JSONArray): Boolean = value.length() == 2 &&
    jsonNumber(value.opt(0))?.let { it >= -180 && it <= 180 } == true &&
    jsonNumber(value.opt(1))?.let { it >= -90 && it <= 90 } == true

fun road(a: GeoPoint, b: GeoPoint, mode: String, city: String, toCity: String): Road {
    if (a == b) return Road(0, 0, emptyList())
    val path =
        when (mode) {
            "walking" -> "v3/direction/walking"
            "riding" -> "v4/direction/bicycling"
            "transit" -> "v3/direction/transit/integrated"
            else -> "v3/direction/driving"
        }
    val params =
        mutableMapOf(
            "origin" to "${a.longitude},${a.latitude}",
            "destination" to "${b.longitude},${b.latitude}",
        )
    if (mode == "transit") {
        require(city.isNotBlank() && toCity.isNotBlank()) { "公交缺少城市" }
        params["city"] = city
        params["cityd"] = toCity
    }
    val out = request("/_AMapService/" + path, params)
    val body =
        (out.optJSONObject("route") ?: out.optJSONObject("data"))
            ?: error(out.optString("info", "没有路线"))
    return parseRoad(body, mode)
}

fun parseRoad(body: JSONObject, mode: String): Road {
    val r = body.getJSONArray(if (mode == "transit") "transits" else "paths").getJSONObject(0)
    val paths = mutableListOf<List<GeoPoint>>()
    fun line(s: JSONObject) {
        val pts = s.optString("polyline").split(';').map {
            val parts = it.split(',')
            require(parts.size == 2) { "路线轨迹不完整" }
            val values = JSONArray(parts.map(String::toDouble))
            require(validCoordinates(values)) { "路线坐标无效" }
            GeoPoint(values.getDouble(1), values.getDouble(0))
        }
        require(pts.size >= 2) { "路线轨迹不完整" }
        paths.add(pts)
    }
    r.optJSONArray("steps")?.let { objects(it).forEach(::line) }
    var transitBoardings = 0
    r.optJSONArray("segments")?.let { segments ->
        objects(segments).forEach { s ->
            s.optJSONObject("walking")?.optJSONArray("steps")?.let { objects(it).forEach(::line) }
            val walking = s.optJSONObject("walking")
            require(walking == null || walking.optDouble("distance", 0.0) <= 0 || walking.optJSONArray("steps")?.length()?.let { it > 0 } == true) { "步行轨迹不完整" }
            s.optJSONObject("bus")?.optJSONArray("buslines")?.optJSONObject(0)?.let {
                line(it)
                transitBoardings++
            }
            s.optJSONObject("railway")?.takeIf { (it.opt("name") as? String)?.isNotBlank() == true || it.optDouble("distance", 0.0) > 0 }?.let {
                line(it)
                transitBoardings++
            }
            s.optJSONObject("taxi")?.takeIf { it.optDouble("distance", 0.0) > 0 }?.let(::line)
        }
    }
    require(paths.isNotEmpty()) { "路线轨迹不完整" }
    val seconds = r.getInt("duration")
    val meters = r.getInt("distance")
    require(seconds >= 0 && meters >= 0) { "路线耗时或距离无效" }
    return Road(seconds, meters, paths, transitBoardings)
}

@Composable
fun ColumnScope.RouteMap(t: JSONObject, events: List<JSONObject>, focus: String?, pick: (JSONObject) -> Unit) {
    val locations = t.getJSONObject("locations")
    fun loc(e: JSONObject) = locations.optJSONObject(e.optString("locationId"))
    val pts = events.mapNotNull { xy(loc(it)) }
    var roads by
        remember(t, events.map { it.toString() }) { mutableStateOf<List<Road?>>(emptyList()) }
    val segments = events.zipWithNext()
    LaunchedEffect(t, events.map { it.toString() }) {
        roads =
            withContext(Dispatchers.IO) {
                segments.map { (a, b) ->
                    val l = loc(a)
                    val m = loc(b)
                    val p = xy(l)
                    val q = xy(m)
                    ensureActive()
                    if (l == null || m == null || p == null || q == null) null
                    else
                        runCatching {
                                road(
                                    p,
                                    q,
                                    eventMode(a),
                                    l.optString("city", t.optString("city")),
                                    m.optString("city", t.optString("city")),
                                )
                            }
                            .getOrNull()
                }
            }
    }
    Text(
        if (segments.isNotEmpty() && roads.isEmpty()) "正在查询 ${segments.size} 段路线…"
        else "已取得 ${roads.filterNotNull().size} 段路线 · ${roads.count{it==null}} 段未取得"
    )
    if (pts.isEmpty()) {
        Text("这些地点尚未定位，请在地点编辑中搜索并确认地址。")
        return
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val map = remember {
        MapView(ctx).apply {
            setMultiTouchControls(true)
            setTileSource(
                object : OnlineTileSourceBase("AMap-2D", 2, 18, 256, ".png", arrayOf(base)) {
                    override fun getTileURLString(tile: Long) =
                        base +
                            "/_AMapTile?x=" +
                            MapTileIndex.getX(tile) +
                            "&y=" +
                            MapTileIndex.getY(tile) +
                            "&z=" +
                            MapTileIndex.getZoom(tile)
                }
            )
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    LaunchedEffect(pts) {
        map.post {
            val focused = events.find { it.optString("id") == focus }?.let { xy(loc(it)) }
            if (focused != null) {
                map.controller.setZoom(15.0)
                map.controller.setCenter(focused)
            } else if (pts.distinct().size == 1) {
                map.controller.setZoom(14.0)
                map.controller.setCenter(pts.first())
            } else map.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts), false, 75)
        }
    }
    AndroidView({ map }, Modifier.fillMaxWidth().weight(1f).clipToBounds()) { view ->
        view.overlays.clear()
        roads
            .filterNotNull()
            .flatMap { it.geometry }
            .forEach { points ->
                view.overlays.add(
                    Polyline(view).apply {
                        setPoints(points)
                        outlinePaint.color = android.graphics.Color.rgb(43, 115, 141)
                        outlinePaint.strokeWidth = 9f
                    }
                )
            }
        events.forEach { e ->
            xy(loc(e))?.let { p ->
                view.overlays.add(
                    Marker(view).apply {
                        position = p
                        title = e.title()
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setOnMarkerClickListener { _, _ ->
                            pick(e)
                            true
                        }
                    }
                )
            }
        }
        view.invalidate()
    }
    Text("地图数据 © 高德地图", style = MaterialTheme.typography.labelSmall)
    Column(Modifier.fillMaxWidth().weight(0.3f, fill = false).heightIn(max = 144.dp)
        .verticalScroll(rememberScrollState())) {
      roads.forEachIndexed { i, r ->
        Text(
            "${i+1}. " +
                events[i].title() +
                " → " +
                events[i + 1].title() +
                "   " +
                (r?.let { "%.1f 公里 · %d 分钟".format(it.meters / 1000.0, (it.seconds + 59) / 60) }
                    ?: "未取得路线"),
            style = MaterialTheme.typography.bodySmall,
        )
      }
    }
}

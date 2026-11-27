package me.travel.journal.platform

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.hypot
import me.travel.journal.jsonNumber
import me.travel.journal.modes
import me.travel.journal.objects
import me.travel.journal.validCoordinates
import org.json.JSONArray
import org.json.JSONObject

internal data class ExportMapRoute(val from: JSONArray, val to: JSONArray, val color: Int, val roads: List<List<JSONArray>>)

internal fun exportMapRoutes(sections: List<JSONObject>, locations: JSONObject, city: String, includeRoads: Boolean): List<ExportMapRoute> =
    sections.filter { it.optString("id").isNotEmpty() }.flatMap { day ->
        val plan = day.optJSONObject("plan")
        val legs = plan?.optJSONArray("legs")?.let(::objects).orEmpty()
        objects(day.getJSONArray("events")).zipWithNext().mapNotNull { (event, next) ->
            val fromLoc = locations.optJSONObject(event.optString("locationId")) ?: return@mapNotNull null
            val toLoc = locations.optJSONObject(next.optString("locationId")) ?: return@mapNotNull null
            val from = fromLoc.optJSONArray("lnglat")?.takeIf(::validCoordinates) ?: return@mapNotNull null
            val to = toLoc.optJSONArray("lnglat")?.takeIf(::validCoordinates) ?: return@mapNotNull null
            if (from.getDouble(0) == to.getDouble(0) && from.getDouble(1) == to.getDouble(1)) return@mapNotNull null
            val route = event.optJSONObject("routeToNext")
            val leg = legs.firstOrNull { it.optString("from") == event.optString("id") && it.optString("to") == next.optString("id") }
            val mode = if (plan == null) route?.optString("mode").orEmpty() else leg?.optString("mode").orEmpty()
            if (mode !in modes) return@mapNotNull null
            val roads = if (!includeRoads) emptyList() else if (plan != null && leg != null) {
                plannedRoads(leg, mode, fromLoc, toLoc, city)
            } else {
                val geometry = route?.optJSONObject("geometry")
                if (geometry?.optString("mode") == mode && geometry.optString("source") in setOf("amap-web-service", "amap-sdk")) {
                    readPaths(geometry.optJSONArray("paths")).takeIf { paths ->
                        paths.isNotEmpty() && near(paths.first().first(), from) && near(paths.last().last(), to)
                    }.orEmpty()
                } else emptyList()
            }
            ExportMapRoute(from, to, routeColor(event), roads)
        }
    }

private fun plannedRoads(leg: JSONObject, mode: String, from: JSONObject, to: JSONObject, city: String): List<List<JSONArray>> {
    val estimate = leg.optJSONObject("estimate") ?: return emptyList()
    val query = estimate.optJSONObject("query") ?: return emptyList()
    val matching = estimate.optString("status") == "real" && jsonNumber(estimate.opt("seconds"))?.let { it >= 0 } == true &&
        leg.optString("queryState") !in listOf("pending", "changed", "failed", "cancelled") && leg.optString("transitPreference") != "subway" &&
        from.optBoolean("resolved") && to.optBoolean("resolved") && query.optString("mode") == mode &&
        query.optJSONArray("from")?.toString() == from.optJSONArray("lnglat")?.toString() &&
        query.optJSONArray("to")?.toString() == to.optJSONArray("lnglat")?.toString() &&
        query.optString("fromCity") == from.optString("city", city) && query.optString("toCity") == to.optString("city", city) &&
        query.optString("transitPreference") == leg.optString("transitPreference") &&
        query.opt("strategy").takeUnless { it == JSONObject.NULL } == leg.opt("strategy").takeUnless { it == JSONObject.NULL }
    return if (matching) readPaths(estimate.optJSONArray("paths")) else emptyList()
}

private fun readPaths(paths: JSONArray?): List<List<JSONArray>> = (0 until (paths?.length() ?: 0)).mapNotNull { index ->
    val path = paths?.optJSONArray(index) ?: return@mapNotNull null
    val points = (0 until path.length()).map { path.optJSONArray(it) }
    if (points.size >= 2 && points.all { it != null && validCoordinates(it) }) points.filterNotNull() else null
}

private fun near(a: JSONArray, b: JSONArray): Boolean {
    val lat = b.getDouble(1)
    val x = (a.getDouble(0) - b.getDouble(0)) * cos(Math.toRadians(lat))
    return hypot(x, a.getDouble(1) - lat) * 111_200 < 175 // Legacy paths can snap POIs to nearby roads.
}

// Web route-guidance.js daylight colors and time-slots.js representative hours.
private val hourColors = intArrayOf(0xff31566b.toInt(), 0xff3b657b.toInt(), 0xff47768c.toInt(), 0xff53879b.toInt(), 0xff6196a8.toInt())
private val hourBands = intArrayOf(0, 0, 0, 0, 0, 0, 0, 1, 2, 3, 3, 4, 4, 4, 3, 3, 2, 1, 0, 0, 0, 0, 0, 0)
private val slotHours = mapOf("morning" to 9, "noon" to 12, "afternoon" to 15, "evening" to 20)

private fun routeColor(event: JSONObject): Int {
    val minute = jsonNumber(event.opt("fixedStart")) ?: jsonNumber(event.optJSONObject("sourceFacts")?.opt("arrival"))
    val hour = minute?.let { Math.floorMod(kotlin.math.floor(it / 60).toInt(), 24) } ?: slotHours[event.optString("timeSlot")]
    return if (hour == null) 0xff6e6a63.toInt() else hourColors[hourBands[hour]]
}

internal fun drawExportRouteOverlay(canvas: Canvas, frame: RectF, routes: List<ExportMapRoute>, project: (JSONArray) -> PointF) {
    if (routes.isEmpty()) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    val boundary = Path().apply { addRoundRect(frame, 27f, 27f, Path.Direction.CW) }
    val saved = canvas.save()
    canvas.clipPath(boundary)
    val dash = DashPathEffect(floatArrayOf(13f, 10f), 0f)
    for (route in routes.sortedBy { it.roads.isNotEmpty() }) {
        val real = route.roads.isNotEmpty()
        val points = route.roads.ifEmpty { listOf(listOf(route.from, route.to)) }
        val paths = points.map { line ->
            Path().apply {
                line.map(project).forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
        }
        paint.pathEffect = if (real) null else dash
        paint.color = Color.WHITE
        paint.strokeWidth = if (real) 11f else 8f
        paths.forEach { canvas.drawPath(it, paint) }
        paint.color = route.color
        paint.alpha = 245
        paint.strokeWidth = if (real) 7f else 4f
        paths.forEach { canvas.drawPath(it, paint) }
        if (real) {
            val measurement = paths.map { PathMeasure(it, false) }.maxByOrNull { it.length }
            if (measurement != null && measurement.length >= 20f) {
                val point = FloatArray(2)
                val tangent = FloatArray(2)
                if (measurement.getPosTan(measurement.length / 2, point, tangent)) {
                    val (x, y) = point
                    val (dx, dy) = tangent
                    val arrow = Path().apply {
                        moveTo(x - dx * 4 - dy * 3, y - dy * 4 + dx * 3)
                        lineTo(x + dx * 2, y + dy * 2)
                        lineTo(x - dx * 4 + dy * 3, y - dy * 4 - dx * 3)
                    }
                    paint.color = Color.WHITE
                    paint.strokeWidth = 2f
                    canvas.drawPath(arrow, paint)
                }
            }
        }
    }
    if (routes.any { it.roads.isEmpty() }) {
        val text = "虚线 · 示意连线"
        paint.style = Paint.Style.FILL
        paint.pathEffect = null
        paint.textSize = 18f
        val right = frame.right - 15
        val top = frame.top + 12
        val left = right - paint.measureText(text) - 18
        paint.color = Color.WHITE
        canvas.drawRoundRect(left, top, right, top + 28, 7f, 7f, paint)
        paint.color = 0xff6e6a63.toInt()
        canvas.drawText(text, left + 9, top + 20, paint)
    }
    canvas.restoreToCount(saved)
}

/** Web .custom-marker scaled down only when neighboring pins would overlap. */
internal fun drawExportMapPin(canvas: Canvas, point: PointF, otherPoints: List<PointF>) {
    val neighbor = otherPoints.asSequence().filter { it !== point }.minOfOrNull { hypot(it.x - point.x, it.y - point.y) }
    val radius = neighbor?.let { (it * 0.46f).coerceIn(3.0f, 13f) } ?: 13f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.WHITE
    canvas.drawCircle(point.x, point.y, radius, paint)
    paint.color = 0xffc95f4a.toInt()
    canvas.drawCircle(point.x, point.y, radius / 3.5f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = (radius / 6.5f).coerceAtLeast(1.2f)
    paint.alpha = 217
    canvas.drawCircle(point.x, point.y, radius - paint.strokeWidth / 2, paint)
}

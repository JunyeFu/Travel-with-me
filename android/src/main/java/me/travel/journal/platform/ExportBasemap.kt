package me.travel.journal.platform

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.util.JsonReader
import java.io.IOException
import java.util.zip.GZIPInputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONArray

internal data class ExportMapVisit(val number: Int, val coordinate: JSONArray, val knownGcj02: Boolean)

/** Draws an optional, locally packaged OSM road and water extract in WGS84. */
class ExportBasemap(private val assets: AssetManager) {
    private data class Coordinate(val lon: Double, val lat: Double)
    private data class Viewport(val center: Coordinate, val unit: Double, val lonRatio: Double, val frame: RectF) {
        fun project(lon: Double, lat: Double) = PointF(
            frame.centerX() + ((lon - center.lon) * lonRatio / unit).toFloat(),
            frame.centerY() - ((lat - center.lat) / unit).toFloat(),
        )
    }

    internal fun draw(canvas: Canvas, frame: RectF, visits: List<ExportMapVisit>, routes: List<ExportMapRoute>): List<Pair<PointF, String>>? {
        if (visits.any { !it.knownGcj02 }) return null
        val groups = visits.groupBy { toWgs84(it.coordinate.getDouble(0), it.coordinate.getDouble(1)) }
        return try {
            assets.open("export-basemap-osm.dat").use { asset ->
                JsonReader(GZIPInputStream(asset).reader(Charsets.UTF_8)).use { input ->
                    input.beginObject()
                    check(input.nextName() == "bounds")
                    input.beginArray()
                    val bounds = DoubleArray(4) { input.nextDouble() }
                    input.endArray()
                    val view = fit(frame, bounds, groups.keys) ?: return null
                    val labels = groups.map { (coordinate, stops) ->
                        view.project(coordinate.lon, coordinate.lat) to stops.joinToString("、") { it.number.toString() }
                    }
                    check(input.nextName() == "features")
                    val layers = readVisible(input, view)
                    if (layers.all { it.isEmpty() }) return null
                    drawGeometry(canvas, frame, layers, labels.map { it.first })
                    drawExportRouteOverlay(canvas, frame, routes) { point ->
                        val coordinate = toWgs84(point.getDouble(0), point.getDouble(1))
                        view.project(coordinate.lon, coordinate.lat)
                    }
                    labels
                }
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun fit(frame: RectF, bounds: DoubleArray, points: Set<Coordinate>): Viewport? {
        val west = points.minOf { it.lon }
        val east = points.maxOf { it.lon }
        val south = points.minOf { it.lat }
        val north = points.maxOf { it.lat }
        val middleLat = (south + north) / 2
        val ratio = cos(middleLat * PI / 180)
        val unit = maxOf((east - west) * ratio / (frame.width() - 164), (north - south) / (frame.height() - 132), 0.000024)
        val halfLon = frame.width() * unit / (2 * ratio)
        val halfLat = frame.height() * unit / 2
        if (east > bounds[2] || west < bounds[0] || north > bounds[3] || south < bounds[1] ||
            halfLon * 2 > bounds[2] - bounds[0] || halfLat * 2 > bounds[3] - bounds[1]) return null
        val lon = ((west + east) / 2).coerceIn(bounds[0] + halfLon, bounds[2] - halfLon)
        val lat = middleLat.coerceIn(bounds[1] + halfLat, bounds[3] - halfLat)
        val view = Viewport(Coordinate(lon, lat), unit, ratio, frame)
        val safe = RectF(frame).apply { inset(32f, 64f) }
        return view.takeIf { points.all { p -> it.project(p.lon, p.lat).let { xy -> safe.contains(xy.x, xy.y) } } }
    }

    private data class Shape(val path: Path, val name: String?, val namePoint: PointF?)

    private fun readVisible(input: JsonReader, view: Viewport): List<List<Shape>> {
        val layers = List(8) { mutableListOf<Shape>() }
        val bounds = RectF()
        input.beginArray()
        while (input.hasNext()) {
            input.beginArray()
            val kind = input.nextInt()
            if (kind == 0 && view.unit > 0.00010) {
                input.skipValue()
                input.skipValue()
                input.endArray()
                continue
            }
            val path = Path()
            var namePoint: PointF? = null
            fun ring() {
                input.beginArray()
                var first = true
                while (input.hasNext()) {
                    val xy = view.project(input.nextInt() / 1_000_000.0, input.nextInt() / 1_000_000.0)
                    if (first) path.moveTo(xy.x, xy.y) else path.lineTo(xy.x, xy.y)
                    first = false
                    if (kind == 6 && namePoint == null && view.frame.contains(xy.x, xy.y)) namePoint = xy
                }
                input.endArray()
                if (kind == 7) path.close()
            }
            if (kind == 7) {
                path.fillType = Path.FillType.EVEN_ODD
                input.beginArray()
                while (input.hasNext()) ring()
                input.endArray()
            } else ring()
            val name = if (input.peek() == android.util.JsonToken.NULL) { input.nextNull(); null } else input.nextString()
            input.endArray()
            @Suppress("DEPRECATION") // The overload without the unused argument requires Android 36.
            path.computeBounds(bounds, true)
            if (bounds.right >= view.frame.left && bounds.left <= view.frame.right &&
                bounds.bottom >= view.frame.top && bounds.top <= view.frame.bottom) {
                layers[kind].add(Shape(path, name, namePoint))
            }
        }
        input.endArray()
        input.endObject()
        return layers
    }

    private fun drawGeometry(canvas: Canvas, frame: RectF, layers: List<List<Shape>>, markers: List<PointF>) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
        val round = Path().apply { addRoundRect(frame, 27f, 27f, Path.Direction.CW) }
        val saved = canvas.save()
        canvas.clipPath(round)
        canvas.drawColor(Color.rgb(238, 243, 241))
        paint.color = Color.rgb(166, 206, 219)
        layers[7].forEach { canvas.drawPath(it.path, paint) }
        paint.color = Color.rgb(133, 183, 202)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        layers[6].forEach { canvas.drawPath(it.path, paint) }
        val widths = floatArrayOf(1f, 2f, 3f, 5f, 6f, 7f)
        for ((kind, width) in widths.withIndex()) {
            paint.color = Color.rgb(221, 215, 205)
            paint.strokeWidth = width + 1.5f
            layers[kind].forEach { canvas.drawPath(it.path, paint) }
            paint.color = if (kind < 3) Color.rgb(255, 252, 245) else Color.rgb(250, 229, 188)
            paint.strokeWidth = width
            layers[kind].forEach { canvas.drawPath(it.path, paint) }
        }
        paint.textSize = 19f
        layers[6].firstNotNullOfOrNull { shape ->
            val name = shape.name?.takeIf(String::isNotBlank) ?: return@firstNotNullOfOrNull null
            val point = shape.namePoint ?: return@firstNotNullOfOrNull null
            val width = paint.measureText(name)
            val safe = point.x + width < frame.right - 12 && point.y > frame.top + 45 && point.y < frame.bottom - 55
            if (safe && markers.none { p -> p.x in (point.x - 40)..(point.x + width + 40) && abs(p.y - point.y) < 44 }) name to point else null
        }?.let { (name, point) ->
            paint.strokeWidth = 4f
            paint.color = Color.rgb(238, 243, 241)
            canvas.drawText(name, point.x, point.y, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(44, 100, 121)
            canvas.drawText(name, point.x, point.y, paint)
        }
        val credit = "© OpenStreetMap contributors  ·  https://www.openstreetmap.org/copyright"
        paint.style = Paint.Style.FILL
        paint.textSize = 16f
        paint.color = Color.rgb(255, 252, 247)
        val left = frame.left + 14
        val bottom = frame.bottom - 7
        canvas.drawRoundRect(left, bottom - 27, left + paint.measureText(credit) + 16, bottom, 5f, 5f, paint)
        paint.color = Color.rgb(51, 66, 74)
        canvas.drawText(credit, left + 8, bottom - 8, paint)
        canvas.restoreToCount(saved)
    }

    /** Same inverse iteration and coefficients as js/building-coordinates.js. */
    private fun toWgs84(lon: Double, lat: Double): Coordinate {
        if (lon !in 72.004..137.8347 || lat !in 0.8293..55.8271) return Coordinate(lon, lat)
        var currentLon = lon
        var currentLat = lat
        repeat(3) {
            val x = currentLon - 105
            val y = currentLat - 35
            val harmonic = (20 * sin(6 * x * PI) + 20 * sin(2 * x * PI)) * 2 / 3
            val root = 0.2 * sqrt(abs(x))
            val dy = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + root + harmonic +
                (20 * sin(y * PI) + 40 * sin(y * PI / 3)) * 2 / 3 +
                (160 * sin(y * PI / 12) + 320 * sin(y * PI / 30)) * 2 / 3
            val dx = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x)) + harmonic +
                (20 * sin(x * PI) + 40 * sin(x * PI / 3)) * 2 / 3 +
                (150 * sin(x * PI / 12) + 300 * sin(x * PI / 30)) * 2 / 3
            val rad = currentLat * PI / 180
            val eccentricity = 0.006693421622965943
            val magic = 1 - eccentricity * sin(rad) * sin(rad)
            currentLon = lon - (dx * 180) / (6378245 / sqrt(magic) * cos(rad) * PI)
            currentLat = lat - (dy * 180) / (6378245 * (1 - eccentricity) / (magic * sqrt(magic)) * PI)
        }
        return Coordinate(currentLon, currentLat)
    }
}

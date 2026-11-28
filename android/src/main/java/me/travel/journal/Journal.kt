package me.travel.journal

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AtomicFile
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import me.travel.journal.platform.ExportBasemap
import me.travel.journal.platform.ExportMapRoute
import me.travel.journal.platform.ExportMapVisit
import me.travel.journal.platform.drawExportMapPin
import me.travel.journal.platform.drawExportRouteOverlay
import me.travel.journal.platform.exportMapRoutes
import org.json.JSONArray
import org.json.JSONObject

fun objects(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }

fun obj(vararg fields: Pair<String, Any?>) =
    JSONObject().apply { fields.forEach { (k, v) -> put(k, v) } }

fun uid() = UUID.randomUUID().toString()

val slots =
    linkedMapOf(
        "morning" to "上午",
        "noon" to "中午",
        "afternoon" to "下午",
        "evening" to "晚上",
        "" to "未定",
    )
val modes = linkedMapOf("walking" to "步行", "driving" to "驾车", "transit" to "公交", "riding" to "骑行")

fun day(name: String) = obj("id" to uid(), "title" to name, "events" to JSONArray())

fun trip(name: String, city: String) =
    obj(
        "id" to uid(),
        "title" to name,
        "city" to city,
        "locations" to JSONObject(),
        "days" to JSONArray().put(day("第一天")),
        "unscheduled" to JSONArray(),
    )

fun JSONObject.title() = optString("title")

fun export(w: JSONObject) =
    obj(
            "format" to "travel-with-me.workspace",
            "formatVersion" to 1,
            "schemaVersion" to 6,
            "exportedAt" to java.time.Instant.now().toString(),
            "workspace" to w,
        )
        .toString(2)

fun parse(raw: String): JSONObject {
    val root = JSONObject(raw)
    require(root.optInt("schemaVersion", root.optInt("version", 0)) <= 6) { "文件版本过高" }
    val w = root.optJSONObject("workspace") ?: root
    val trips = objects(w.getJSONArray("trips"))
    require(trips.size in 0..3 && trips.map { it.getString("id") }.distinct().size == trips.size) {
        "最多 3 条独立路线"
    }
    for (t in trips) {
        val loc = t.getJSONObject("locations")
        loc.keys().forEach { id ->
            val place = loc.getJSONObject(id)
            if (!place.isNull("lnglat")) require(place.optJSONArray("lnglat")?.let(::validCoordinates) == true) {
                "${place.optString("name", id)}：坐标无效"
            }
        }
        val days = objects(t.getJSONArray("days"))
        require(days.isNotEmpty() && days.map { it.getString("id") }.distinct().size == days.size) {
            "日期无效"
        }
        val events =
            days.flatMap { objects(it.getJSONArray("events")) } +
                objects(t.getJSONArray("unscheduled"))
        events.forEach(::validateEventTime)
        require(
            events.map { it.getString("id") }.distinct().size == events.size &&
                events.all {
                    it.optString("locationId").isEmpty() ||
                        loc.optJSONObject(it.optString("locationId")) != null
                }
        ) {
            "地点或事件引用无效"
        }
    }
    if (trips.isEmpty()) w.put("activeTripId", JSONObject.NULL)
    else if (trips.none { it.getString("id") == w.optString("activeTripId") })
        w.put("activeTripId", trips.first().getString("id"))
    return w
}

fun firstDayId(w: JSONObject): String = objects(w.getJSONArray("trips"))
    .firstOrNull { it.optString("id") == w.optString("activeTripId") }
    ?.getJSONArray("days")?.optJSONObject(0)?.optString("id").orEmpty()

fun writeAtomic(f: File, text: String) {
    val file = AtomicFile(f)
    val stream = file.startWrite()
    try {
        stream.write(text.toByteArray())
        file.finishWrite(stream)
    } catch (e: Exception) {
        file.failWrite(stream)
        throw e
    }
}

const val base = "http://localhost:8193"

fun request(
    path: String,
    params: Map<String, String> = emptyMap(),
    post: JSONObject? = null,
): JSONObject {
    val query =
        params.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
    val conn =
        URL(base + path + if (query.isEmpty()) "" else "?" + query).openConnection()
            as HttpURLConnection
    try {
        conn.connectTimeout = 12000
        conn.readTimeout = 120000
        if (post != null) {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(post.toString().toByteArray()) }
        }
        val success = conn.responseCode in 200..299
        val body =
            (if (success) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
        require(success) {
            runCatching { JSONObject(body).getString("message") }
                .getOrDefault("服务请求失败（" + conn.responseCode + "）")
        }
        return JSONObject(body)
    } finally {
        conn.disconnect()
    }
}

fun places(q: String, city: String): List<JSONObject> {
    val r =
        request(
            "/_AMapService/v3/place/text",
            mapOf("keywords" to q, "city" to city, "citylimit" to "true", "offset" to "6"),
        )
    require(r.optString("status") == "1") { r.optString("info") }
    return objects(r.getJSONArray("pois")).also { candidates -> candidates.forEach { placeCoordinates(it) } }
}

fun placeCoordinates(p: JSONObject): JSONArray {
    val xy = p.getString("location").split(",").map(String::toDouble)
    return JSONArray(xy).also { require(validCoordinates(it)) { "候选地点坐标无效" } }
}

fun applyPlace(loc: JSONObject, p: JSONObject) {
    val xy = placeCoordinates(p)
    loc.put("name", p.getString("name"))
        .put("addr", p.optString("address"))
        .put("lnglat", xy)
        .put("resolved", true)
        .put("city", p.optString("cityname"))
}

fun guideDraft(result: JSONObject, city: String): JSONObject {
    val t =
        trip(
            result.optString("title_suggestion").ifBlank { "攻略行程" },
            city.ifBlank { result.optString("city") },
        )
    val days = JSONArray()
    val locations = t.getJSONObject("locations")
    val groups =
        objects(result.getJSONArray("events"))
            .filter { it.optString("place_name").isNotBlank() }
            .groupBy {
                val rawDay = it.opt("day")
                val n = if (rawDay is String) rawDay.toDoubleOrNull() else jsonNumber(rawDay)
                if (n != null && n.isFinite() && n % 1.0 == 0.0 && n >= 1 && n <= 30) n.toInt() else 0
            }
            .toSortedMap()
    require(groups.isNotEmpty()) { "没有提取到地点" }
    groups.forEach { (n, events) ->
        val d = day("第 ${n} 天")
        if (n > 0) days.put(d)
        val container = if (n > 0) d.getJSONArray("events") else t.getJSONArray("unscheduled")
        events.forEach { e ->
            val name = e.getString("place_name")
            val id = uid()
            locations.put(id, obj("name" to name, "query" to name, "resolved" to false))
            container.put(
                obj(
                    "id" to uid(),
                    "title" to name,
                    "locationId" to id,
                    "timeSlot" to e.optString("time_slot"),
                    "note" to e.optString("note"),
                    "sourceQuote" to e.optString("source_quote"),
                    "sourceFacts" to e.optJSONObject("time_facts")?.let { JSONObject(it.toString()) },
                )
            )
        }
    }
    if (days.length() == 0) days.put(day("第一天"))
    return t.put("days", days)
}

fun confirmGuideDraft(draft: JSONObject): JSONObject {
    val next = JSONObject(draft.toString())
    val events = objects(next.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } + objects(next.getJSONArray("unscheduled"))
    events.forEach { event ->
        val duration = event.optJSONObject("sourceFacts")?.optJSONObject("duration")
        val lo = jsonNumber(duration?.opt("min"))
        val hi = jsonNumber(duration?.opt("max"))
        if (event.isNull("visit") && lo != null && hi != null && lo >= 0 && hi >= lo)
            event.put("visit", obj("min" to lo, "max" to hi, "source" to "guide"))
    }
    return next
}

fun eventMode(event: JSONObject): String {
    val legacy = event.optJSONObject("routeToNext")
    val manual = legacy?.takeIf { it.optBoolean("manual") }?.optString("mode")?.takeIf { it in modes }
    val guide = event.optJSONObject("sourceFacts")?.optJSONObject("transport")?.optString("mode")?.takeIf { it in modes }
    return manual ?: guide ?: legacy?.optString("mode")?.takeIf { it in modes } ?: "walking"
}

data class LongImageOptions(val dayId: String? = null, val notes: Boolean = true,
    val transport: Boolean = false, val unscheduled: Boolean = false)

fun renderImage(t: JSONObject, notes: Boolean, transport: Boolean, unscheduled: Boolean): Bitmap =
    renderLongImage(t, LongImageOptions(notes = notes, transport = transport, unscheduled = unscheduled))

/** Actual layout uses each block's drawing font. The existing 620-line export bound is retained. */
fun renderLongImage(t: JSONObject, options: LongImageOptions, extension: JSONObject? = null, cover: Bitmap? = null, basemap: ExportBasemap? = null): Bitmap {
    val blocks = mutableListOf<Pair<Int, (Canvas, Float) -> Unit>>()
    var lines = 0
    val width = 900
    val margin = 32
    val documentWidth = width - 2 * margin
    val ink = Color.rgb(48, 39, 31)
    val muted = Color.rgb(111, 98, 86)
    val rule = Paint().apply { color = Color.rgb(230, 222, 214) }
    fun text(value: String, size: Float = 43f, lineHeight: Int = 64, color: Int = ink, weight: Int = Typeface.NORMAL) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create("sans-serif", weight)
            fontFeatureSettings = "tnum"
        }
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, documentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .setLineSpacing((lineHeight - (paint.fontMetrics.descent - paint.fontMetrics.ascent)).coerceAtLeast(0f), 1f)
            .setMaxLines(620).build()
        lines += layout.lineCount
        require(lines < 620 && layout.getLineEnd(layout.lineCount - 1) == value.length) { "行程过长，请分次导出" }
        val height = maxOf(layout.height, lineHeight)
        blocks.add(height to { canvas, y ->
            canvas.save()
            canvas.translate(margin.toFloat(), y + (height - layout.height) / 2f)
            layout.draw(canvas)
            canvas.restore()
        })
    }
    fun secondary(value: String) = text(value, size = 37f, lineHeight = 54, color = muted)
    fun gap() { blocks.add(21 to { _, _ -> }) }
    val days = objects(t.getJSONArray("days"))
    require(options.dayId.isNullOrEmpty() || days.any { it.getString("id") == options.dayId }) { "所选日期已不存在" }
    val selected = days.filter { options.dayId == null || it.getString("id") == options.dayId }
    val singleDay = selected.singleOrNull()?.takeIf { !options.dayId.isNullOrEmpty() }
    val tripTitle = if (singleDay == null) t.title() else "${t.title()} · Day ${days.indexOf(singleDay) + 1}"
    text(tripTitle, weight = Typeface.BOLD)
    val subtitle = when {
        singleDay != null -> singleDay.title()
        options.dayId == "" -> "未排期"
        else -> t.optString("city")
    }
    if (subtitle.isNotBlank()) {
        gap()
        text(subtitle, color = muted)
    }
    if (cover != null) {
        gap()
        val scale = minOf(documentWidth.toFloat() / cover.width, 540f / cover.height)
        val coverWidth = cover.width * scale
        val height = cover.height * scale
        blocks.add(height.toInt() to { canvas, y ->
            canvas.drawBitmap(cover, null, RectF((width - coverWidth) / 2, y, (width + coverWidth) / 2, y + height),
                Paint(Paint.FILTER_BITMAP_FLAG))
        })
    }
    val sections = selected + if ((options.unscheduled || options.dayId == "") && t.getJSONArray("unscheduled").length() > 0)
        listOf(obj("title" to "未排期", "events" to t.getJSONArray("unscheduled"))) else emptyList()
    val locations = t.getJSONObject("locations")
    val visits = sections.flatMap { objects(it.getJSONArray("events")) }.mapIndexedNotNull { index, event ->
        val location = locations.optJSONObject(event.optString("locationId")) ?: return@mapIndexedNotNull null
        val coordinate = location.optJSONArray("lnglat")?.takeIf(::validCoordinates) ?: return@mapIndexedNotNull null
        ExportMapVisit(index + 1, coordinate, location.optBoolean("resolved") && location.optString("source") == "amap-web-service")
    }
    if (visits.size >= 2) {
        val routes = exportMapRoutes(sections, locations, t.optString("city"), includeRoads = false)
        gap()
        blocks.add(424 to { canvas, y ->
            val frame = RectF(margin.toFloat(), y, (width - margin).toFloat(), y + 424f)
            val labels = basemap?.draw(canvas, frame, visits, routes)
            if (labels == null) drawLongImageLocations(canvas, frame, visits, routes)
            else drawLongImageMapLabels(canvas, frame, labels, geographic = true)
        })
    }
    for (section in sections) {
        val dayIndex = days.indexOf(section)
        if (section !== singleDay && !(dayIndex < 0 && options.dayId == "")) {
            gap()
            text(if (dayIndex >= 0) "Day ${dayIndex + 1} · ${section.title()}" else "未排期", weight = Typeface.BOLD)
        }
        val events = objects(section.getJSONArray("events"))
        val legs = section.optJSONObject("plan")?.optJSONArray("legs")?.let(::objects).orEmpty()
        fun traffic(leg: JSONObject?, label: String) {
            if (leg == null) return
            val mode = modes[leg.optString("mode")] ?: return
            val estimate = leg.optJSONObject("estimate")
            val seconds = jsonNumber(estimate?.opt("seconds"))
            val real = estimate?.optString("status") == "real" && seconds != null && seconds >= 0 &&
                leg.optString("queryState") !in listOf("pending", "failed", "cancelled", "changed") && leg.optString("transitPreference") != "subway"
            secondary("$label · $mode" + if (real) " · ${kotlin.math.ceil(seconds!! / 60).toInt()}分钟" else " · 耗时待查询")
        }
        events.forEachIndexed { index, event ->
            gap()
            if (options.transport && legs.isNotEmpty()) traffic(legs.getOrNull(index), "前往此站")
            val fixed = jsonNumber(event.opt("fixedStart"))
            val visit = event.optJSONObject("visit")
            val exactStay = jsonNumber(visit?.opt("min"))?.takeIf { it > 0 && it == jsonNumber(visit?.opt("max")) }
            val time = if (fixed == null) slots[event.optString("timeSlot")]
            else dayClock(fixed * 60) + if (exactStay == null) "" else "—${dayClock((fixed + exactStay) * 60)}"
            if (!time.isNullOrBlank()) {
                secondary(time)
                gap()
            }
            text(event.title(), weight = Typeface.BOLD)
            val location = locations.optJSONObject(event.optString("locationId"))
            location?.optString("addr")?.takeIf(String::isNotBlank)?.let(::secondary)
            extension?.optJSONObject("events")?.optJSONObject(event.getString("id"))?.optJSONArray("customInfo")?.let { details ->
                objects(details).forEach { secondary("${it.getString("name")}：${it.getString("value")}") }
            }
            if (options.notes) event.optString("note").takeIf(String::isNotBlank)?.let(::secondary)
            if (options.transport && legs.isEmpty()) traffic(event.optJSONObject("routeToNext"), "下一段")
            gap()
            blocks.add(2 to { canvas, y ->
                canvas.drawRect(margin.toFloat(), y, (width - margin).toFloat(), y + 2, rule)
            })
        }
        if (options.transport && legs.size == events.size + 1) traffic(legs.last(), "前往终点")
    }
    val bitmap = Bitmap.createBitmap(width, 2 * margin + blocks.sumOf { it.first }, Bitmap.Config.RGB_565)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    var y = margin.toFloat()
    blocks.forEach { (height, draw) -> draw(canvas, y); y += height }
    return bitmap
}

private fun drawLongImageLocations(canvas: Canvas, frame: RectF, points: List<ExportMapVisit>, routes: List<ExportMapRoute>) {
    val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(111, 98, 86); textSize = 32f }
    val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 247, 246) }
    canvas.drawRoundRect(frame, 27f, 27f, paper)
    canvas.drawText("地点示意", frame.left + 27f, frame.top + 52f, label)

    val visits = points.groupBy { it.coordinate.getDouble(0) to it.coordinate.getDouble(1) }
    val minLng = visits.keys.minOf { it.first }
    val maxLat = visits.keys.maxOf { it.second }
    val lngSpan = (visits.keys.maxOf { it.first } - minLng).takeIf { it > 0 } ?: 1.0
    val latSpan = (maxLat - visits.keys.minOf { it.second }).takeIf { it > 0 } ?: 1.0
    fun project(coordinate: Pair<Double, Double>): PointF {
        val x = frame.left + 48f + ((coordinate.first - minLng) / lngSpan * (frame.width() - 96f)).toFloat()
        val y = frame.top + 105f + ((maxLat - coordinate.second) / latSpan * (frame.height() - 178f)).toFloat()
        return PointF(x, y)
    }
    drawExportRouteOverlay(canvas, frame, routes) { project(it.getDouble(0) to it.getDouble(1)) }
    val labels = visits.map { (coordinate, group) -> project(coordinate) to group.joinToString("、") { it.number.toString() } }
    drawLongImageMapLabels(canvas, frame, labels, geographic = false)
}

private fun drawLongImageMapLabels(canvas: Canvas, frame: RectF, labels: List<Pair<PointF, String>>, geographic: Boolean) {
    val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(111, 98, 86); textSize = 27f }
    val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (geographic) Color.rgb(255, 252, 247) else Color.rgb(245, 247, 246) }
    val topInset = if (geographic) 44f else 59f
    val bottomInset = if (geographic) 38f else 8f
    val markerPoints = labels.map { it.first }
    val used = labels.mapTo(mutableListOf()) { (point, _) ->
        RectF(point.x - 12f, point.y - 12f, point.x + 12f, point.y + 12f)
    }
    val offsets = listOf(0, -1, 1, -2, 2, -3, 3, -4, 4, -5, 5)
    val placed = labels.map { (point, numbers) ->
        label.textScaleX = 1f
        val scale = minOf(1f, (frame.width() - 32f) / label.measureText(numbers))
        label.textScaleX = scale
        val textWidth = minOf(frame.width() - 32f, label.measureText(numbers))
        fun bounds(x: Float, baseline: Float): RectF {
            val left = x.coerceIn(frame.left + 16f, frame.right - 16f - textWidth)
            return RectF(left - 3f, baseline + label.ascent() - 3f, left + textWidth + 3f, baseline + label.descent() + 3f)
        }
        val position = offsets.asSequence().flatMap { offset ->
            val baseline = point.y + 9f + offset * 33f
            sequenceOf(bounds(point.x + 16f, baseline), bounds(point.x - 16f - textWidth, baseline))
        }.firstOrNull { rect ->
            rect.top >= frame.top + topInset && rect.bottom <= frame.bottom - bottomInset && used.none { RectF.intersects(it, rect) }
        } ?: bounds(point.x + 16f, point.y + 9f)
        used.add(position)
        Triple(position, numbers, scale)
    }
    labels.zip(placed).forEach { (entry, placement) ->
        val (point, _) = entry
        val (position, _, _) = placement
        if (point.y !in position.top..position.bottom) {
            val endX = point.x.coerceIn(position.left, position.right)
            val endY = point.y.coerceIn(position.top, position.bottom)
            canvas.drawLine(point.x, point.y, endX, endY, label)
        }
        drawExportMapPin(canvas, point, markerPoints)
    }
    for ((position, numbers, scale) in placed) {
        label.textScaleX = scale
        canvas.drawRoundRect(position, 7f, 7f, paper)
        canvas.drawText(numbers, position.left + 3f, position.top - label.ascent() + 3f, label)
    }
}

fun shareImage(ctx: Context, bitmap: Bitmap): Intent {
    val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "行程长图-${uid()}.png")
    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    return Intent.createChooser(
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .apply { clipData = android.content.ClipData.newRawUri("行程长图", uri) }
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "分享行程长图",
    )
}

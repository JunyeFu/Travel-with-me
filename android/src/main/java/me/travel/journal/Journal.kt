package me.travel.journal

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.util.AtomicFile
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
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

fun renderImage(t: JSONObject, notes: Boolean, transport: Boolean, unscheduled: Boolean): Bitmap {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 31f }
    val wrapped = mutableListOf<String>()
    fun line(text: String) {
        val chars = text.toCharArray()
        var offset = 0
        do {
            var window = minOf(chars.size - offset, kotlin.math.ceil(810f / p.textSize).toInt().coerceAtLeast(1))
            var count = if (window == 0) 0 else p.breakText(chars, offset, window, 810f, null)
            while (count == window && window < chars.size - offset) {
                window = minOf(chars.size - offset, window * 2)
                count = p.breakText(chars, offset, window, 810f, null)
            }
            if (chars.isNotEmpty()) count = count.coerceAtLeast(1)
            wrapped.add(text.substring(offset, offset + count))
            require(wrapped.size < 620) { "行程过长，请分次导出" }
            offset += count
        } while (offset < chars.size)
    }
    line(t.title())
    line(t.optString("city") + "  ·  随行手账")
    val days = objects(t.getJSONArray("days"))
    val sections = days + if (unscheduled && t.getJSONArray("unscheduled").length() > 0)
        listOf(obj("title" to "未排期", "events" to t.getJSONArray("unscheduled"))) else emptyList()
    for ((i, d) in sections.withIndex()) {
        line("")
        line(if (i < days.size) "DAY ${i + 1}   " + d.title() else "未排期")
        for (e in objects(d.getJSONArray("events"))) {
            line((slots[e.optString("timeSlot")] ?: "") + "   " + e.title())
            if (transport) e.optJSONObject("routeToNext")?.optString("mode")?.let { modes[it] }?.let { line("下一段 · " + it) }
            if (notes && e.optString("note").isNotBlank()) line(e.optString("note"))
        }
    }
    val bitmap = Bitmap.createBitmap(900, 180 + wrapped.size * 54, Bitmap.Config.RGB_565)
    val c = Canvas(bitmap)
    c.drawColor(Color.rgb(248, 244, 233))
    p.color = Color.rgb(173, 76, 49)
    p.textSize = 24f
    c.drawText("TRAVEL WITH ME   /   随行手账", 42f, 54f, p)
    wrapped.forEachIndexed { i, line ->
        p.color = if (line.startsWith("DAY")) Color.rgb(173, 76, 49) else Color.rgb(35, 59, 48)
        p.textSize = if (i == 0) 42f else 31f
        c.drawText(line, 42f, 126f + i * 54, p)
    }
    return bitmap
}

fun shareImage(ctx: Context, bitmap: Bitmap): Intent {
    val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "行程长图.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    return Intent.createChooser(
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "分享行程长图",
    )
}

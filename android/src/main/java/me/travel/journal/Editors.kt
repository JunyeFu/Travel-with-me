package me.travel.journal

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.*

@Composable
fun Choice(
    label: String,
    options: List<Pair<String, String>>,
    value: String,
    change: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Action(label + " · " + (options.firstOrNull { it.first == value }?.second ?: "未选")) {
            open = true
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (key, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        change(key)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
fun EventEditor(
    ctx: Context,
    t: JSONObject,
    days: List<JSONObject>,
    di: Int,
    items: JSONArray,
    e: JSONObject?,
    close: () -> Unit,
    showMap: () -> Unit,
    save: () -> Unit,
) {
    val locs = t.getJSONObject("locations")
    val oldLoc = locs.optJSONObject(e?.optString("locationId").orEmpty())
    var title by remember { mutableStateOf(e?.title().orEmpty()) }
    var note by remember { mutableStateOf(e?.optString("note").orEmpty()) }
    var slot by remember { mutableStateOf(e?.optString("timeSlot").orEmpty()) }
    var dest by remember { mutableIntStateOf(di) }
    var mode by remember {
        mutableStateOf(e?.optJSONObject("routeToNext")?.optString("mode") ?: "walking")
    }
    var place by remember { mutableStateOf(oldLoc?.optString("name").orEmpty()) }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    var pois by remember { mutableStateOf(emptyList<JSONObject>()) }
    var status by remember { mutableStateOf("") }
    var visit by remember { mutableStateOf(e?.optJSONObject("visit")?.optString("min").orEmpty()) }
    var maxVisit by remember {
        mutableStateOf(e?.optJSONObject("visit")?.optString("max").orEmpty())
    }
    var fixed by remember {
        mutableStateOf(
            e?.takeIf { !it.isNull("fixedStart") }?.getInt("fixedStart")?.let(::clockText).orEmpty()
        )
    }
    val index = objects(items).indexOf(e)
    val scope = rememberCoroutineScope()
    DialogPage(if (e == null) "添加地点" else "编辑地点", close) {
        Field(title, "行程标题") { title = it }
        Field(note, "备注") { note = it }
        Choice("时段", slots.toList(), slot) { slot = it }
        Choice(
            "安排到",
            days.mapIndexed { i, d -> i.toString() to "Day ${i+1} · " + d.title() } +
                (days.size.toString() to "未排期"),
            dest.toString(),
        ) {
            dest = it.toInt()
        }
        Choice("下一段交通", modes.toList(), mode) { mode = it }
        if (status.isNotBlank()) Text(status, color = clay)
        fun persist() {
            if (title.isBlank()) {
                status = "请填写行程标题"
                return
            }
            val lo = visit.toIntOrNull()
            val hi = maxVisit.toIntOrNull() ?: lo
            val minute = minute(fixed)
            if (
                (visit.isNotBlank() || maxVisit.isNotBlank()) &&
                    (lo == null || hi == null || lo < 0 || hi < lo)
            ) {
                status = "停留区间无效"
                return
            }
            if (fixed.isNotBlank() && minute == null) {
                status = "固定开始时间请填 HH:mm"
                return
            }
            val event = e ?: obj("id" to uid(), "icon" to "place")
            event.put("title", title).put("note", note).put("timeSlot", slot)
            if (e == null || e.optJSONObject("routeToNext")?.optString("mode") != mode)
                event.put("routeToNext", obj("mode" to mode, "manual" to true))
            if (lo != null) event.put("visit", obj("min" to lo, "max" to hi))
            else event.remove("visit")
            if (minute != null) event.put("fixedStart", minute) else event.remove("fixedStart")
            if (oldLoc == null || selected != null || oldLoc.optString("name") != place) {
                val id = uid()
                val name = place.ifBlank { title }
                val l =
                    obj(
                        "name" to name,
                        "query" to name,
                        "resolved" to false,
                        "city" to t.optString("city"),
                    )
                selected?.let { applyPlace(l, it) }
                locs.put(id, l)
                event.put("locationId", id)
            }
            if (dest != di || e == null) {
                if (index >= 0) items.remove(index)
                (days.getOrNull(dest)?.getJSONArray("events") ?: t.getJSONArray("unscheduled")).put(
                    event
                )
            }
            save()
        }
        Button(onClick = { persist() }) { Text("保存地点") }
        Field(place, "地点名称或地址") {
            place = it
            selected = null
            pois = emptyList()
        }
        Action("搜索候选地址") {
            val q = place.ifBlank { title }
            if (q.isNotBlank()) {
                status = "正在搜索"
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { places(q, t.optString("city")) } }
                        .onSuccess {
                            pois = it
                            status = if (it.isEmpty()) "没有匹配的地点" else "请核对候选地址"
                        }
                        .onFailure { status = it.localizedMessage.orEmpty() }
                }
            }
        }
        pois.forEach { p ->
            TextButton(
                onClick = {
                    selected = p
                    place = p.getString("name")
                    pois = emptyList()
                    status = "已选地址，保存后生效"
                }
            ) {
                Text(p.optString("name") + " · " + p.optString("address"))
            }
        }
        if (oldLoc != null && xy(oldLoc) != null) Action("在地图中查看") { showMap() }
        if (oldLoc != null && xy(oldLoc) != null)
            Action("打开外部地图") {
                val p = xy(oldLoc)!!
                val uri =
                    Uri.parse("https://uri.amap.com/navigation")
                        .buildUpon()
                        .appendQueryParameter(
                            "to",
                            "${p.longitude},${p.latitude}," + oldLoc.getString("name"),
                        )
                        .appendQueryParameter("coordinate", "gaode")
                        .build()
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    .onFailure { status = "没有能打开地图的应用" }
            }
        Field(visit, "最短停留（分钟）") { visit = it }
        Field(maxVisit, "最长停留（分钟）") { maxVisit = it }
        Field(fixed, "固定开始时间（可选）") { fixed = it }
        if (index >= 0) {
            Strip {
                if (index > 0)
                    Action("上移") {
                        val other = items.get(index - 1)
                        items.put(index - 1, e)
                        items.put(index, other)
                        save()
                    }
                if (index < items.length() - 1)
                    Action("下移") {
                        val other = items.get(index + 1)
                        items.put(index + 1, e)
                        items.put(index, other)
                        save()
                    }
            }
            var confirm by remember { mutableStateOf(false) }
            Action(if (confirm) "确认移除" else "移除地点") {
                if (confirm) {
                    items.remove(index)
                    save()
                } else confirm = true
            }
        }
    }
}

fun minute(s: String): Int? {
    val m = Regex("""(\d{1,2}):(\d{2})""").matchEntire(s) ?: return null
    val h = m.groupValues[1].toInt()
    val n = m.groupValues[2].toInt()
    return if (h in 0..23 && n in 0..59) h * 60 + n else null
}

fun clockText(n: Int) = String.format(Locale.ROOT, "%02d:%02d", n / 60 % 24, n % 60)

@Composable
fun PlanEditor(t: JSONObject, d: JSONObject, close: () -> Unit, save: () -> Unit) {
    val e = objects(d.getJSONArray("events"))
    val locations = t.getJSONObject("locations")
    val choices =
        locations
            .keys()
            .asSequence()
            .map { it to locations.getJSONObject(it).optString("name") }
            .toList()
    if (choices.isEmpty()) {
        DialogPage("当天时间评估", close) { Text("先添加地点再评估") }
        return
    }
    val old = d.optJSONObject("plan")
    val start = old?.optJSONObject("start")
    val end = old?.optJSONObject("end")
    var from by remember {
        mutableStateOf(
            start?.optString("locationId")
                ?: e.firstOrNull()?.optString("locationId")
                ?: choices.first().first
        )
    }
    var to by remember {
        mutableStateOf(
            end?.optString("locationId")
                ?: e.lastOrNull()?.optString("locationId")
                ?: choices.last().first
        )
    }
    var depart by remember { mutableStateOf(clockText(start?.optInt("minute", 540) ?: 540)) }
    var arrive by remember { mutableStateOf(clockText(end?.optInt("minute", 1080) ?: 1080)) }
    var tomorrow by remember { mutableStateOf((end?.optInt("minute") ?: 0) >= 1440) }
    var travelDate by remember {
        mutableStateOf(old?.optString("travelDate").orEmpty().takeUnless { it == "null" }.orEmpty())
    }
    var options by remember { mutableStateOf(false) }
    val nodes =
        listOf("start" to from) +
            e.map { it.getString("id") to it.optString("locationId") } +
            ("end" to to)
    val prior = old?.optJSONArray("legs")?.let(::objects).orEmpty()
    val selected =
        remember(nodes) {
            mutableStateListOf<String>().apply {
                nodes.zipWithNext().forEachIndexed { i, (a, b) ->
                    add(
                        prior
                            .find {
                                it.optString("from") == a.first && it.optString("to") == b.first
                            }
                            ?.optString("mode")
                            ?.takeIf { it in modes }
                            ?: e.getOrNull(i - 1)
                                ?.optJSONObject("routeToNext")
                                ?.optString("mode")
                                ?.takeIf { it in modes }
                            ?: "walking"
                    )
                }
            }
        }
    var pending by
        remember(from, to, depart, arrive, tomorrow, travelDate, selected.toList()) {
            mutableStateOf<JSONObject?>(null)
        }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DialogPage("当天时间评估", close) {
        Choice("出发地点", choices, from) { from = it }
        Field(depart, "出发时间") { depart = it }
        Choice("结束地点", choices, to) { to = it }
        Field(arrive, "希望抵达时间") { arrive = it }
        Action(if (tomorrow) "次日抵达 ✓" else "当日抵达") { tomorrow = !tomorrow }
        Button(
            enabled = !busy,
            onClick = {
                val a = minute(depart)
                val b = minute(arrive)?.plus(if (tomorrow) 1440 else 0)
                if (a == null || b == null || b <= a) {
                    result = "请检查起止时间"
                    return@Button
                }
                if (
                    travelDate.isNotBlank() &&
                        runCatching { java.time.LocalDate.parse(travelDate) }.isFailure
                ) {
                    result = "日期请填 YYYY-MM-DD"
                    return@Button
                }
                val chosen = selected.toList()
                busy = true
                result = "查询首尾和站间交通…"
                scope.launch {
                    val legs =
                        withContext(Dispatchers.IO) {
                            nodes.zipWithNext().mapIndexed { i, (s, f) ->
                                val la = locations.optJSONObject(s.second)
                                val lb = locations.optJSONObject(f.second)
                                val p = xy(la)
                                val q = xy(lb)
                                val mode = chosen[i]
                                val l =
                                    obj(
                                        "from" to s.first,
                                        "to" to f.first,
                                        "fromLocationId" to s.second,
                                        "toLocationId" to f.second,
                                        "mode" to mode,
                                        "modeSource" to "user",
                                    )
                                if (p != null && q != null)
                                    runCatching {
                                            road(
                                                p,
                                                q,
                                                mode,
                                                la.optString("city", t.optString("city")),
                                                lb.optString("city", t.optString("city")),
                                            )
                                        }
                                        .onSuccess { r ->
                                            l.put(
                                                "estimate",
                                                obj(
                                                    "status" to "real",
                                                    "seconds" to r.seconds,
                                                    "paths" to
                                                        JSONArray(
                                                            r.geometry.map { line ->
                                                                line.map {
                                                                    listOf(
                                                                        it.longitude,
                                                                        it.latitude,
                                                                    )
                                                                }
                                                            }
                                                        ),
                                                    "distance" to r.meters,
                                                    "query" to
                                                        obj(
                                                            "mode" to mode,
                                                            "from" to la.getJSONArray("lnglat"),
                                                            "to" to lb.getJSONArray("lnglat"),
                                                            "fromCity" to
                                                                la.optString(
                                                                    "city",
                                                                    t.optString("city"),
                                                                ),
                                                            "toCity" to
                                                                lb.optString(
                                                                    "city",
                                                                    t.optString("city"),
                                                                ),
                                                        ),
                                                ),
                                            )
                                        }
                                l
                            }
                        }
                    pending =
                        JSONObject(old?.toString() ?: "{}")
                            .put("start", obj("locationId" to from, "minute" to a))
                            .put("end", obj("locationId" to to, "minute" to b))
                            .put("legs", JSONArray(legs))
                            .apply {
                                if (travelDate.isBlank()) remove("travelDate")
                                else put("travelDate", travelDate)
                            }
                    val ready =
                        legs.all { it.has("estimate") } &&
                            e.all { it.optJSONObject("visit") != null }
                    result =
                        if (!ready)
                            "资料待补：${legs.count{!it.has("estimate")}} 段交通、${e.count{it.optJSONObject("visit")==null}} 个停留区间"
                        else {
                            fun finish(bound: String): Int {
                                var seconds = a * 60
                                for ((i, event) in e.withIndex()) {
                                    seconds += legs[i].getJSONObject("estimate").getInt("seconds")
                                    if (!event.isNull("fixedStart"))
                                        seconds = max(seconds, event.getInt("fixedStart") * 60)
                                    seconds += event.getJSONObject("visit").getInt(bound) * 60
                                }
                                return ceil(
                                        (seconds +
                                            legs
                                                .last()
                                                .getJSONObject("estimate")
                                                .getInt("seconds")) / 60.0
                                    )
                                    .toInt()
                            }
                            val lo = finish("min")
                            val hi = finish("max")
                            "预计完成 ${clockText(lo)}–${clockText(hi)} · " +
                                if (lo > b) "超时" else if (hi > b) "可能超时" else "时间充足"
                        }
                    busy = false
                }
            },
        ) {
            Text("查询并评估")
        }
        Text(result, color = clay)
        Action("日期与分段交通") { options = !options }
        if (options) {
            Field(travelDate, "旅行日期（可选）") { travelDate = it }
            nodes.zipWithNext().forEachIndexed { i, (a, b) ->
                Choice(
                    (locations.optJSONObject(a.second)?.optString("name") ?: "起点") +
                        " → " +
                        (locations.optJSONObject(b.second)?.optString("name") ?: "终点"),
                    modes.toList(),
                    selected[i],
                ) {
                    selected[i] = it
                }
            }
        }
        if (result.isNotBlank() && !busy && pending != null)
            Action("保存评估") {
                d.put("plan", pending)
                save()
            }
    }
}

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
    form: EventDraft,
    close: () -> Unit,
    showMap: () -> Unit,
    save: (JSONObject) -> Boolean,
) {
    val locs = t.getJSONObject("locations")
    val oldLoc = locs.optJSONObject(e?.optString("locationId").orEmpty())
    var title by form::title
    var note by form::note
    var slot by form::slot
    var mode by form::mode
    var place by form::place
    var selected by form::selected
    var visit by form::visit
    var maxVisit by form::maxVisit
    var fixed by form::fixed
    var pois by remember { mutableStateOf(emptyList<JSONObject>()) }
    var status by remember { mutableStateOf("") }
    var generation by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    fun invalidateSearch() {
        generation++
        searchJob?.cancel()
        pois = emptyList()
        status = ""
    }
    val index = objects(items).indexOf(e)
    val scope = rememberCoroutineScope()
    fun saveCandidate(candidate: JSONObject) {
        if (!save(candidate)) status = "保存失败，草稿已保留，请重试"
    }
    fun changeItems(change: (JSONArray) -> Unit) {
        val candidate = JSONObject(t.toString())
        val list = candidate.getJSONArray("days").optJSONObject(di)?.getJSONArray("events")
            ?: candidate.getJSONArray("unscheduled")
        change(list)
        saveCandidate(candidate)
    }
    DialogPage(if (e == null) "添加地点" else "编辑地点", close) {
        Field(title, "行程标题") { title = it; if (place.isBlank()) invalidateSearch() }
        Field(note, "备注") { note = it }
        Choice("时段", slots.toList(), slot) { slot = it }
        Choice(
            "安排到",
            days.mapIndexed { i, d -> d.getString("id") to "Day ${i+1} · " + d.title() } +
                ("" to "未排期"),
            form.destinationDayId,
        ) {
            form.destinationDayId = it
        }
        Choice("下一段交通", modes.toList(), mode) { mode = it; form.modeEdited = true }
        if (status.isNotBlank()) Text(status, color = clay)
        fun persist() {
            if (title.isBlank()) {
                status = "请填写行程标题"
                return
            }
            val lo = visit.toDoubleOrNull()?.takeIf { it.isFinite() }
            val hi = maxVisit.toDoubleOrNull()?.takeIf { it.isFinite() }
            val originalFixed = jsonNumber(e?.opt("fixedStart"))
            val originalText = originalFixed?.let { dayClock(it * 60) }.orEmpty()
            val minute = if (fixed == originalText) originalFixed else minute(fixed.removePrefix("次日 "))?.let { it.toDouble() + if (fixed.startsWith("次日 ")) 1440 else 0 }
            if (
                (visit.isNotBlank() && (lo == null || lo < 0)) ||
                    (maxVisit.isNotBlank() && (hi == null || hi < 0)) ||
                    (lo != null && hi != null && hi < lo)
            ) {
                status = "停留区间无效"
                return
            }
            if (fixed.isNotBlank() && minute == null) {
                status = "固定开始时间请填 HH:mm"
                return
            }
            val dest = days.indexOfFirst { it.getString("id") == form.destinationDayId }.let { if (it < 0) days.size else it }
            val candidate = JSONObject(t.toString())
            val nextDays = objects(candidate.getJSONArray("days"))
            val nextItems = nextDays.getOrNull(di)?.getJSONArray("events")
                ?: candidate.getJSONArray("unscheduled")
            val nextLocations = candidate.getJSONObject("locations")
            val event = if (index >= 0) nextItems.getJSONObject(index) else obj("id" to uid(), "icon" to "place")
            event.put("title", title).put("note", note).put("timeSlot", slot)
            if (e == null || form.modeEdited)
                event.put("routeToNext", obj("mode" to mode, "manual" to true))
            if (lo != null || hi != null) {
                val original = e?.optJSONObject("visit")
                val nextVisit = JSONObject(original?.toString() ?: "{}").put("min", lo).put("max", hi)
                if (jsonNumber(original?.opt("min")) != lo || jsonNumber(original?.opt("max")) != hi) nextVisit.put("source", "user")
                event.put("visit", nextVisit)
            }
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
                nextLocations.put(id, l)
                event.put("locationId", id)
            }
            if (dest != di || e == null) {
                if (index >= 0) nextItems.remove(index)
                (nextDays.getOrNull(dest)?.getJSONArray("events") ?: candidate.getJSONArray("unscheduled")).put(
                    event
                )
            }
            saveCandidate(candidate)
        }
        Button(onClick = { persist() }) { Text("保存地点") }
        Field(place, "地点名称或地址") {
            place = it
            selected = null
            invalidateSearch()
        }
        Action("搜索候选地址") {
            val q = place.ifBlank { title }
            if (q.isNotBlank()) {
                invalidateSearch()
                val requestGeneration = generation
                val requestedPlace = place
                val city = t.optString("city")
                status = "正在搜索"
                searchJob = scope.launch {
                    try {
                        val found = withContext(Dispatchers.IO) { places(q, city) }
                        if (generation == requestGeneration && requestedPlace == place && q == place.ifBlank { title }) {
                            pois = found
                            status = if (found.isEmpty()) "没有匹配的地点" else "请核对候选地址"
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        if (error !is java.io.IOException && error !is JSONException && error !is IllegalArgumentException) throw error
                        if (generation == requestGeneration) status = error.localizedMessage.orEmpty()
                    }
                }
            }
        }
        pois.forEach { p ->
            TextButton(
                onClick = {
                    invalidateSearch()
                    selected = JSONObject(p.toString())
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
        Field(fixed, "固定开始时间（可选，次日 HH:mm）") { fixed = it }
        if (index >= 0) {
            Strip {
                if (index > 0)
                    Action("上移") {
                        changeItems { list ->
                            val other = list.get(index - 1)
                            list.put(index - 1, list.get(index))
                            list.put(index, other)
                        }
                    }
                if (index < items.length() - 1)
                    Action("下移") {
                        changeItems { list ->
                            val other = list.get(index + 1)
                            list.put(index + 1, list.get(index))
                            list.put(index, other)
                        }
                    }
            }
            var confirm by remember { mutableStateOf(false) }
            Action(if (confirm) "确认移除" else "移除地点") {
                if (confirm) {
                    changeItems { it.remove(index) }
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
fun PlanEditor(t: JSONObject, d: JSONObject, close: () -> Unit, save: (JSONObject) -> Boolean) {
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
    val initialModes = remember(nodes) {
        nodes.zipWithNext().mapIndexed { i, (a, b) ->
            val previous = prior.find { it.optString("from") == a.first && it.optString("to") == b.first }
            val legacy = e.getOrNull(i - 1)?.optJSONObject("routeToNext")
            val facts = if (i == 0) e.firstOrNull()?.optJSONObject("sourceFacts")?.optJSONObject("startTransport")
                else e.getOrNull(i - 1)?.optJSONObject("sourceFacts")?.optJSONObject("transport")
            val previousMode = previous?.optString("mode")?.takeIf { it in modes }
            val manualMode = legacy?.takeIf { it.optBoolean("manual") }?.optString("mode")?.takeIf { it in modes }
            val guideMode = facts?.optString("mode")?.takeIf { it in modes }
            obj("mode" to (previousMode ?: manualMode ?: guideMode ?: "walking"),
                "source" to (if (previousMode != null) previous?.optString("modeSource", "user") else if (manualMode != null) "user" else if (guideMode != null) "guide" else "missing"),
                "preference" to (if (previousMode != null) previous?.optString("transitPreference") else if (manualMode != null) null else facts?.optString("preference")))
        }
    }
    val selected = remember(initialModes) { mutableStateListOf<String>().apply { addAll(initialModes.map { it.getString("mode") }) } }
    val preferences = remember(initialModes) { mutableStateListOf<String?>().apply { addAll(initialModes.map { it.optString("preference").takeIf { it == "subway" } }) } }
    val modeSources = remember(initialModes) { mutableStateListOf<String>().apply { addAll(initialModes.map { it.getString("source") }) } }
    val inputKey = listOf(t.getString("id"), d.getString("id"), from, to, depart, arrive, tomorrow, travelDate,
        selected.toList(), preferences.toList(), modeSources.toList(), e.map { listOf(it.optString("id"), it.optJSONObject("visit")?.toString(), it.opt("fixedStart")?.toString()) },
        nodes.map { locations.optJSONObject(it.second)?.toString() })
    var pending by remember(inputKey) { mutableStateOf<JSONObject?>(null) }
    var result by remember(inputKey) { mutableStateOf("") }
    var busy by remember(inputKey) { mutableStateOf(false) }
    var queryJob by remember(inputKey) { mutableStateOf<Job?>(null) }
    DisposableEffect(inputKey) { onDispose { queryJob?.cancel() } }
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
                val chosenPreferences = preferences.toList()
                val chosenSources = modeSources.toList()
                busy = true
                result = "查询首尾和站间交通…"
                val requestedFrom = from
                val requestedTo = to
                val requestedDate = travelDate
                val queryLocations = JSONObject(locations.toString())
                queryJob = scope.launch {
                    val legs =
                        withContext(Dispatchers.IO) {
                            nodes.zipWithNext().mapIndexed { i, (s, f) ->
                                ensureActive()
                                val la = queryLocations.optJSONObject(s.second)
                                val lb = queryLocations.optJSONObject(f.second)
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
                                        "modeSource" to chosenSources[i],
                                        "transitPreference" to chosenPreferences[i],
                                    )
                                if (la != null && lb != null && p != null && q != null && chosenPreferences[i] != "subway")
                                    try {
                                        val r = road(
                                                p,
                                                q,
                                                mode,
                                                la.optString("city", t.optString("city")),
                                                lb.optString("city", t.optString("city")),
                                            )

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
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) {
                                        if (error !is java.io.IOException && error !is JSONException && error !is IllegalArgumentException && error !is IllegalStateException) throw error
                                        l.put("queryState", "failed")
                                    }
                                l
                            }
                        }
                    pending =
                        JSONObject(old?.toString() ?: "{}")
                            .put("start", obj("locationId" to requestedFrom, "minute" to a))
                            .put("end", obj("locationId" to requestedTo, "minute" to b))
                            .put("legs", JSONArray(legs))
                            .apply {
                                if (requestedDate.isBlank()) remove("travelDate")
                                else put("travelDate", requestedDate)
                            }
                    val evaluatedDay = JSONObject(d.toString()).put("plan", pending)
                    result = describeDayPlan(evaluatedDay)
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
                        (locations.optJSONObject(b.second)?.optString("name") ?: "终点") +
                        if (preferences[i] == "subway") "（原文地铁偏好待确认）" else "",
                    modes.toList(),
                    selected[i],
                ) {
                    selected[i] = it
                    preferences[i] = null
                    modeSources[i] = "user"
                }
            }
        }
        if (result.isNotBlank() && !busy && pending != null)
            Action("保存评估") {
                val candidate = JSONObject(t.toString())
                objects(candidate.getJSONArray("days")).first { it.getString("id") == d.getString("id") }
                    .put("plan", pending)
                if (!save(candidate)) result = "保存失败，评估已保留，请重试"
            }
    }
}

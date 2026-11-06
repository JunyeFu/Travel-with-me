package me.travel.journal

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.*
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import org.json.*

val ink = Color(0xff242423)
val clay = Color(0xffad503b)
val paper = Color(0xfff5f5f3)
val surface = Color(0xfffcfcfb)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val type = remember { Typography() }
            MaterialTheme(
                typography = type.copy(
                    bodyLarge = type.bodyLarge.copy(fontFeatureSettings = "tnum", lineBreak = LineBreak.Paragraph),
                    bodyMedium = type.bodyMedium.copy(fontFeatureSettings = "tnum", lineBreak = LineBreak.Paragraph),
                    bodySmall = type.bodySmall.copy(fontFeatureSettings = "tnum", lineBreak = LineBreak.Paragraph),
                    labelLarge = type.labelLarge.copy(fontFeatureSettings = "tnum"),
                    labelMedium = type.labelMedium.copy(fontFeatureSettings = "tnum"),
                    labelSmall = type.labelSmall.copy(fontFeatureSettings = "tnum"),
                ),
                colorScheme =
                    lightColorScheme(
                        primary = clay,
                        secondary = ink,
                        background = paper,
                        surface = surface,
                        surfaceVariant = paper,
                        secondaryContainer = paper,
                        onSecondaryContainer = ink,
                        outline = Color.Transparent,
                        outlineVariant = Color.Transparent,
                    )
            ) {
                Journal(this)
            }
        }
    }
}

@Composable
fun Strip(modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).background(surface, RoundedCornerShape(10.dp)).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun Action(text: String, click: () -> Unit) {
    FilledTonalButton(
        onClick = click,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Heading(text: String) {
    Text(text, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = ink)
}

@Composable
fun DialogPage(title: String, close: () -> Unit, actions: (@Composable () -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = close,
        properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.systemBarsPadding().imePadding(), shape = RoundedCornerShape(18.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
                    TextButton(onClick = close) { Text("关闭") }
                }
                HorizontalDivider()
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { body() }
                if (actions != null) {
                    HorizontalDivider()
                    actions()
                }
            }
        }
    }
}

@Composable
fun Field(value: String, label: String, minLines: Int = 1, maxLines: Int = 1, set: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    TextField(
        value, set,
        Modifier.fillMaxWidth().padding(5.dp).onFocusChanged { focused = it.isFocused }.drawBehind {
            if (focused) {
                for ((spread, alpha) in listOf(5.dp to 0.08f, 2.dp to 0.16f)) {
                    val radius = spread.toPx()
                    drawRoundRect(ink.copy(alpha = alpha), Offset(-radius, -radius),
                        Size(size.width + radius * 2, size.height + radius * 2),
                        CornerRadius(8.dp.toPx() + radius))
                }
            }
        },
        label = { Text(label) }, singleLine = maxLines == 1, minLines = minLines, maxLines = maxLines,
        shape = RoundedCornerShape(8.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = paper, unfocusedContainerColor = paper,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
fun Journal(ctx: ComponentActivity) {
    val store = remember { File(ctx.filesDir, "workspace.json") }
    val backup = remember { File(ctx.filesDir, "restore.json") }
    fun load() =
        if (store.exists() || File(store.path + ".bak").exists())
            AtomicFile(store).openRead().bufferedReader().use { it.readText() }
        else ctx.assets.open("beijing.json").bufferedReader().use { it.readText() }
    var raw by remember { mutableStateOf(try { load() } catch (_: IOException) { "" }) }
    val w = remember(raw) {
        try { parse(raw) } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null }
    }
    if (w == null) {
        RecoveryPage(ctx, store, backup, raw) { raw = it }
        return
    }
    var msg by rememberSaveable { mutableStateOf("") }
    fun commit(target: JSONObject): Boolean {
        val json = export(target)
        try {
            writeAtomic(store, json)
        } catch (_: IOException) {
            msg = "保存失败，草稿已保留，请重试"
            return false
        }
        raw = json
        msg = "已保存到本机"
        return true
    }
    val drafts = remember { ViewModelProvider(ctx)[JournalDrafts::class.java] }
    val trips = objects(w.getJSONArray("trips"))
    if (trips.isEmpty()) {
        EmptyJournal(ctx, w, raw, backup, msg, ::commit)
        return
    }
    val t = trips.first { it.getString("id") == w.getString("activeTripId") }
    val days = objects(t.getJSONArray("days"))
    var selectedDayId by rememberSaveable(t.getString("id")) { mutableStateOf(days.firstOrNull()?.optString("id").orEmpty()) }
    val di = if (selectedDayId.isEmpty()) days.size else days.indexOfFirst { it.getString("id") == selectedDayId }.coerceAtLeast(0)
    val d = days.getOrNull(di)
    val events = d?.getJSONArray("events") ?: t.getJSONArray("unscheduled")
    val locs = t.getJSONObject("locations")
    var focus by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf("行程") }
    var modal by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = (days.flatMap { objects(it.getJSONArray("events")) } + objects(t.getJSONArray("unscheduled")))
        .find { it.optString("id") == editingId }
    LaunchedEffect(t.getString("id"), selectedDayId, days.map { it.getString("id") }, modal, editingId) {
        if (selectedDayId.isNotEmpty() && days.none { it.getString("id") == selectedDayId }) {
            selectedDayId = days.firstOrNull()?.optString("id").orEmpty()
            msg = "原日期已移除，已返回有效日期"
        }
        if (modal == "编辑地点" && editingId != null && editing == null) {
            drafts.clear(); modal = ""; editingId = null
            msg = "编辑的地点已移除，已返回行程"
        }
    }
    var incoming by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    fun saveTrip(candidate: JSONObject): Boolean {
        val next = JSONObject(w.toString())
        next.getJSONArray("trips").put(trips.indexOf(t), candidate)
        return commit(next)
    }
    fun edit(e: JSONObject?) {
        msg = ""
        editingId = e?.getString("id")
        modal = "编辑地点"
    }
    val sendFile =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null)
                runCatching {
                        ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use {
                            it.write(export(w))
                        }
                    }
                    .onSuccess { msg = "已导出工作区 JSON" }
                    .onFailure { msg = "导出失败：" + it.localizedMessage }
        }
    val readFile =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                runCatching {
                        ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use {
                            parse(it.readText())
                        }
                    }
                    .onSuccess {
                        incoming = it
                        modal = "导入确认"
                    }
                    .onFailure { msg = "导入失败：" + it.localizedMessage }
        }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val pageTabs: @Composable RowScope.() -> Unit = {
        listOf("行程", "地图", "工具").forEach {
            FilterChip(selected = page == it, onClick = { page = it; msg = "" }, label = { Text(it) })
        }
    }
    val dayTabs: @Composable RowScope.() -> Unit = {
        (days.mapIndexed { i, _ -> "Day ${i+1}" } + "未排期").forEachIndexed { i, s ->
            FilterChip(
                selected = di == i,
                onClick = { selectedDayId = days.getOrNull(i)?.optString("id").orEmpty(); msg = "" },
                label = { Text(s) },
            )
        }
    }
    Column(
        Modifier.fillMaxSize().background(paper).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (landscape) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t.title(), Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.optString("city") + " · ${days.size} 天", color = ink, fontSize = 14.sp)
            }
        } else {
            Heading(t.title())
            Text(t.optString("city") + "   ·   ${days.size} 天", color = ink)
        }
        if (landscape && page != "工具") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Strip(Modifier, content = pageTabs)
                Strip(Modifier.weight(1f), content = dayTabs)
            }
        } else {
            Strip(content = pageTabs)
            if (page != "工具") Strip(content = dayTabs)
        }
        if (msg.isNotEmpty()) Text(msg, color = clay, fontSize = 13.sp)
        key(t.getString("id"), di, page) {
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .then(if (page == "地图") Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (page) {
                    "地图" -> RouteMap(t, objects(events), focus) { edit(it) }
                    "行程" -> {
                        Text(
                            d?.title() ?: "未排期",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = ink,
                        )
                        Strip {
                            Action("添加地点") { edit(null) }
                            if (d != null) Action("评估当天") { modal = "时间评估" }
                            Action("管理日期") { modal = "管理日期" }
                        }
                        objects(events).forEachIndexed { i, e ->
                            Card(
                                onClick = { edit(e) },
                                colors = CardDefaults.cardColors(containerColor = surface),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(15.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        "%02d".format(i + 1) +
                                            "   /   " +
                                            (slots[e.optString("timeSlot")] ?: "未定"),
                                        color = clay,
                                        fontSize = 13.sp,
                                    )
                                    Text(
                                        e.title(),
                                        color = ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp,
                                    )
                                    val l = locs.optJSONObject(e.optString("locationId"))
                                    val placeName = l?.optString("name").orEmpty()
                                    if (placeName.isNotBlank() && placeName != e.title()) Text(placeName, fontSize = 14.sp)
                                    if (e.optString("note").isNotBlank())
                                        Text(e.optString("note"), fontSize = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    else -> {
                        Heading("行程工具")
                        Text("路线", color = clay)
                        Strip {
                            trips.forEach { r ->
                                Action(r.title()) {
                                    val next = JSONObject(w.toString()).put("activeTripId", r.getString("id"))
                                    if (commit(next)) {
                                        selectedDayId = firstDayId(next)
                                        page = "行程"
                                    }
                                }
                            }
                        }
                        Strip {
                            Action("新建路线") { modal = "新建路线" }
                            Action("修改路线") { modal = "修改路线" }
                            Action("AI 攻略") { modal = "AI 攻略" }
                        }
                        HorizontalDivider()
                        Text("备份与分享", color = clay)
                        Action("导入工作区 JSON") {
                            readFile.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                )
                            )
                        }
                        Action("导出工作区 JSON") { sendFile.launch("随行手账.json") }
                        Action("系统分享 JSON") {
                            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                            val file = File(dir, "随行手账.json")
                            try {
                                writeAtomic(file, export(w))
                            } catch (_: IOException) {
                                msg = "分享失败，请重试"
                                return@Action
                            }
                            val uri =
                                androidx.core.content.FileProvider.getUriForFile(
                                    ctx,
                                    ctx.packageName + ".files",
                                    file,
                                )
                            ctx.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND)
                                        .setType("application/json")
                                        .putExtra(Intent.EXTRA_STREAM, uri)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                    "分享可编辑行程",
                                )
                            )
                        }
                        if (backup.exists())
                            Action("恢复上次导入前的工作区") {
                                runCatching { parse(AtomicFile(backup).openRead().bufferedReader().use { it.readText() }) }
                                    .onSuccess { incoming = it; modal = "导入确认" }
                                    .onFailure {
                                        if (it !is IOException && it !is JSONException && it !is IllegalArgumentException) throw it
                                        msg = "恢复点无法读取，请重新导入"
                                    }
                            }
                        Action("分享行程长图") { modal = "分享长图" }
                    }
                }
            }
        }
    }
    val close = {
        if (modal == "编辑地点") { drafts.clear(); editingId = null }
        modal = ""
    }
    when (modal) {
        "编辑地点" ->
            EventEditor(
                ctx,
                t,
                days,
                di,
                events,
                editing,
                drafts.edit(t, editing, days.getOrNull(di)?.optString("id").orEmpty()),
                close,
                {
                    focus = editing?.optString("id")
                    page = "地图"
                    close()
                },
            ) { next ->
                val saved = saveTrip(next)
                if (saved) close()
                saved
            }
        "时间评估" ->
            if (d != null)
                PlanEditor(t, d, close) { next ->
                    val saved = saveTrip(next)
                    if (saved) close()
                    saved
                }
        "管理日期",
        "新建路线",
        "修改路线" ->
            key(modal) {
                var name by remember { mutableStateOf(if (modal == "修改路线") t.title() else "") }
                var city by remember { mutableStateOf(t.optString("city")) }
                DialogPage(modal, close) {
                    if (msg.startsWith("保存失败")) Text(msg, color = clay)
                    Field(name, if (modal == "管理日期") "日期名称" else "路线名称") { name = it }
                    if (modal != "管理日期") Field(city, "城市") { city = it }
                    fun done(dayIndex: Int = di, change: (JSONObject) -> Unit) {
                        val candidate = JSONObject(t.toString())
                        change(candidate)
                        if (saveTrip(candidate)) {
                            selectedDayId = candidate.getJSONArray("days").optJSONObject(dayIndex)?.optString("id").orEmpty()
                            close()
                        }
                    }
                    if (modal == "管理日期") {
                        Action("添加一天") {
                            if (name.isNotBlank()) {
                                done(days.size) { it.getJSONArray("days").put(day(name)) }
                            }
                        }
                        if (d != null) {
                            Action("重命名当天") {
                                if (name.isNotBlank()) {
                                    done { it.getJSONArray("days").getJSONObject(di).put("title", name) }
                                }
                            }
                            if (days.size > 1)
                                Action("移除当天，地点转入未排期") {
                                    done(0) { candidate ->
                                        objects(candidate.getJSONArray("days").getJSONObject(di).getJSONArray("events")).forEach {
                                            candidate.getJSONArray("unscheduled").put(it)
                                        }
                                        candidate.getJSONArray("days").remove(di)
                                    }
                                }
                        }
                    } else {
                        Action("保存路线") {
                            if (name.isNotBlank()) {
                                if (modal == "修改路线") done { it.put("title", name).put("city", city) }
                                else if (trips.size < 3) {
                                    val r = trip(name, city)
                                    val next = JSONObject(w.toString())
                                    next.getJSONArray("trips").put(r)
                                    next.put("activeTripId", r.getString("id"))
                                    if (commit(next)) { selectedDayId = firstDayId(next); close() }
                                } else {
                                    msg = "最多三条路线"
                                    close()
                                    return@Action
                                }
                            }
                        }
                        if (modal == "修改路线" && trips.size > 1) Action("删除这条路线") { modal = "确认删除路线" }
                    }
                }
            }
        "确认删除路线" ->
            DialogPage("删除「" + t.title() + "」？", close) {
                if (msg.startsWith("保存失败")) Text(msg, color = clay)
                Action("确认删除") {
                    val next = JSONObject(w.toString())
                    next.getJSONArray("trips").remove(trips.indexOf(t))
                    next.put("activeTripId", next.getJSONArray("trips").getJSONObject(0).getString("id"))
                    if (commit(next)) { selectedDayId = firstDayId(next); close() }
                }
            }
        "导入确认" ->
            incoming?.let { next ->
                DialogPage("替换当前工作区？", close) {
                    if (msg.startsWith("保存失败")) Text(msg, color = clay)
                    objects(next.getJSONArray("trips")).forEach {
                        Text(it.title() + "  ·  " + it.getJSONArray("days").length() + " 天")
                    }
                    Action("保存恢复点并导入") {
                        try {
                            writeAtomic(backup, raw)
                        } catch (_: IOException) {
                            msg = "保存失败：无法创建恢复点，原工作区未替换"
                            return@Action
                        }
                        if (commit(next)) { selectedDayId = firstDayId(next); page = "行程"; close() }
                    }
                }
            }
        "分享长图" -> ShareDialog(ctx, t, close)
        "AI 攻略" ->
            GuideDialog(t.optString("city"), close, msg) { draft ->
                if (trips.size >= 3) msg = "最多三条路线，请先导出并整理现有路线"
                else {
                    val next = JSONObject(w.toString())
                    next.getJSONArray("trips").put(draft)
                    next.put("activeTripId", draft.getString("id"))
                    if (!commit(next)) return@GuideDialog
                    selectedDayId = firstDayId(next)
                    page = "行程"
                }
                close()
            }
    }
}

@Composable
fun GuideDialog(currentCity: String, close: () -> Unit, saveError: String = "", save: (JSONObject) -> Unit) {
    var text by remember { mutableStateOf("") }
    var city by remember { mutableStateOf(currentCity) }
    var draft by remember { mutableStateOf<JSONObject?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DialogPage("AI 攻略", close, actions = if (draft != null) {
        { draft?.let { r -> Action("确认创建行程") { save(confirmGuideDraft(r)) } } }
    } else null) {
        if (saveError.startsWith("保存失败")) Text(saveError, color = clay)
        if (draft == null) {
            Field(city, "目标城市") { city = it }
            Field(text, "攻略文字（50–5000 字）", minLines = 4, maxLines = 7) { text = it }
            Button(
                enabled = !busy && text.trim().length in 50..5000,
                onClick = {
                    busy = true
                    status = "正在提取攻略…"
                    scope.launch {
                        runCatching {
                                withContext(Dispatchers.IO) {
                                    guideDraft(
                                        request(
                                            "/_ai/extract-guide",
                                            post = obj("text" to text, "cityHint" to city),
                                        ),
                                        city,
                                    )
                                }
                            }
                            .onSuccess {
                                draft = it
                                status = ""
                            }
                            .onFailure { status = it.localizedMessage ?: "提取失败" }
                        busy = false
                    }
                },
            ) {
                Text("提取并预览")
            }
        }
        if (status.isNotBlank()) Text(status)
        draft?.let { r ->
            Heading(r.title())
            objects(r.getJSONArray("days")).forEach { d ->
                Text(d.title(), color = clay)
                objects(d.getJSONArray("events")).forEach { event ->
                    Text("· " + event.title())
                    event.optJSONObject("sourceFacts")?.let { facts ->
                        val duration = facts.optJSONObject("duration")
                        val details = listOfNotNull(
                            jsonNumber(facts.opt("arrival"))?.let { dayClock(it * 60) },
                            duration?.let { numberText(it.opt("min")) + "–" + numberText(it.opt("max")) + " 分钟" },
                            facts.optJSONObject("transport")?.optString("mode")?.let { modes[it] }
                        )
                        if (details.isNotEmpty()) Text(details.joinToString(" · "), fontSize = 14.sp)
                    }
                }
            }
            val unplanned = objects(r.getJSONArray("unscheduled"))
            if (unplanned.isNotEmpty()) {
                Text("未排期", color = clay)
                unplanned.forEach { Text("· " + it.title()) }
            }
            var matching by remember { mutableStateOf(false) }
            Action("逐点核对候选地址") { matching = !matching }
            if (matching) {
                val locations = r.getJSONObject("locations")
                objects(r.getJSONArray("days"))
                    .flatMap { objects(it.getJSONArray("events")) }
                    .forEach { event ->
                        val loc = locations.getJSONObject(event.getString("locationId"))
                        var confirmed by remember { mutableStateOf(loc.optString("addr")) }
                        var candidates by remember { mutableStateOf(emptyList<JSONObject>()) }
                        Action(event.title()) {
                            scope.launch {
                                runCatching {
                                        withContext(Dispatchers.IO) {
                                            places(loc.optString("query"), r.optString("city"))
                                        }
                                    }
                                    .onSuccess {
                                        candidates = it
                                        if (it.isEmpty()) confirmed = "无匹配，可保留待定位地点"
                                    }
                                    .onFailure { confirmed = it.localizedMessage.orEmpty() }
                            }
                        }
                        if (confirmed.isNotBlank()) Text(confirmed)
                        candidates.forEach { p ->
                            TextButton(
                                onClick = {
                                    applyPlace(loc, p)
                                    confirmed = p.optString("name") + " · " + p.optString("address")
                                    candidates = emptyList()
                                }
                            ) {
                                Text(p.optString("name") + " · " + p.optString("address"))
                            }
                        }
                    }
            }
        }
    }
}

@Composable
fun ShareDialog(ctx: ComponentActivity, t: JSONObject, close: () -> Unit) {
    var notes by remember { mutableStateOf(true) }
    var traffic by remember { mutableStateOf(false) }
    var unplanned by remember { mutableStateOf(false) }
    val snapshot = t.toString()
    var result by remember(snapshot, notes, traffic, unplanned) { mutableStateOf<Result<android.graphics.Bitmap>?>(null) }
    LaunchedEffect(snapshot, notes, traffic, unplanned) {
        val includeNotes = notes
        val includeTraffic = traffic
        val includeUnplanned = unplanned
        result = withContext(Dispatchers.Default) { runCatching { renderImage(JSONObject(snapshot), includeNotes, includeTraffic, includeUnplanned) } }
    }
    val image = result?.getOrNull()
    var message by remember { mutableStateOf("") }
    val download =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri
            ->
            if (uri != null && image != null)
                runCatching {
                        ctx.contentResolver.openOutputStream(uri, "wt")!!.use {
                            check(
                                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                            )
                        }
                    }
                    .onSuccess { message = "已保存 PNG" }
                    .onFailure { message = "保存失败" }
        }
    DialogPage("分享长图", close, actions = {
        Strip {
            FilterChip(selected = notes, onClick = { notes = !notes }, label = { Text("备注") })
            FilterChip(selected = traffic, onClick = { traffic = !traffic }, label = { Text("交通") })
            FilterChip(selected = unplanned, onClick = { unplanned = !unplanned }, label = { Text("未排期") })
        }
        if (image != null) Strip {
            Action("保存 PNG") { download.launch(t.title() + ".png") }
            Action("系统分享") { ctx.startActivity(shareImage(ctx, image)) }
        }
        if (message.isNotBlank()) Text(message)
    }) {
        if (image != null) Image(
            image.asImageBitmap(), "行程手账长图预览",
            Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height),
        ) else Text(if (result == null) "正在生成长图…" else result?.exceptionOrNull()?.localizedMessage ?: "无法生成长图")
    }
}

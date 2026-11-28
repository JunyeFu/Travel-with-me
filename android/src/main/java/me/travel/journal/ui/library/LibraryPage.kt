package me.travel.journal.ui.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.launch
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.navigation.JournalScreen
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryPage(
    model: ImportViewModel, actions: ImportActions, deepSeek: DeepSeekClient, amap: AmapClient,
    assets: AssetStore, entryId: String, sourceRoute: String,
    onBack: () -> Unit, onOpenTrip: (String?) -> Unit, onSettings: () -> Unit,
    onServiceSettings: (Provider) -> Unit, onShare: (String) -> Unit, onTripCover: (String) -> Unit,
    onDraftCover: (entryId: String, draftId: String) -> Unit,
    onExplore: (entryId: String, sourceRoute: String, draftId: String?, moreRest: Boolean, preferredTripId: String?) -> Unit, onFullBackup: () -> Unit,
    initialStage: LibraryStage = LibraryStage.library, initialCity: String = "", modelId: String = "",
    modifier: Modifier = Modifier,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult, returningDraft: Boolean = false,
) {
    val openingStage = if (initialStage == LibraryStage.import_trip && sourceRoute == JournalScreen.Tools.pageId)
        LibraryStage.import_source else initialStage
    LaunchedEffect(entryId, actions) { model.bind(actions, deepSeek, amap, entryId, sourceRoute, openingStage, initialCity, modelId) }
    val s = model.state
    val locked = s.busy || s.handoffPending || returningDraft
    val current by actions.changes.collectAsState()
    val workspace = remember(current) { actions.workspace.store.snapshot() }
    val trips = workspace?.getJSONArray("trips")?.let(::objects).orEmpty()
    val full = trips.size >= 3
    val selected = trips.firstOrNull { it.getString("id") == s.selectedTripId }
    val ready = model.isEntry(entryId)
    val preferences = LocalDisplayPreferences.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var launchedEntry by rememberSaveable { mutableStateOf<String?>(null) }
    var launchedTicket by rememberSaveable { mutableStateOf<String?>(null) }
    var importSettings by rememberSaveable(entryId) { mutableStateOf(false) }
    var draftSettings by rememberSaveable(entryId) { mutableStateOf(false) }
    val draft = remember(s.draftJson) { model.draft() }
    val draftIdentity = draft?.optString("id")
    val (selectedEvent, draftDetailsScroll) = if (draftIdentity == null) {
        null to null
    } else {
        key(entryId, draftIdentity) {
            rememberSaveable { mutableStateOf<String?>(null) } to rememberScrollState()
        }
    }
    val selectedDraftEvent = draft?.let { data ->
        val events = ImportActions.allEvents(data)
        events.firstOrNull { it.getString("id") == selectedEvent?.value } ?: events.firstOrNull()
    }
    val pickingPlace = s.stage == LibraryStage.adjust_details && s.placeEventId != null
    val needsGuideSetup = s.stage == LibraryStage.import_source && !s.busy &&
        s.guideState in setOf(GuideState.needs_model, GuideState.not_configured)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val owner = launchedEntry
        if (owner != null) model.fileResult(context, owner, launchedTicket, uri)
        launchedEntry = null; launchedTicket = null
    }
    LaunchedEffect(s.navigationPending, entryId) {
        if (ready && s.navigationPending) onOpenTrip(model.takeNavigation())
    }
    fun back() {
        if (importSettings || draftSettings) {
            importSettings = false
            draftSettings = false
            return
        }
        if (s.placeEventId != null) { model.closePlace(); return }
        if (s.handoffPending) model.cancelHandoff(entryId)
        if (s.busy) { if (s.guideState == GuideState.receiving) model.cancelExtraction(); return }
        when {
            s.replacement != null -> model.resolveReplacement(false)
            needsGuideSetup -> model.dismissGuideRequirement()
            s.preview != null -> model.cancelPreview()
            s.deleting -> model.deletePrompt(false)
            s.menu -> model.dismissMenu()
            s.stage == LibraryStage.edit_name -> model.cancelName()
            s.stage == LibraryStage.adjust_details -> model.enter(LibraryStage.import_source)
            s.stage == LibraryStage.adjust -> model.enter(s.draftBack)
            s.capacityReturn != null && s.stage == LibraryStage.manage_trips -> model.enter(s.capacityReturn)
            s.stage == openingStage && openingStage != LibraryStage.library -> { model.enter(LibraryStage.library); onBack() }
            s.stage != LibraryStage.library -> model.enter(LibraryStage.library)
            else -> { model.leave(entryId); onBack() }
        }
    }
    val view = LocalView.current
    val imeVisible = WindowInsets.isImeVisible
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler {
        val editingImport = importSettings || s.stage == LibraryStage.import_source
        if (editingImport && (imeVisible ||
                ViewCompat.getRootWindowInsets(view.rootView)?.isVisible(WindowInsetsCompat.Type.ime()) == true)) {
            keyboard?.hide()
            focus.clearFocus()
        } else {
            back()
        }
    }
    if (importSettings) {
        LibraryImportOptions(s, ::back, { city, modelId ->
            model.importOptions(city, modelId)
            importSettings = false
        }, modifier)
        return
    }
    if (draftSettings && draft != null) {
        LibraryDraftOptions(draft, selectedDraftEvent, ::back, { name, count, eventId, day ->
            model.editDraftOptions(name, count, eventId, day)
            draftSettings = false
        }, modifier)
        return
    }
    s.replacement?.takeIf { ready }?.let { candidate ->
        val title = remember(candidate.json) { JSONObject(candidate.json).getString("title") }
        LibraryImportDecision("替换草稿？", title,
            "确认后将使用新草稿。保留旧草稿可继续使用原有编辑、封面和攻略。",
            "确认替换", { model.resolveReplacement(true) }, "保留旧草稿", ::back, modifier)
        return
    }
    if (ready && needsGuideSetup) {
        val needsModel = s.guideState == GuideState.needs_model
        LibraryImportDecision("导入攻略",
            if (needsModel) "选择提取模型" else "缺少 DeepSeek 凭据",
            if (needsModel) "攻略与草稿已保留。选择模型后可继续提取。" else "攻略与草稿已保留。填写凭据后可回到导入。",
            if (needsModel) "打开导入参数" else "填写 DeepSeek 凭据", {
                model.dismissGuideRequirement()
                if (needsModel) importSettings = true else onServiceSettings(Provider.DeepSeek)
            }, "返回导入", ::back, modifier)
        return
    }
    if (ready && s.stage == LibraryStage.edit_name) {
        WarmNamePage("行程名称", s.nameText, model::nameText, model::saveName, ::back, modifier,
            enabled = !locked, errorMessage = s.message)
        return
    }
    val title = when (s.stage) {
        LibraryStage.library -> "行程库"
        LibraryStage.new_trip -> "新建行程"
        LibraryStage.import_trip -> "导入行程"
        LibraryStage.edit_name -> "编辑名称"
        LibraryStage.adjust -> "调整草稿"
        LibraryStage.import_source -> "导入文本或文件"
        LibraryStage.adjust_details -> if (pickingPlace) "搜索地点" else "编辑地点与停留"
        LibraryStage.manage_trips -> "管理行程"
    }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("library-page")) {
        LibraryHeader(title, if (s.stage == LibraryStage.library) null else ::back) {
            if (s.stage == LibraryStage.library) IconButton(onSettings) {
                Icon(WarmIcons.settings, "设置", tint = MaterialTheme.colorScheme.onBackground)
            }
        }
        if (!ready) return@Column
        if (returningDraft) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (s.message.isNotBlank()) Text(s.message, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        val contentTop = when {
            s.stage in listOf(LibraryStage.library, LibraryStage.manage_trips) -> 24.dp
            pickingPlace -> 16.dp
            s.stage == LibraryStage.adjust_details -> 19.dp
            else -> 8.dp
        }
        key(s.stage, pickingPlace) {
            val contentScroll = draftDetailsScroll.takeIf { s.stage == LibraryStage.adjust_details && !pickingPlace }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(contentScroll ?: rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = contentTop, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            when (s.stage) {
                LibraryStage.library -> {
                    if (workspace == null) Text("请先恢复工作区", style = MaterialTheme.typography.bodyLarge)
                    else if (trips.isEmpty()) Text("还没有行程", style = MaterialTheme.typography.bodyLarge)
                    if (full) LibraryCapacityCard(model::manageCapacity, !locked)
                    trips.forEach { trip ->
                        LibraryTripCard(trip, workspace?.optString("activeTripId") == trip.getString("id"),
                            { model.openTrip(trip.getString("id")) }, { model.menu(trip.getString("id")) }, !locked)
                    }
                    if (s.draftJson != null) WarmActionButton("继续调整草稿", { model.enter(LibraryStage.adjust) },
                        Modifier.fillMaxWidth(), enabled = !locked, style = WarmActionStyle.tonal)
                }
                LibraryStage.new_trip -> {
                    WarmNameEntry("行程名称", s.newName, { model.openName("new", s.newName) }, enabled = !locked)
                    DayCount(s.dayCount, model::newDays, !locked)
                    CityEntry(s.city, model::city, !locked)
                    if (full) LibraryCapacityCard(model::manageCapacity, !locked)
                }
                LibraryStage.edit_name -> Unit
                LibraryStage.import_trip -> {
                    LibraryActionRow("对话创建", WarmIcons.explore, {
                        scope.launch {
                            if (model.prepareHandoff(entryId, LibraryStage.import_trip))
                                onExplore(entryId, sourceRoute, null, s.moreRest, s.moreRestTripId)
                        }
                    }, !locked)
                    LibraryActionRow("导入示例行程", LibraryIcons.file, model::importExample, !locked && s.createdTripId == null)
                }
                LibraryStage.import_source -> {
                    GuideTextEntry(s.guide, model::guide, !locked)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                        LibraryTonalButton("粘贴攻略", {
                            clipboard.getText()?.text?.let(model::guide) ?: model.message("剪贴板没有文本")
                        }, Modifier.weight(.47f), !locked)
                        if (s.guideState == GuideState.receiving) {
                            LibraryTonalButton("停止提取", model::cancelExtraction, Modifier.weight(.53f))
                        } else WarmActionButton("提取行程", model::extract, Modifier.weight(.53f),
                            enabled = s.guide.isNotBlank() && !locked && s.createdTripId == null)
                    }
                    if (s.guideState == GuideState.receiving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    LibraryActionRow("选择 JSON 文件", LibraryIcons.file, {
                        model.beginFilePick()?.let { ticket ->
                            launchedEntry = entryId
                            launchedTicket = ticket
                            scope.launch {
                                if (model.prepareHandoff(entryId, LibraryStage.import_source))
                                    picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            }
                        }
                    }, !locked && s.pickerTicket == null, showChevron = true)
                    LibraryActionRow("恢复上次工作区", LibraryIcons.restore, model::restorePoint, !locked, showChevron = true)
                    LibraryActionRow("完整备份与恢复", LibraryIcons.download, onFullBackup, !locked, showChevron = true)
                    Spacer(Modifier.height(2.dp))
                    LibraryActionRow("继续编辑草稿", WarmIcons.place, {
                        model.enter(if (s.createdTripId == null) LibraryStage.adjust_details else LibraryStage.adjust)
                    }, !locked && s.draftJson != null, showChevron = true)
                    LibraryTonalButton("导入参数", { importSettings = true }, Modifier.fillMaxWidth(), enabled = !locked)
                }
                LibraryStage.adjust -> draft?.let { draft ->
                    val draftId = draft.getString("id")
                    if (full && s.createdTripId == null) LibraryCapacityCard(model::manageCapacity, !locked)
                    DraftOverview(draft, assets, s.draftCoverAssetId, s.exampleDraft, onCover = {
                        scope.launch {
                            if (model.prepareHandoff(entryId, LibraryStage.adjust, draftId)) onDraftCover(entryId, draftId)
                        }
                    }, enabled = !locked)
                    RestPreference(s.moreRest, model::moreRest, !locked)
                    if (s.createdTripId != null) {
                        val coverPending = !s.adoptedInConversation
                        Text(if (coverPending) "行程已创建，封面待保存" else "行程已创建", style = MaterialTheme.typography.bodyLarge)
                        if (coverPending) WarmActionButton("重试保存封面", model::retryCover, Modifier.fillMaxWidth(), enabled = !locked)
                        WarmActionButton("打开已创建行程", { model.openTrip(s.createdTripId) }, Modifier.fillMaxWidth(), enabled = !locked, style = WarmActionStyle.tonal)
                    } else {
                        WarmActionButton("确认创建", model::adopt, Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 44.dp),
                            enabled = !locked && draft.getString("title").isNotBlank() && !full)
                    }
                    WarmActionButton("继续对话", { scope.launch { if (model.prepareHandoff(entryId, LibraryStage.adjust, draftId)) onExplore(entryId, sourceRoute, draftId, s.moreRest, s.moreRestTripId) } }, Modifier.fillMaxWidth(),
                        enabled = !locked, style = WarmActionStyle.text)
                }
                LibraryStage.adjust_details -> draft?.let { draft ->
                    if (pickingPlace) DraftPlacePicker(s, model, { onServiceSettings(Provider.AMapWeb) })
                    else DraftDetails(draft, selectedDraftEvent, { selectedEvent?.value = it }, s, model)
                }
                LibraryStage.manage_trips -> {
                    if (trips.isEmpty()) Text("还没有行程", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
                    trips.forEach { trip ->
                        val colors = MaterialTheme.colorScheme
                        val tripTitle = trip.getString("title")
                        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).background(colors.surface, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(tripTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(tripTiming(trip), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            LibraryTonalButton("删除", { model.promptTripDeletion(trip.getString("id")) },
                                Modifier.semantics { contentDescription = "$tripTitle，删除" }, enabled = !locked)
                        }
                    }
                }
            }
        } }
        if (s.stage == LibraryStage.library) Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WarmActionButton("新建行程", { model.enter(LibraryStage.new_trip) }, Modifier.weight(1f),
                enabled = !locked && workspace != null && !full, horizontalPadding = 8.dp)
            WarmActionButton("导入行程", { model.enter(LibraryStage.import_trip) }, Modifier.weight(1f),
                enabled = !locked, style = WarmActionStyle.tonal, horizontalPadding = 8.dp)
        }
        if (s.stage == LibraryStage.new_trip) WarmActionButton("创建行程", model::create,
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 28.dp).heightIn(min = 44.dp),
            enabled = !locked && s.newName.isNotBlank() && !full)
        if (s.stage == LibraryStage.adjust_details && !pickingPlace) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryTonalButton("草稿设置", {
                    selectedEvent?.value = selectedDraftEvent?.getString("id")
                    draftSettings = true
                }, Modifier.fillMaxWidth(), enabled = !locked && s.createdTripId == null)
                WarmActionButton("查看草稿", model::previewEditedDraft, Modifier.fillMaxWidth().heightIn(min = 44.dp), enabled = !locked)
            }
        }
    }
    if (s.menu && selected != null && !s.deleting) WarmSheet(model::dismissMenu) {
        val id = selected.getString("id")
        val selectedTitle = selected.getString("title")
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text(selectedTitle, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            LibraryActionRow("打开行程", WarmIcons.trip, { model.openTrip(id) }, !locked, sheet = true)
            HorizontalDivider(thickness = .6.dp, color = MaterialTheme.colorScheme.outline)
            LibraryActionRow("重命名", LibraryIcons.edit, { model.openName("trip", selectedTitle) }, !locked, sheet = true)
            HorizontalDivider(thickness = .6.dp, color = MaterialTheme.colorScheme.outline)
            LibraryActionRow("更换封面", LibraryIcons.photo, { model.dismissMenu(); onTripCover(id) }, !locked, sheet = true)
            HorizontalDivider(thickness = .6.dp, color = MaterialTheme.colorScheme.outline)
            LibraryActionRow("分享行程", LibraryIcons.share, { model.dismissMenu(); onShare(id) }, !locked, sheet = true)
            HorizontalDivider(thickness = .6.dp, color = MaterialTheme.colorScheme.outline)
            WarmActionButton("取消", model::dismissMenu, Modifier.fillMaxWidth().padding(top = 8.dp), style = WarmActionStyle.text)
        }
    }
    if (s.deleting && selected != null) TripDeletion(selected.getString("title"), { model.deletePrompt(false) }, model::deleteSelected, !locked)
    s.preview?.let { preview -> AlertDialog(onDismissRequest = { if (!locked) model.cancelPreview() }, title = { Text("替换核心行程？") }, text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("将替换当前${trips.size}条行程：", style = MaterialTheme.typography.bodyLarge)
            trips.forEach { Text(it.getString("title"), style = MaterialTheme.typography.bodySmall) }
            Text("${preview.label}包含${preview.tripNames.size}条行程：")
            preview.tripNames.forEach { Text(it) }
            Text("本次仅恢复行程核心数据。原行程将保存到核心恢复点。", style = MaterialTheme.typography.bodySmall)
            if (s.message.isNotBlank()) Text(s.message, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton({ model.confirmPreview(replaceCore) }, enabled = !locked) { Text("确认替换") } },
        dismissButton = { TextButton(model::cancelPreview, enabled = !locked) { Text("取消") } }) }
}

@Composable
private fun LibraryImportDecision(
    heading: String, label: String, body: String, primary: String, onPrimary: () -> Unit,
    secondary: String, onBack: () -> Unit, modifier: Modifier,
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LibraryHeader(heading, onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(LocalDisplayPreferences.current.verticalGapDp.dp)) {
            WarmCard {
                Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(body, style = MaterialTheme.typography.bodyLarge)
            }
            WarmActionButton(primary, onPrimary, Modifier.fillMaxWidth())
            WarmActionButton(secondary, onBack, Modifier.fillMaxWidth(), style = WarmActionStyle.tonal)
        }
    }
}

@Composable
private fun LibraryCapacityCard(onManage: () -> Unit, enabled: Boolean) {
    WarmCard {
        Text("已保存 3 条行程", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        Text("删除一条旧行程后即可创建。", style = MaterialTheme.typography.bodyLarge)
        WarmActionButton("管理行程", onManage, Modifier.fillMaxWidth(), enabled = enabled, style = WarmActionStyle.tonal)
    }
}

@Composable
private fun LibraryTripCard(trip: JSONObject, current: Boolean, onOpen: () -> Unit, onMore: () -> Unit, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val preferences = LocalDisplayPreferences.current
    val title = trip.getString("title")
    val height = preferences.cardDensity.minHeightDp.dp
    Surface(Modifier.widthIn(max = 336.dp).fillMaxWidth(preferences.cardWidthRatio), shape = RoundedCornerShape(16.dp), color = colors.surface) {
        Row(Modifier.heightIn(min = height).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = height).clickable(enabled = enabled, onClick = onOpen)
                .padding(vertical = preferences.cardDensity.paddingDp.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RouteThumbnail(trip, Modifier.width(96.dp).aspectRatio(18f / 7f))
                    if (current) Box(Modifier.widthIn(min = 84.dp).heightIn(min = 24.dp)
                        .background(colors.background, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text("当前行程", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(tripTiming(trip), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    if (current) Text("${ImportActions.allEvents(trip).size}个地点", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            IconButton(onMore, enabled = enabled) {
                Icon(WarmIcons.more, "$title，更多", tint = colors.onSurface)
            }
        }
    }
}

private fun tripTiming(trip: JSONObject) =
    listOf(trip.optString("city"), "${trip.getJSONArray("days").length()}天").filter(String::isNotBlank).joinToString(" · ")

@Composable
private fun RouteThumbnail(trip: JSONObject, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val artwork = when (trip.getString("id")) {
        "demo-trip-bj-may" -> "beijing-route.png"
        "demo-trip-hz-slow" -> "hangzhou-route.png"
        else -> null
    }
    if (artwork != null) {
        val bitmap = libraryArtwork(artwork)
        if (bitmap != null) {
            Image(bitmap, null, modifier.clip(shape), contentScale = ContentScale.Crop)
            return
        }
    }
    val locations = trip.getJSONObject("locations")
    val points = ImportActions.allEvents(trip).mapNotNull { e -> locations.optJSONObject(e.optString("locationId"))?.optJSONArray("lnglat")?.takeIf(::validCoordinates) }
    val color = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceVariant
    if (points.isEmpty()) Box(modifier.clip(shape).background(surface), contentAlignment = Alignment.Center) {
        Icon(WarmIcons.map, "地点尚未定位", tint = color)
    } else Canvas(modifier.clip(shape).background(surface)) {
        val xs = points.map { it.getDouble(0) }; val ys = points.map { it.getDouble(1) }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val scale = maxOf(maxX - minX, maxY - minY)
        val positions = points.map { p -> if (scale == 0.0) Offset(size.width / 2, size.height / 2) else Offset(
            (8 + ((p.getDouble(0) - (minX + maxX) / 2) / scale + .5) * (size.width - 16)).toFloat(),
            (8 + (.5 - (p.getDouble(1) - (minY + maxY) / 2) / scale) * (size.height - 16)).toFloat()) }
        if (positions.size > 1) {
            val path = Path().apply { moveTo(positions[0].x, positions[0].y); positions.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        positions.forEach { drawCircle(color, 2.dp.toPx(), it) }
    }
}

@Composable
private fun DayCount(count: Int, onChange: (Int) -> Unit, enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
            .background(colors.surface).clickable(enabled = enabled) { expanded = true }
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("行程天数", Modifier.weight(.46f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            Text("${count}天", Modifier.weight(.54f), style = MaterialTheme.typography.titleSmall)
            Icon(WarmIcons.chevron, null, Modifier.size(20.dp), tint = colors.onSurface)
        }
        DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 320.dp)) {
            (1..30).forEach { n -> DropdownMenuItem({ Text("${n}天") }, { onChange(n); expanded = false }) }
        }
    }
}

@Composable
private fun DraftDetails(draft: JSONObject, selected: JSONObject?, select: (String) -> Unit, s: LibraryState, model: ImportViewModel) {
    val days = objects(draft.getJSONArray("days"))
    val groups = days.mapIndexed { index, day ->
        daySummary(index, day) to objects(day.getJSONArray("events"))
    } + ("未排期" to objects(draft.getJSONArray("unscheduled")))
    val selectedId = selected?.getString("id")
    val (focused, remaining) = groups.partition { (_, events) -> events.any { it.getString("id") == selectedId } }
    (focused + remaining).forEach { (title, events) ->
        if (events.isNotEmpty()) {
            Text(title, Modifier.fillMaxWidth().padding(bottom = 6.dp), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            DraftEventRows(events, selected, select, draft, s, model)
        }
    }
}

@Composable
private fun DraftEventRows(events: List<JSONObject>, selected: JSONObject?, select: (String) -> Unit,
    draft: JSONObject, s: LibraryState, model: ImportViewModel) {
    val locations = draft.getJSONObject("locations")
    val selectedId = selected?.getString("id")
    val current = events.firstOrNull { it.getString("id") == selectedId }
    if (current != null) key(selectedId) {
        val location = locations.getJSONObject(current.getString("locationId"))
        DraftEvent(current, location, s, model)
    }
    events.filterNot { it.getString("id") == selectedId }.forEach { event ->
        val id = event.getString("id")
        val title = locations.getJSONObject(event.getString("locationId")).getString("name")
        LibraryActionRow(title, WarmIcons.place, { select(id) }, enabled = !s.busy && !s.handoffPending, showChevron = true)
    }
}

@Composable
private fun DraftEvent(event: JSONObject, location: JSONObject, s: LibraryState, model: ImportViewModel) {
    val id = event.getString("id")
    val colors = MaterialTheme.colorScheme
    val locked = s.busy || s.handoffPending
    val canEdit = !locked && s.createdTripId == null
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface) {
        Column(Modifier.padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(location.getString("name"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                LibraryTonalButton("更换地点", { model.choosePlace(id) }, enabled = canEdit)
            }
            DraftField("备注", event.optString("note"), "未填写", { model.eventNote(id, it) }, canEdit)
            Spacer(Modifier.height(11.dp))
            val visit = event.optJSONObject("visit")
            val min = numberText(visit?.opt("min"))
            val max = numberText(visit?.opt("max"))
            DraftField("预计停留", min.takeIf { it == max }.orEmpty(),
                if (min != max) "$min–$max 分钟" else "未填写",
                { model.eventStay(id, it.toIntOrNull()) }, canEdit, numeric = true)
            val duration = event.optJSONObject("sourceFacts")?.optJSONObject("duration")
            if (duration != null) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(id in s.adoptedDurations, { model.adoptDuration(id, it) }, enabled = canEdit)
                Text("采用停留候选：${numberText(duration.opt("min"))}–${numberText(duration.opt("max"))}分钟", style = MaterialTheme.typography.bodyLarge)
            }
            val quote = event.optString("sourceQuote")
            if (!s.exampleDraft && quote.isNotBlank()) Text(quote, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DraftField(label: String, value: String, placeholder: String, onChange: (String) -> Unit, enabled: Boolean, numeric: Boolean = false) {
    WarmInlineInput(value, {
        if (!numeric || it.isEmpty() || it.all { char -> char in '0'..'9' } && it.toIntOrNull() != null) onChange(it)
    }, label, placeholder = placeholder, enabled = enabled, singleLine = numeric,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        transformation = if (numeric && value.isNotEmpty()) StayMinutesFormat else VisualTransformation.None)
}

private val StayMinutesFormat = VisualTransformation { input ->
    TransformedText(AnnotatedString("${input.text} 分钟"), object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = offset
        override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(input.length)
    })
}

@Composable
private fun DraftPlacePicker(s: LibraryState, model: ImportViewModel, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val locked = s.busy || s.handoffPending
    WarmSearchInput(s.placeQuery, model::placeQuery, "地点关键词", Modifier.padding(bottom = 7.dp),
        enabled = !locked, placeholder = "搜索地点", searchButtonLabel = "查询",
        onSearch = { if (!locked && s.placeQuery.isNotBlank()) model.searchPlaces() })
    if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    s.candidates.forEach { candidate ->
        Surface(onClick = { model.resolvePlace(candidate) }, enabled = !locked, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Icon(WarmIcons.place, null, Modifier.offset(y = (-5).dp).size(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(candidate.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Text(candidate.address, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
    if (s.message.isNotBlank()) WarmActionButton("配置高德Web", onSettings, Modifier.fillMaxWidth(), enabled = !locked, style = WarmActionStyle.text)
}

internal fun daySummary(index: Int, day: JSONObject): String {
    val title = day.getString("title")
    val prefix = "Day ${index + 1}"
    return if (Regex("第\\s*\\d+\\s*天").matches(title)) prefix else "$prefix · $title"
}

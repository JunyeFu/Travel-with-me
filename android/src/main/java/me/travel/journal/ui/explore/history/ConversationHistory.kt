package me.travel.journal.ui.explore.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import me.travel.journal.ui.components.warmPaperCardShadow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.application.ConversationActions
import me.travel.journal.data.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

/** Owns the four history states. Root navigation receives only an actually selected ID. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationHistoryScreen(
    actions: ConversationActions, onBack: () -> Unit, onOpenConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val archive by actions.store.state.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var panel by rememberSaveable { mutableStateOf("menu") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val preferences = LocalDisplayPreferences.current
    val selected = archive?.conversations?.firstOrNull { it.id == selectedId }

    fun perform(action: () -> MutationResult, accepted: (MutationResult) -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action() }
                if (result.accepted) { error = null; accepted(result) } else error = result.message
            } finally { busy = false }
        }
    }
    fun back() {
        when {
            selectedId != null && panel != "menu" -> panel = "menu"
            selectedId != null -> selectedId = null
            searching -> { searching = false; query = ""; keyboard?.hide() }
            else -> onBack()
        }
    }
    BackHandler { back() }
    LaunchedEffect(searching) {
        if (searching) {
            focus.requestFocus()
            withFrameNanos { }
            keyboard?.show()
        }
    }
    LaunchedEffect(selectedId, selected?.id) { if (selectedId != null && selected == null) selectedId = null }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .imePadding().testTag("conversation-history")) {
        if (searching) {
            WarmCenteredTopBar("搜索会话", onBack = { back() })
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                WarmIconButton(WarmIcons.back, "返回", ::back)
                Text("会话历史", Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                IconButton(
                    onClick = { perform({ actions.create() }) { it.entityId?.let(onOpenConversation) } },
                    enabled = !busy && archive != null,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(WarmIcons.compose, "新建会话", Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(preferences.verticalGapDp.dp))
        val searchModifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        if (searching) {
            ConversationSearchField(query, { query = it }, focus, searchModifier)
        } else {
            Row(
                searchModifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(role = Role.Button) { searching = true }.heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy((8 + preferences.horizontalGapDp).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(WarmIcons.search, null, Modifier.size(24.dp))
                Text("搜索会话", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selectedId == null) error?.let {
            Text(it, Modifier.padding(12.dp).testTag("conversation-error"), color = MaterialTheme.colorScheme.error)
        }
        val conversations = archive?.conversations.orEmpty()
        if (archive == null) Text("会话文件无法读取，原文件已保留", Modifier.padding(12.dp))
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp, top = preferences.verticalGapDp.dp, bottom = 12.dp,
        )) {
            if (searching) {
                val matches = ConversationActions.search(conversations, query)
                if (matches.isNotEmpty()) item { ConversationSectionLabel("搜索结果") }
                if (query.isNotBlank() && matches.isEmpty()) item { ConversationSectionLabel("没有找到会话") }
                items(matches, key = { it.id }) { c ->
                    ConversationRow(c, onOpen = {
                        perform({ actions.select(c.id) }) { keyboard?.hide(); onOpenConversation(c.id) }
                    })
                }
            } else {
                if (conversations.isEmpty()) item { ConversationSectionLabel("还没有会话") }
                ConversationActions.groups(conversations).forEachIndexed { index, group ->
                    item(key = "group-${group.label}") {
                        ConversationSectionLabel(group.label,
                            Modifier.padding(top = if (index == 0) 0.dp else (preferences.verticalGapDp + 2).dp))
                    }
                    items(group.conversations, key = { it.id }) { c ->
                        ConversationRow(c, onOpen = {
                            perform({ actions.select(c.id) }) { onOpenConversation(c.id) }
                        }, onMore = { selectedId = c.id; panel = "menu"; error = null })
                        HorizontalDivider(thickness = .6.dp)
                    }
                }
            }
        }
    }
    if (selected != null) when (panel) {
        "menu" -> WarmSheet(onDismissRequest = { selectedId = null }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                Text(selected.name, Modifier.padding(bottom = preferences.verticalGapDp.dp),
                    style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading))
                ConversationMenuAction(if (selected.pinned) "取消置顶" else "置顶会话", WarmIcons.pin, !busy, {
                    perform({ actions.pin(selected.id, !selected.pinned) }) { selectedId = null }
                })
                ConversationMenuAction("重命名", WarmIcons.edit, !busy, {
                    name = selected.name
                    panel = "rename"
                    error = null
                })
                ConversationMenuAction("删除会话", WarmIcons.trash, !busy, {
                    panel = "delete"
                    error = null
                }, labelColor = MaterialTheme.colorScheme.primary)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                WarmActionButton("取消", { selectedId = null },
                    Modifier.padding(top = preferences.verticalGapDp.dp).fillMaxWidth().heightIn(min = 48.dp),
                    style = WarmActionStyle.text)
            }
        }
        "rename" -> AlertDialog(onDismissRequest = { panel = "menu" }, title = { Text("重命名") },
            text = { Column {
                WarmInput(name, { name = it }, "会话名称", Modifier.testTag("conversation-rename"))
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            } }, confirmButton = {
                TextButton({ perform({ actions.rename(selected.id, name) }) { selectedId = null } }, enabled = !busy && name.isNotBlank()) { Text("保存") }
            }, dismissButton = { TextButton({ panel = "menu" }) { Text("取消") } })
        "delete" -> BasicAlertDialog(
            onDismissRequest = { panel = "menu"; error = null },
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 12.dp),
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val window = (LocalView.current.parent as DialogWindowProvider).window
            SideEffect { window.setDimAmount(.28f) }
            Column(
                Modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp),
            ) {
                Text("删除会话？", style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = MaterialTheme.typography.titleLarge.fontWeight))
                Text(selected.name, style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading))
                Text("删除后无法恢复此会话。", style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
                    WarmActionButton("取消", { panel = "menu"; error = null },
                        Modifier.weight(1f).minimumInteractiveComponentSize().heightIn(min = 44.dp), style = WarmActionStyle.tonal)
                    WarmActionButton("删除", {
                        perform({ actions.delete(selected.id, confirmed = true) }) { selectedId = null }
                    }, Modifier.weight(1f).minimumInteractiveComponentSize().heightIn(min = 44.dp), enabled = !busy)
                }
            }
        }
    }
}

@Composable
private fun ConversationSearchField(
    query: String, onQueryChange: (String) -> Unit, focus: FocusRequester, modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurfaceVariant)
    val preferences = LocalDisplayPreferences.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.focusRequester(focus).onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = "会话搜索关键词" }.testTag("conversation-search"),
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).drawBehind {
                    if (focused) {
                        for ((spread, alpha) in listOf(5.dp to .08f, 2.dp to .16f)) {
                            val radius = spread.toPx()
                            drawRoundRect(colors.primary.copy(alpha = alpha), Offset(-radius / 2, -radius / 2),
                                Size(size.width + radius, size.height + radius),
                                CornerRadius(18.dp.toPx() + radius / 2), style = Stroke(radius))
                        }
                    }
                }.background(colors.surfaceVariant, shape)
                    .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((8 + preferences.horizontalGapDp).dp),
            ) {
                Icon(WarmIcons.search, null, Modifier.size(24.dp))
                Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (query.isEmpty()) Text("搜索会话", style = style)
                    field()
                }
                if (query.isNotEmpty()) {
                    IconButton({ onQueryChange("") }, Modifier.size(48.dp)) {
                        Icon(WarmIcons.close, "清除", Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                    }
                }
            }
        },
    )
}

@Composable
private fun ConversationSectionLabel(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier.padding(bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ConversationMenuAction(
    label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = labelColor)
    }
    HorizontalDivider(thickness = .6.dp)
}

@Composable
private fun ConversationRow(conversation: Conversation, onOpen: () -> Unit, onMore: (() -> Unit)? = null) {
    val preferences = LocalDisplayPreferences.current
    val rowHeight = preferences.cardDensity.minHeightDp.dp
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(conversation.updatedAt).atZone(zone)
    val day = LocalDate.now(zone)
    val time = date.format(DateTimeFormatter.ofPattern(
        if (date.toLocalDate() >= day.minusDays(1)) "HH:mm" else "M月d日"
    ))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
        Row(
            Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = rowHeight).padding(start = 16.dp,
                    top = preferences.cardDensity.paddingDp.dp, bottom = preferences.cardDensity.paddingDp.dp)
                .testTag("conversation-${conversation.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((6 + preferences.horizontalGapDp).dp),
        ) {
            Icon(WarmIcons.message, null, Modifier.size(24.dp))
            Column {
                Text(conversation.name, style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (conversation.preview.isNotBlank()) Text(conversation.preview, style = style.copy(lineBreak = LineBreak.Heading),
                    color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val lastRun = conversation.runs.lastOrNull()
                val unresolved = lastRun != null && lastRun.state in setOf(ConversationRunState.cancelled, ConversationRunState.failed, ConversationRunState.completed) &&
                    conversation.tools.any { it.runId == lastRun.id && it.state in setOf(ConversationToolState.started, ConversationToolState.needs_verification) }
                val recovery = if (unresolved) "结果待核实" else when (lastRun?.state) {
                    ConversationRunState.interrupted -> "接收已中断"
                    ConversationRunState.needs_verification -> "结果待核实"
                    ConversationRunState.waiting_user -> "等待用户操作"
                    ConversationRunState.cancelled -> "已取消"
                    else -> null
                }
                if (recovery != null) Text(recovery, style = style, color = colors.onSurfaceVariant)
            }
        }
        if (onMore != null) {
            val stackHeight = with(LocalDensity.current) { style.lineHeight.toDp() + 44.dp }
            Box(Modifier.heightIn(min = maxOf(rowHeight, stackHeight)).align(Alignment.Top)) {
                Text(time, Modifier.align(Alignment.TopEnd), style = style, color = colors.onSurfaceVariant)
                IconButton(onMore, Modifier.size(48.dp).align(Alignment.BottomEnd)) {
                    Icon(WarmIcons.more, "${conversation.name}，更多", Modifier.size(24.dp).rotate(90f),
                        tint = colors.onSurfaceVariant)
                }
            }
        } else {
            Text(time, Modifier.widthIn(min = 68.dp), style = style, color = colors.onSurfaceVariant)
        }
    }
}

/** An actual target selector, independent of the changing RootHost navigation implementation. */
@Composable
fun ConversationContextPanel(conversationId: String, actions: ConversationActions, workspace: JSONObject?,
    modifier: Modifier = Modifier, compact: Boolean = false) {
    val archive by actions.store.state.collectAsState()
    val conversation = archive?.conversations?.firstOrNull { it.id == conversationId }
    var choosing by rememberSaveable(conversationId) { mutableStateOf(false) }
    var tripId by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var dayId by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var global by rememberSaveable(conversationId) { mutableStateOf(false) }
    var error by rememberSaveable(conversationId) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (conversation == null) { Text("请先选择会话", modifier); return }
    val trips = workspace?.optJSONArray("trips")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    val target = conversation.target
    val valid = target?.let { ConversationActions.validTarget(workspace, it) } == true
    val trip = trips.firstOrNull { it.optString("id") == target?.tripId }
    val days = trip?.getJSONArray("days")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    val dayIndex = days.indexOfFirst { it.optString("id") == target?.dayId }
    val dayLabel = if (dayIndex >= 0) "Day ${dayIndex + 1}" else "全部日期"
    val value = when {
        target == null -> "选择工作目标"
        !valid -> "目标已失效，请重新选择"
        target.isGlobal -> "全局任务"
        else -> "${trip?.optString("title")} · $dayLabel"
    }
    val open = { tripId = target?.tripId; dayId = target?.dayId; global = target?.isGlobal == true; error = null; choosing = true }
    if (compact) {
        val radius = 12.dp
        val text = if (valid) {
            val label = if (dayIndex < 0 && target?.isGlobal == false) trip?.optString("title") else value
            "正在协助 · $label"
        } else value
        Surface(onClick = open, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("explore-target")
            .warmPaperCardShadow(blurRadius = 3.2.dp, cornerRadius = radius)
            .semantics { contentDescription = "工作目标" },
            shape = RoundedCornerShape(radius), color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        }
    } else WarmCard(modifier) {
        WarmInfoRow("工作目标", value, onClick = open)
    }
    if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text("工作目标") }, text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().clickable { global = true; tripId = null; dayId = null }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(global, { global = true; tripId = null; dayId = null })
                Text("全局任务", Modifier.weight(1f))
            }
            if (trips.isEmpty()) Text("暂无可选择的行程")
            trips.forEach { t ->
                Row(Modifier.fillMaxWidth().clickable { global = false; tripId = t.getString("id"); dayId = null }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(!global && tripId == t.getString("id"), { global = false; tripId = t.getString("id"); dayId = null })
                    Text(t.getString("title"), Modifier.weight(1f))
                }
                if (tripId == t.getString("id")) {
                    val choices = t.getJSONArray("days")
                    Row(Modifier.fillMaxWidth().clickable { dayId = null }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(dayId == null, { dayId = null }); Text("全部日期")
                    }
                    for (i in 0 until choices.length()) {
                        val d = choices.getJSONObject(i)
                        Row(Modifier.fillMaxWidth().clickable { dayId = d.getString("id") }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(dayId == d.getString("id"), { dayId = d.getString("id") })
                            Text("Day ${i + 1}")
                        }
                    }
                }
            }
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        TextButton({
            val selected = if (global) ConversationContext.Global else tripId?.let { ConversationContext(it, dayId) } ?: return@TextButton
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { actions.selectTarget(conversationId, selected) }
                    if (result.accepted) choosing = false else error = result.message
                } finally { busy = false }
            }
        }, enabled = !busy && (global || (tripId != null && ConversationActions.validTarget(workspace, ConversationContext(tripId!!, dayId))))) { Text("应用") }
    }, dismissButton = { TextButton({ choosing = false }) { Text("取消") } })
}

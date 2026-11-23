package me.travel.journal.ui.explore.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    LaunchedEffect(searching) { if (searching) focus.requestFocus() }
    LaunchedEffect(selectedId, selected?.id) { if (selectedId != null && selected == null) selectedId = null }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("conversation-history")) {
        WarmTopBar(if (searching) "搜索会话" else "会话历史", onBack = { back() }) {
            if (!searching) WarmActionButton("新建会话", {
                perform({ actions.create() }) { it.entityId?.let(onOpenConversation) }
            }, enabled = !busy && archive != null, style = WarmActionStyle.text)
        }
        if (searching) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .focusRequester(focus).testTag("conversation-search"), singleLine = true,
                label = { Text("搜索会话") }, trailingIcon = {
                    TextButton({ query = "" }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) { Text("清除") }
                })
        } else {
            Surface(onClick = { searching = true }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                Text("搜索会话", Modifier.heightIn(min = 48.dp).padding(14.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (error != null) Text(error!!, Modifier.padding(16.dp).testTag("conversation-error"), color = MaterialTheme.colorScheme.error)
        val conversations = archive?.conversations.orEmpty()
        if (archive == null) Text("会话文件无法读取，原文件已保留", Modifier.padding(16.dp))
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = preferences.verticalGapDp.dp)) {
            if (searching) {
                val matches = ConversationActions.search(conversations, query)
                if (query.isNotBlank() && matches.isEmpty()) item { Text("没有找到会话", Modifier.padding(16.dp)) }
                items(matches, key = { it.id }) { c ->
                    ConversationRow(c, c.id == archive?.currentId, onOpen = {
                        perform({ actions.select(c.id) }) { keyboard?.hide(); onOpenConversation(c.id) }
                    }, onMore = { selectedId = c.id; panel = "menu" })
                }
            } else {
                if (conversations.isEmpty()) item { Text("还没有会话", Modifier.padding(16.dp)) }
                ConversationActions.groups(conversations).forEach { group ->
                    item(key = "group-${group.label}") { Text(group.label, Modifier.padding(16.dp, 12.dp), style = MaterialTheme.typography.titleSmall) }
                    items(group.conversations, key = { it.id }) { c ->
                        ConversationRow(c, c.id == archive?.currentId, onOpen = {
                            perform({ actions.select(c.id) }) { onOpenConversation(c.id) }
                        }, onMore = { selectedId = c.id; panel = "menu" })
                    }
                }
            }
        }
    }
    if (selected != null) when (panel) {
        "menu" -> ModalBottomSheet(onDismissRequest = { selectedId = null }) {
            Text(selected.name, Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
            ListItem(headlineContent = { Text(if (selected.pinned) "取消置顶" else "置顶会话") },
                modifier = Modifier.clickable(enabled = !busy) { perform({ actions.pin(selected.id, !selected.pinned) }) { selectedId = null } })
            ListItem(headlineContent = { Text("重命名") }, modifier = Modifier.clickable(enabled = !busy) { name = selected.name; panel = "rename" })
            ListItem(headlineContent = { Text("删除会话", color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickable(enabled = !busy) { panel = "delete" })
            TextButton({ selectedId = null }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("取消") }
        }
        "rename" -> AlertDialog(onDismissRequest = { panel = "menu" }, title = { Text("重命名") },
            text = { Column {
                WarmInput(name, { name = it }, "会话名称", Modifier.testTag("conversation-rename"))
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            } }, confirmButton = {
                TextButton({ perform({ actions.rename(selected.id, name) }) { selectedId = null } }, enabled = !busy && name.isNotBlank()) { Text("保存") }
            }, dismissButton = { TextButton({ panel = "menu" }) { Text("取消") } })
        "delete" -> AlertDialog(onDismissRequest = { panel = "menu" }, title = { Text("删除会话？") }, text = { Column {
            Text(selected.name)
            Text("删除后无法恢复此会话。", style = MaterialTheme.typography.bodySmall)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
        } }, confirmButton = {
            TextButton({ perform({ actions.delete(selected.id, confirmed = true) }) { selectedId = null } }, enabled = !busy) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }, dismissButton = { TextButton({ panel = "menu" }) { Text("取消") } })
    }
}

@Composable
private fun ConversationRow(conversation: Conversation, current: Boolean, onOpen: () -> Unit, onMore: () -> Unit) {
    val preferences = LocalDisplayPreferences.current
    Row(Modifier.fillMaxWidth().background(if (current) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background)
        .heightIn(min = preferences.cardDensity.minHeightDp.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen).heightIn(min = 48.dp)
            .padding(vertical = preferences.cardDensity.paddingDp.dp).testTag("conversation-${conversation.id}")) {
            Text(conversation.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (conversation.preview.isNotBlank()) Text(conversation.preview, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
            if (recovery != null) Text(recovery, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val date = Instant.ofEpochMilli(conversation.updatedAt).atZone(ZoneId.systemDefault())
        Text(date.format(DateTimeFormatter.ofPattern(if (date.toLocalDate() == LocalDate.now()) "HH:mm" else "M月d日")),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WarmIconButton(WarmIcons.more, "${conversation.name}，更多", onMore)
    }
}

/** An actual target selector, independent of the changing RootHost navigation implementation. */
@Composable
fun ConversationContextPanel(conversationId: String, actions: ConversationActions, workspace: JSONObject?, modifier: Modifier = Modifier) {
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
    WarmCard(modifier) {
        WarmInfoRow("工作目标", when {
            target == null -> "选择工作目标"
            !valid -> "目标已失效，请重新选择"
            target.isGlobal -> "全局任务"
            else -> "${trip?.optString("title")} · $dayLabel"
        }, onClick = { tripId = target?.tripId; dayId = target?.dayId; global = target?.isGlobal == true; error = null; choosing = true })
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

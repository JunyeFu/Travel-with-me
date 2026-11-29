package me.travel.journal.ui.explore.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.ViewTreeObserver
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.explore.history.ConversationContextPanel
import me.travel.journal.ui.library.LibraryIcons
import me.travel.journal.ui.theme.LocalDisplayPreferences
import me.travel.journal.ui.theme.LocalReduceMotion
import me.travel.journal.ui.itinerary.ItineraryIcons

/** Root owns the sole bottom bar and the finite native routes; this page never launches them on restore. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreChatPage(model: ExploreViewModel, conversations: ConversationActions, runner: AgentRunner,
    registry: ToolRegistry, profiles: ProfileStore, preferences: PreferencesStore, media: MediaActions,
    assets: AssetStore, workspace: WorkspaceStore, assessment: DayPlanService,
    onHistory: () -> Unit, onSettings: () -> Unit,
    onCardTarget: (AgentCardTarget) -> Unit, onNativeRequest: (AgentSystemRequest) -> Unit,
    onImeVisible: (Boolean) -> Unit, workspaceBusy: Boolean, modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null) {
    LaunchedEffect(conversations, runner, registry, media) { model.bind(conversations, runner, registry, media) }
    DisposableEffect(model) { onDispose { model.leavePresentation() } }
    val archive by conversations.store.state.collectAsState()
    val progress by runner.state.collectAsState()
    val pending by runner.systemRequests.collectAsState()
    val profileRaw by profiles.raw.collectAsState()
    val core by workspace.raw.collectAsState()
    val modelId by preferences.deepSeekModelId.collectAsState(initial = "")
    val bubbleColors by preferences.chatBubbleColors.collectAsState(initial = ChatBubbleColors())
    val s = model.state
    val conversation = archive?.conversations?.firstOrNull { it.id == s.conversationId }
    val currentProgress = progress[s.conversationId]?.takeUnless {
        it.phase == AgentPhase.cancelled && it.runId in conversation?.photoAttachmentRuns().orEmpty()
    }
    val running = conversation?.runs?.any { it.state in setOf(ConversationRunState.receiving, ConversationRunState.executing_tool, ConversationRunState.waiting_user) } == true
    val controlsLocked = workspaceBusy || s.busy || !s.ready
    val gaps = LocalDisplayPreferences.current
    val view = LocalView.current
    val latestImeCallback by rememberUpdatedState(onImeVisible)
    val latestGate by rememberUpdatedState(workspaceBusy)
    val latestDispatch by rememberUpdatedState(onNativeRequest)
    val latestCardDispatch by rememberUpdatedState(onCardTarget)
    LaunchedEffect(workspaceBusy) { if (workspaceBusy) model.leavePresentation() }
    DisposableEffect(view) {
        val observer = view.viewTreeObserver
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            latestImeCallback(ViewCompat.getRootWindowInsets(view.rootView)?.isVisible(WindowInsetsCompat.Type.ime()) == true)
        }
        observer.addOnGlobalLayoutListener(listener)
        listener.onGlobalLayout()
        onDispose {
            if (observer.isAlive) observer.removeOnGlobalLayoutListener(listener)
            latestImeCallback(false)
        }
    }
    val scope = rememberCoroutineScope()
    val entries = remember(conversation) { conversation?.let(::exploreEntries).orEmpty() }
    val stream = conversation?.let { visibleStream(it, currentProgress) }.orEmpty()
    val revealedStream = if (stream.isEmpty()) AnnotatedString("") else {
        key(conversation?.id, currentProgress?.runId) {
            val body = remember(stream) { formatAssistantReply(stream, streaming = true) }
            revealExploreStream(body)
        }
    }
    val focusManager = LocalFocusManager.current
    val inputFocus = remember { FocusRequester() }
    var choosingTarget by rememberSaveable(conversation?.id) { mutableStateOf(false) }
    val workspaceSnapshot = remember(core) { workspace.snapshot() }
    val targetReady = conversation?.target?.let { ConversationActions.validTarget(workspaceSnapshot, it) } == true
    val newConversation = conversation != null && conversation.runs.isEmpty() && entries.isEmpty()
    fun requireTarget(action: () -> Unit) {
        if (targetReady) action()
        else {
            focusManager.clearFocus()
            choosingTarget = true
        }
    }
    val positions = rememberSaveableStateHolder()
    val user = remember(profileRaw) { profiles.profile(ProfileRole.user) }
    val assistant = remember(profileRaw) { profiles.profile(ProfileRole.assistant) }
    suspend fun openRequest(request: AgentSystemRequest) {
        if (!latestGate) {
            if (model.beginHost(request, modelId)) {
                if (!latestGate) latestDispatch(request)
                else model.completeHost(request, modelId, AgentNativeResult.Failed("工作区替换期间未启动此操作"))
            }
        }
    }
    fun open(request: AgentSystemRequest) { scope.launch { openRequest(request) } }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()
        .pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }
        .testTag("explore-chat")) {
        WarmTopBar("探索", onBack = onBack?.let { back -> { model.leavePresentation(); back() } }) {
            WarmIconButton(ChatIcons.history, "会话历史", { model.leavePresentation(); onHistory() })
            WarmIconButton(ItineraryIcons.settings, "助手设置", { model.leavePresentation(); onSettings() })
        }
        if (conversation != null) ConversationContextPanel(conversation.id, conversations,
            workspaceSnapshot, Modifier.padding(horizontal = 16.dp), compact = true,
            requestOpen = choosingTarget, onClosed = { choosingTarget = false })
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).clipToBounds()) {
            positions.SaveableStateProvider(conversation?.id.orEmpty()) {
                ExploreMessageViewport(entries.size, revealedStream.length, currentProgress?.phase) {
                    if (archive == null) item { Text("会话文件无法读取，原文件已保留", style = MaterialTheme.typography.bodyLarge) }
                    else if (conversation == null) item {
                        WarmActionButton("新建会话", model::newConversation, Modifier.fillMaxWidth(), enabled = !controlsLocked)
                    } else if (newConversation) item {
                        ExploreMessage("想去哪里走走？", assistant, false, bubbleColors, assets, selectable = false)
                    }
                    itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                        when (entry) {
                            is ExploreEntry.Message -> {
                                val isUser = entry.value.role == ConversationRole.user
                                ExploreMessage(entry.value.text, if (isUser) user else assistant, isUser, bubbleColors, assets, selectable = true)
                            }
                            is ExploreEntry.Card -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val previous = entries.getOrNull(index - 1)
                                val assistantRun = when (previous) {
                                    is ExploreEntry.Message -> previous.value.runId.takeIf { previous.value.role == ConversationRole.assistant }
                                    is ExploreEntry.Card -> previous.value.runId
                                    null -> null
                                }
                                if (assistantRun != entry.value.runId) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MessageAvatar(exploreAvatar(assistant), false, assets)
                                        MessageName(assistant, false)
                                    }
                                }
                                ExploreCard(conversation!!, entry.value, model, assets, assessment, workspace,
                                    pending.filter { request -> runner.isPending(request) && conversations.tool(request.conversationId, request.runId, request.toolCallId)?.state == ConversationToolState.waiting_user },
                                    enabled = !controlsLocked, onTarget = { target ->
                                        if (!latestGate) { model.leavePresentation(); latestCardDispatch(target) }
                                    }, onRequest = ::open)
                            }
                        }
                    }
                    if (revealedStream.isNotEmpty()) item(key = "stream") {
                        ExploreMessage("", assistant, false, bubbleColors, assets, selectable = false, revealed = revealedStream)
                    }
                    currentProgress?.let { p -> item(key = "progress") {
                        val label = when (p.phase) {
                            AgentPhase.receiving -> "正在回复"
                            AgentPhase.executing_tool -> "正在处理"
                            AgentPhase.waiting_user -> "等待你的操作"
                            AgentPhase.cancelled -> "已停止"
                            AgentPhase.failed -> "本次未完成"
                            AgentPhase.interrupted -> "回复已中断"
                            AgentPhase.needs_verification -> "结果待核实"
                            AgentPhase.completed -> ""
                        }
                        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.bodyLarge)
                        if (p.message.isNotBlank()) Text(p.message, style = MaterialTheme.typography.bodyLarge)
                        if (p.canContinueSavedResult) WarmActionButton("继续已保存结果", { model.continueSaved(modelId, p.runId) },
                            enabled = !controlsLocked, style = WarmActionStyle.tonal)
                    } }
                    if (s.message.isNotBlank()) item(key = "message") { Text(s.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error) }
                    item(key = "tail") { Spacer(Modifier.height(1.dp)) }
                }
            }
        }
        if (newConversation && s.input.isBlank()) {
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WarmActionButton("创建四日行程", {
                    model.input("帮我安排北京四天")
                    inputFocus.requestFocus()
                }, enabled = !controlsLocked, style = WarmActionStyle.tonal)
                WarmActionButton("评估并导出", {
                    model.input("评估当前行程时间，并导出长图")
                    inputFocus.requestFocus()
                }, enabled = !controlsLocked, style = WarmActionStyle.tonal)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(gaps.horizontalGapDp.dp)) {
            WarmIconButton(ItineraryIcons.plus, "添加内容", { model.sheet(ExploreSheet.attachments) })
            WarmInput(s.input, model::input, "输入消息", Modifier.weight(1f).focusRequester(inputFocus).testTag("explore-input"),
                enabled = conversation != null && !workspaceBusy, maxLines = 3)
            if (running) WarmActionButton("停止", model::stop, enabled = !controlsLocked)
            else WarmIconButton(ChatIcons.send, "发送", { requireTarget { model.send(modelId) } },
                enabled = !controlsLocked && s.input.isNotBlank() && conversation != null,
                tint = MaterialTheme.colorScheme.primary)
        }
    }
    if (s.sheet == ExploreSheet.attachments && !choosingTarget) ExploreAttachments(
        photoEnabled = !controlsLocked && !running && conversation != null,
        textEnabled = conversation != null && !workspaceBusy,
        message = s.attachmentError,
        onPhoto = { requireTarget { scope.launch { model.photoAttachment()?.let { openRequest(it) } } } },
        onText = { model.sheet(ExploreSheet.compose) },
        onClose = { model.sheet(ExploreSheet.none) },
    )
    val closeText = { model.sheet(ExploreSheet.attachments) }
    if (s.sheet == ExploreSheet.compose) androidx.compose.ui.window.Dialog(onDismissRequest = closeText,
        properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false)) {
        val dialogView = LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as DialogWindowProvider).window
            // Compose 1.7's non-platform measure uses screenHeightDp rather than this window's frame.
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            onDispose { }
        }
        WarmFormPage("行程文本", onBack = closeText, actions = {
            WarmActionButton("放入消息", model::useComposedText, Modifier.fillMaxWidth(), enabled = s.compose.isNotBlank())
        }) {
            WarmInput(s.compose, model::compose, "输入或粘贴行程文本", minHeight = 240.dp)
        }
    }
}

@Composable
private fun ExploreAttachments(photoEnabled: Boolean, textEnabled: Boolean, message: String,
    onPhoto: () -> Unit, onText: () -> Unit, onClose: () -> Unit) {
    WarmSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("添加内容", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AttachmentChoice("照片", LibraryIcons.photo, photoEnabled, onPhoto, Modifier.weight(1f))
                AttachmentChoice("行程文本", LibraryIcons.file, textEnabled, onText, Modifier.weight(1f))
            }
            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            WarmActionButton("取消", onClose, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
        }
    }
}

@Composable
private fun AttachmentChoice(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.heightIn(min = 166.dp).clip(RoundedCornerShape(16.dp)).background(colors.primaryContainer)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 8.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterVertically)) {
        Icon(icon, null, Modifier.size(44.dp), tint = if (enabled) colors.primary else colors.onSurface.copy(alpha = .38f))
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall,
            color = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = .38f))
    }
}

@Composable
private fun ExploreMessageViewport(entryCount: Int, streamLength: Int, phase: AgentPhase?, content: LazyListScope.() -> Unit) {
    val list = rememberLazyListState()
    var follow by rememberSaveable { mutableStateOf(true) }
    var lastContentRevision by rememberSaveable { mutableStateOf<String?>(null) }
    val reduced = LocalReduceMotion.current
    val scrollIntent = remember(list) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y > 0) follow = false
            return Offset.Zero
        }
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && !list.canScrollForward) follow = true
            return Offset.Zero
        }
    } }
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.totalItemsCount > 0 && !list.canScrollForward }
            .collect { atBottom -> if (atBottom) follow = true }
    }
    val contentRevision = "$entryCount:$streamLength:${phase?.name.orEmpty()}"
    LaunchedEffect(contentRevision) {
        withFrameNanos { }
        if (contentRevision == lastContentRevision || list.layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        // An unchanged conversation can keep the viewport restored by LazyListState.
        lastContentRevision = contentRevision
        if (follow) {
            val last = list.layoutInfo.totalItemsCount - 1
            if (reduced || streamLength != 0) list.scrollToItem(last) else list.animateScrollToItem(last)
        }
    }
    LazyColumn(Modifier.fillMaxSize().nestedScroll(scrollIntent).testTag("explore-messages"), state = list,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(LocalDisplayPreferences.current.verticalGapDp.dp), content = content)
}

@Composable
private fun ExploreMessage(text: String, identity: org.json.JSONObject?, isUser: Boolean, colors: ChatBubbleColors,
    assets: AssetStore, selectable: Boolean, revealed: AnnotatedString? = null) {
    val avatar = exploreAvatar(identity)
    if (isUser) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MessageName(identity, true, Modifier.padding(end = 40.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    ExploreBubble(AnnotatedString(text), colors.background(true), selectable)
                }
                MessageAvatar(avatar, true, assets)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MessageAvatar(avatar, false, assets)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MessageName(identity, false)
                val body = revealed ?: remember(text) { formatAssistantReply(text) }
                ExploreBubble(body, colors.background(false), selectable)
            }
        }
    }
}

@Composable
private fun MessageName(identity: org.json.JSONObject?, isUser: Boolean, modifier: Modifier = Modifier) {
    val role = if (isUser) "我的消息" else "助手消息"
    val name = identity?.optString("name")?.takeIf(String::isNotBlank) ?: if (isUser) "我" else "助手"
    Text(name, modifier.clearAndSetSemantics { contentDescription = "$name · $role" },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MessageAvatar(avatar: String?, isUser: Boolean, assets: AssetStore) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(32.dp).clip(CircleShape).background(if (isUser) colors.outlineVariant else colors.primaryContainer),
        contentAlignment = Alignment.Center) {
        ExploreAsset(avatar, assets, Modifier.fillMaxSize(), if (isUser) WarmIcons.walk else WarmIcons.explore)
    }
}

@Composable
internal fun ExploreAsset(assetId: String?, assets: AssetStore, modifier: Modifier, fallback: ImageVector? = null) {
    val bitmap by produceState<Bitmap?>(null, assetId) {
        value = if (assetId == null) null else withContext(Dispatchers.IO) { BitmapFactory.decodeFile(assets.file(assetId).path) }
    }
    val image = bitmap
    if (image == null && fallback != null) Icon(fallback, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    else if (image == null) Icon(WarmIcons.explore, null, modifier, tint = MaterialTheme.colorScheme.primary)
    else Image(image.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
}

private object ChatIcons {
    private fun icon(name: String, draw: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply { path(fill = null, stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 1.8f, pathBuilder = draw) }.build()

    val send = icon("send") {
        moveTo(3f, 3f); lineTo(21f, 12f); lineTo(3f, 21f); lineTo(6f, 12f); close()
        moveTo(6f, 12f); lineTo(21f, 12f)
    }
    val history = icon("history") { moveTo(3f, 11f); curveTo(3f, 6f, 7f, 3f, 12f, 3f); curveTo(17f, 3f, 21f, 7f, 21f, 12f); curveTo(21f, 17f, 17f, 21f, 12f, 21f); curveTo(8f, 21f, 5f, 19f, 4f, 16f); moveTo(3f, 5f); lineTo(3f, 11f); lineTo(8f, 11f); moveTo(12f, 7f); lineTo(12f, 12f); lineTo(16f, 14f) }
}

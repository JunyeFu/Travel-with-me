package me.travel.journal.repairs

import android.content.Context
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicInteger
import java.io.IOException
import kotlin.concurrent.thread
import kotlinx.coroutines.*
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.services.*
import me.travel.journal.services.deepseek.*
import me.travel.journal.ui.explore.chat.*
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import me.travel.journal.ui.library.GuideState
import me.travel.journal.ui.theme.WarmTheme
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import org.json.JSONArray
import org.json.JSONObject

/** Private synthetic input, actual shared Actions/Runner and intercepted C03. No supplier or system UI. */
object WarmExploreChecks {
    /** Separate opt-in UI fixture: leaves the actual Library draft open for M01, never adopts it. */
    @JvmStatic fun prepareLibraryUi(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        val application = context.applicationContext as JournalApplication
        until { application.startupRecovery.value?.ready == true }
        val shared = application.journalModel
        val priorDraft = shared.imports.readDraft()?.let(::JSONObject)
        kotlin.check(priorDraft == null || (priorDraft.isNull("draftJson") && priorDraft.optString("guide").isBlank() && priorDraft.isNull("preview") &&
            (priorDraft.optString("stage") !in setOf("new_trip", "edit_name", "import_trip") ||
                (priorDraft.optString("newName").isBlank() && priorDraft.optString("nameText").isBlank() && priorDraft.optString("city").isBlank())))) {
            "Library already has draft/input/preview; refusing UI seed before Activity startup"
        }
        val originalCore = shared.workspace.raw.value
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        fun <T> main(action: () -> T): T = AtomicReference<T>().also { value -> instrumentation.runOnMainSync { value.set(action()) } }.get()
        val library = main { ViewModelProvider(activity)[ImportViewModel::class.java] }
        fun control(label: String): AccessibilityNodeInfo? {
            fun visit(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (!node.refresh()) return null
                if (node.isVisibleToUser && (node.text?.toString() == label || node.contentDescription?.toString() == label)) {
                    var candidate: AccessibilityNodeInfo? = node
                    while (candidate != null) {
                        if (candidate.refresh() && candidate.isVisibleToUser && candidate.isClickable && candidate.isEnabled) return candidate
                        candidate = candidate.parent
                    }
                }
                for (index in 0 until node.childCount) node.getChild(index)?.let { visit(it)?.let { found -> return found } }
                return null
            }
            return instrumentation.uiAutomation.rootInActiveWindow?.takeIf { it.packageName?.toString() == context.packageName }?.let(::visit)
        }
        suspend fun click(label: String) {
            until { control(label) != null }
            kotlin.check(requireNotNull(control(label)).performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Library UI click failed: $label" }
            instrumentation.waitForIdleSync()
        }
        click("行程库")
        until { main { library.state.entryId.isNotBlank() && library.state.stage == LibraryStage.library && !library.state.busy } }
        click("导入行程")
        until { main { library.state.stage == LibraryStage.import_trip && !library.state.busy } }
        val visibleEntry = main { library.state }
        val entryId = visibleEntry.entryId
        val sourceRoute = visibleEntry.sourceRoute
        val directory = File(context.filesDir, "qa-explore-library-ui-${uid()}").apply { mkdirs() }
        val credentials = CredentialStore(directory)
        // Authorized private transport fixture only; no normal App CredentialStore/configuration is changed.
        credentials.writeCredential(Provider.DeepSeek, "synthetic-controlled-transport-only")
        val requests = AtomicInteger()
        val source = "第一天天坛，停留30分钟。"
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requests.incrementAndGet()
            val result = obj("title_suggestion" to "草稿封面验收输入", "city" to "北京", "events" to JSONArray().put(obj(
                "day" to 1, "place_name" to "天坛", "source_quote" to source,
                "time_facts" to obj("duration" to obj("min" to 30, "max" to 30)))))
            fun frame(delta: JSONObject, finish: Any = JSONObject.NULL) = "data: " + obj("model" to "fixture-model", "choices" to JSONArray().put(
                obj("index" to 0, "delta" to delta, "finish_reason" to finish))) + "\n\n"
            // No chain.proceed: this factory returns the controlled C03 body for every request.
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("controlled C03 transport")
                .body((frame(obj("content" to result.toString())) + frame(JSONObject(), "stop") + "data: [DONE]\n\n")
                    .toResponseBody("text/event-stream".toMediaType())).build()
        }.build()
        var completed = false
        try {
            main {
                kotlin.check(library.isEntry(entryId) && library.state.stage == LibraryStage.import_trip)
                library.bind(shared.imports, DeepSeekClient(credentials, http), shared.amap, entryId, sourceRoute, LibraryStage.import_trip)
                library.modelId("fixture-model"); library.city("北京"); library.guide(source); library.extract()
            }
            until { main { !library.state.busy && library.state.guideState != GuideState.receiving } }
            kotlin.check(main { library.state.guideState == GuideState.ready && library.draft() != null }) { "Controlled Library extraction did not produce a draft" }
            completed = true
        } finally {
            main {
                if (library.isEntry(entryId)) {
                    if (!completed) library.cancelExtraction()
                    library.bind(shared.imports, shared.deepSeek, shared.amap, entryId, sourceRoute)
                    library.modelId(visibleEntry.modelId)
                }
            }
            http.connectionPool.evictAll(); http.dispatcher.executorService.shutdown()
        }
        kotlin.check(library.flushDraft()) { "Library draft was not saved" }
        val retained = main { library.state }
        val draft = JSONObject(requireNotNull(retained.draftJson))
        val saved = JSONObject(requireNotNull(shared.imports.readDraft()))
        val results = JSONArray()
            .put(obj("id" to "B02-ui-seed-actual-library-entry", "passed" to (retained.entryId == entryId && entryId.isNotBlank()), "actualUiClicks" to 2))
            .put(obj("id" to "B02-ui-seed-controlled-public-extract", "passed" to (completed && requests.get() == 1 && retained.stage == LibraryStage.adjust && retained.createdTripId == null)))
            .put(obj("id" to "B02-ui-seed-core-unchanged", "passed" to (shared.workspace.raw.value == originalCore)))
            .put(obj("id" to "B02-ui-seed-real-persisted-draft", "passed" to (saved.getString("entryId") == entryId &&
                JSONObject(saved.getString("draftJson")).getString("id") == draft.getString("id")),
                "entryId" to entryId, "draftId" to draft.getString("id"), "draftFile" to shared.imports.draftFile.absolutePath,
                "evidenceDirectory" to directory.absolutePath, "scope" to "actual App ImportVM/Actions and UI entry; controlled C03 transport; no supplier call or adoption",
                "nextAction" to "在当前调整草稿页点击更换草稿封面，按M01实际页面选图/预览/完成并返回；不要确认创建"))
        File(directory, "ui-seed-result.json").writeText(results.toString(2), Charsets.UTF_8)
        results
    }

    private fun card(name: String, json: JSONObject, text: String = "实际合成结果"): Pair<Conversation, ConversationCard> {
        val context = ConversationContext.Global
        val call = DeepSeekToolCall("call", name, "{}")
        val value = ConversationCard("run:call", "run", "tool-result", json.optString("status"), context, text, json.toString())
        return Conversation("conversation", "会话", 1, 1, target = context,
            tools = listOf(ConversationTool("run", call, context, ConversationToolState.completed)), cards = listOf(value)) to value
    }
    @JvmStatic fun pure(): JSONArray {
        val result = JSONArray()
        fun check(id: String, ok: Boolean) { result.put(obj("id" to "A04-$id", "passed" to ok)) }
        val context = ConversationContext.Global
        val call = DeepSeekToolCall("call", "getTrip", "{}")
        val value = ConversationCard("run:call", "run", "tool-result", "completed", context, "真实卡", "{}")
        val assistant = ConversationMessage("assistant", "run", ConversationRole.assistant, "可见回复", context, 2,
            reasoningContent = "内部思考绝不展示", toolCalls = listOf(call))
        val c = Conversation("id", "历史", 1, 1, messages = listOf(
            ConversationMessage("user", "run", ConversationRole.user, "任意用户文本", context, 1), assistant,
            ConversationMessage("protocol", "run", ConversationRole.tool, "工具协议不得做气泡", context, 3, toolCallId = "call")), cards = listOf(value))
        val entries = exploreEntries(c)
        check("transcript-excludes-protocol-and-reasoning", entries.filterIsInstance<ExploreEntry.Message>().map { it.value.text } == listOf("任意用户文本", "可见回复"))
        check("card-after-originating-call-once", entries.map { it.id } == listOf("message:user", "message:assistant", "card:run:call"))
        check("stream-only-receiving-no-duplicate", visibleStream(c, AgentProgress("run", AgentPhase.receiving, "新分片")) == "新分片" &&
            visibleStream(c, AgentProgress("run", AgentPhase.receiving, "可见回复")).isEmpty() && visibleStream(c, AgentProgress("run", AgentPhase.failed, "旧流" )).isEmpty())
        val assessment = DayAssessment("trip", "day", AssessmentAvailability.available, status = "within-window", latest = true,
            summary = "实际评估", completionSeconds = AssessmentRange(34200.0, 34800.0), deadlineSeconds = 39600.0, marginSeconds = AssessmentRange(4800.0, 5400.0))
        val (ac, av) = card("getDayAssessment", obj("status" to "completed", "data" to assessment.toJson()))
        val fields = exploreCardContent(ac, av).fields
        check("assessment-uses-actual-seconds-array", fields.any { it.label == "预计结束" && it.value == "09:30–09:40" } && fields.any { it.label == "可用余量" && it.value == "80–90 分钟" })
        val stale = av.copy(dataJson = obj("status" to "completed", "data" to assessment.copy(latest = false, missing = listOf("道路已变化")).toJson()).toString())
        check("stale-assessment-hides-completion", exploreCardContent(ac, stale).fields.none { it.label == "预计结束" } && exploreCardContent(ac, stale).fields.any { it.value == "道路已变化" })
        val (fc, fv) = card("getDayAssessment", obj("status" to "failed", "message" to "请先选择具体日期"))
        check("assessment-failure-retains-reason", exploreCardContent(fc, fv).fields.single().value == "请先选择具体日期")
        check("json-null-avatar-is-absent", exploreAvatar(obj("name" to "真实名字", "avatarAssetId" to JSONObject.NULL)) == null && exploreAvatar(null) == null)
        check("finite-native-labels", AgentSystemKind.entries.size == 13 && AgentSystemKind.entries.all { nativeRequestLabel(it).isNotBlank() })
        val draft = ImportActions.newDraft("实际草稿名称", "测试城", 3)
        val (dc, dv) = card("prepareTripDraft", obj("status" to "prepared", "data" to obj("draftId" to draft.getString("id"), "draft" to draft)))
        check("draft-renders-actual-day-count", exploreCardContent(dc, dv).let { it.kind == ExploreCardKind.draft && it.title == "实际草稿名称" && it.fields.count { field -> field.value == "0项活动" } == 3 })
        val (nc, nv) = card("prepareDayRoute", obj("status" to "completed", "data" to obj("status" to "unsupported", "reason" to "ViaPointsNotVerified")))
        check("unverified-navigation-not-launched", exploreCardContent(nc, nv).fields.any { "尚未验证" in it.value } && exploreCardContent(nc, nv).fields.none { "已打开" in it.value })
        val (ic, iv) = card("upsertCustomInfo", obj("status" to "applied", "data" to obj("info" to obj("id" to "info", "iconId" to "ticket", "name" to "门票", "value" to "预约原文"))))
        check("custom-detail-keeps-actual-name-and-value", exploreCardContent(ic, iv).fields.any { it.label == "门票" && it.value == "预约原文" })
        val (pc, pv) = card("requestServiceConfiguration", obj("status" to "completed", "data" to obj("provider" to "AMapWeb", "configured" to true)))
        check("configuration-keeps-actual-provider-and-state", exploreCardContent(pc, pv).fields.any { it.value == "高德地点与路线" } && exploreCardContent(pc, pv).fields.any { it.value == "已配置" })
        val unknown = nc.copy(tools = nc.tools.map { it.copy(state = ConversationToolState.needs_verification) })
        check("unknown-tool-is-not-displayed-as-waiting", exploreCardContent(unknown, nv).fields.single().value == "结果待核实")
        return result
    }

    private class Graph(val app: Context, http: Call.Factory? = null) {
        val directory = File(app.filesDir, "qa-explore-" + uid()).apply { mkdirs() }
        val seed = export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL))
        val workspace = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { seed }
        val assets = AssetStore(directory)
        val presentation = PresentationStore(directory, assets)
        val actions = WorkspaceActions(workspace, presentation)
        val conversations = ConversationActions(ConversationStore(directory), workspace)
        val days = DayPlanActions(workspace)
        val assessment = DayPlanService(workspace)
        val credentials = CredentialStore(directory)
        val profileStore = ProfileStore(directory, assets)
        val media = MediaActions(directory, assets, actions, presentation, profileStore)
        private val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = preferenceScope,
            produceFile = { File(directory, "preferences.preferences_pb") }))
        val routes = DayRouteActions(workspace)
        val registry = ToolRegistry(actions, presentation, conversations, days, assessment, ImportActions(actions),
            ArtifactActions(app, workspace, presentation), media, ProfileActions(profileStore), preferences, credentials,
            NavigationActions(workspace, preferences), routes, DayJourneyActions(workspace, routes, DayJourneyStore(directory)))
        var forbiddenNetwork = 0
        val runner = AgentRunner(conversations, actions, assessment, media, credentials,
            DeepSeekClient(credentials, http ?: Call.Factory { forbiddenNetwork++; throw AssertionError("No model network allowed") }), registry)
        val holder = ViewModelStore()
        lateinit var vm: ExploreViewModel
        suspend fun bind() {
            withContext(Dispatchers.Main) {
                vm = ExploreViewModel(); holder.put("explore", vm); vm.bind(conversations, runner, registry, media)
            }
            until { vm.state.ready }
        }
        fun conversation() = conversations.store.state.value!!.conversations.first { it.id == conversations.store.state.value!!.currentId }
        suspend fun call(name: String, args: JSONObject): ConversationCard {
            val c = conversation()
            val result = runner.runTool(c.id, name, args, requireNotNull(c.target))
            kotlin.check(result.accepted) { result.message }
            val run = result.entityId!!
            until { runner.state.value[c.id]?.let { it.runId == run && it.phase in setOf(AgentPhase.completed, AgentPhase.failed, AgentPhase.waiting_user, AgentPhase.cancelled) } == true }
            return conversation().cards.last { it.runId == run }
        }
        suspend fun close() {
            runner.cancelAllAndJoin()
            withContext(Dispatchers.Main) { holder.clear() }
            preferenceScope.cancel()
        }
    }
    @JvmStatic fun run(app: Context): JSONArray = runChecks(app, null)
    @JvmStatic fun runBubbleUi(instrumentation: Instrumentation): JSONArray = runChecks(instrumentation.targetContext, instrumentation)

    private fun runChecks(app: Context, instrumentation: Instrumentation?): JSONArray = runBlocking {
        val result = pure()
        fun check(id: String, ok: Boolean) { result.put(obj("id" to "A04-" + id, "passed" to ok, "observed" to "private synthetic native state; no supplier/system UI")) }
        val g = Graph(app)
        try {
            g.bind()
            check("bind-does-not-create-conversation", g.conversations.store.state.value!!.conversations.isEmpty() && g.vm.state.conversationId == null)
            withContext(Dispatchers.Main) { g.vm.newConversation() }
            until { !g.vm.state.busy && g.vm.state.conversationId != null }
            val first = g.vm.state.conversationId!!
            withContext(Dispatchers.Main) { g.vm.input("未选择目标时保留"); g.vm.send("explicit-fixture-model") }
            check("no-target-does-not-send-or-default-global", g.vm.state.input == "未选择目标时保留" && g.conversation().runs.isEmpty() && g.conversation().target == null)
            g.conversations.selectTarget(first, ConversationContext.Global)
            val longInput = "用户自己的长文本".repeat(10000)
            withContext(Dispatchers.Main) { g.vm.input(longInput); g.vm.compose("本机行程文本") }
            g.vm.flushInput()
            withContext(Dispatchers.Main) { g.holder.clear() }
            g.bind()
            check("private-long-input-restored-not-a-bundle", g.vm.state.input == longInput && g.vm.state.compose == "本机行程文本" &&
                File(g.directory, "explore-inputs.json").length() > 60000 && g.forbiddenNetwork == 0)
            val entered = CountDownLatch(1); val release = CountDownLatch(1)
            val blocker = thread { g.workspace.withSnapshot { entered.countDown(); release.await(6, TimeUnit.SECONDS) } }
            try {
                kotlin.check(entered.await(5, TimeUnit.SECONDS))
                withContext(Dispatchers.Main) { g.vm.input("本次发送原文"); g.vm.send("explicit-fixture-model"); g.vm.input("等待期间的新输入") }
            } finally { release.countDown(); blocker.join(6000) }
            until { !g.vm.state.busy && g.conversation().runs.isNotEmpty() }
            check("send-does-not-erase-new-input", g.vm.state.input == "等待期间的新输入" && g.conversation().messages.any { it.role == ConversationRole.user && it.text == "本次发送原文" })
            until { g.runner.state.value[first]?.phase == AgentPhase.failed }
            check("unconfigured-send-retains-real-failure", g.forbiddenNetwork == 0 && g.conversation().runs.last().state == ConversationRunState.failed && g.conversation().cards.isEmpty())
            val draftCard = g.call("prepareTripDraft", obj("name" to "A04真实草稿", "city" to "测试城", "days" to 2))
            val before = g.workspace.raw.value
            val preview = g.vm.cardTarget(draftCard, "preview-trip-draft")!!
            check("actual-prepared-card-does-not-create-trip", JSONObject(preview.draftJson!!).getString("title") == "A04真实草稿" && g.workspace.raw.value == before &&
                exploreCardContent(g.conversation(), draftCard).kind == ExploreCardKind.draft)
            withContext(Dispatchers.Main) { g.vm.adoptDraft(draftCard) }
            until { g.runner.systemRequests.value.any { it.kind == AgentSystemKind.confirmation } }
            val adopt = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.confirmation }
            val open = withContext(Dispatchers.Main) { g.vm.beginHost(adopt, "") }
            val receiptEntered = CountDownLatch(1); val receiptRelease = CountDownLatch(1)
            val receiptBlocker = thread { g.workspace.withSnapshot { receiptEntered.countDown(); receiptRelease.await(6, TimeUnit.SECONDS) } }
            val adopted = try {
                kotlin.check(receiptEntered.await(5, TimeUnit.SECONDS))
                val completing = async { g.vm.completeHost(adopt, "", AgentNativeResult.TripDraftAccepted(emptySet())) }
                until { g.vm.state.nativeReceiptPending }
                val duplicate = g.vm.completeHost(adopt, "", AgentNativeResult.TripDraftAccepted(emptySet()))
                check("retained-receipt-blocks-host-reload-and-duplicate", g.vm.state.host == adopt && !duplicate.accepted && !completing.isCompleted)
                receiptRelease.countDown(); receiptBlocker.join(6000)
                completing.await()
            } finally { receiptRelease.countDown(); receiptBlocker.join(6000) }
            until { g.runner.state.value[first]?.phase == AgentPhase.completed }
            val tripId = g.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id")
            check("actual-draft-adoption-updates-one-trip", open && adopted.accepted && !g.vm.state.nativeReceiptPending && g.workspace.snapshot()!!.getJSONArray("trips").length() == 1 &&
                g.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("title") == "A04真实草稿")
            withContext(Dispatchers.Main) { g.vm.adoptDraft(draftCard) }
            check("adopted-card-cannot-replay", g.vm.cardTarget(draftCard, "adopt-trip-draft") == null && g.workspace.snapshot()!!.getJSONArray("trips").length() == 1)
            val fileCard = g.call("exportWorkspace", JSONObject())
            val ref = g.vm.cardTarget(fileCard, "preview-artifact")!!.artifact!!
            val openedFile = app.contentResolver.openInputStream(Uri.parse(ref.contentUri))!!.bufferedReader().use { parse(it.readText()) }
            check("file-card-opens-real-core", openedFile.getJSONArray("trips").getJSONObject(0).getString("id") == tripId)
            withContext(Dispatchers.Main) { g.vm.artifactAction(fileCard, "save-artifact") }
            until { g.runner.systemRequests.value.any { it.kind == AgentSystemKind.artifact } }
            val save = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.artifact }
            kotlin.check(withContext(Dispatchers.Main) { g.vm.beginHost(save, "") })
            val target = File(g.directory, "saved-core.json")
            val saved = ArtifactFiles.saveDocument(app, g.registry.artifactFor(save), Uri.fromFile(target))
            val savedReceipt = g.vm.completeHost(save, "", AgentNativeResult.ArtifactFinished(saved))
            check("save-card-uses-real-private-io-and-receipt", savedReceipt.accepted && saved.status == ArtifactSystemStatus.savedToFile && parse(target.readText()).getJSONArray("trips").length() == 1)
            until { g.runner.state.value[first]?.phase == AgentPhase.completed }
            g.call("requestPhotoSelection", JSONObject())
            val photo = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.photo }
            val lockEntered = CountDownLatch(1); val unlock = CountDownLatch(1)
            val fileLock = thread { g.conversations.store.update { archive -> lockEntered.countDown(); unlock.await(6, TimeUnit.SECONDS); archive } }
            try {
                kotlin.check(lockEntered.await(5, TimeUnit.SECONDS))
                val opening = async(Dispatchers.Main) { g.vm.beginHost(photo, "") }
                until { g.vm.state.busy }
                withContext(Dispatchers.Main) { g.vm.leavePresentation() }
                unlock.countDown(); fileLock.join(6000)
                check("departed-page-does-not-launch-claimed-request", !opening.await() && g.vm.state.host == null &&
                    g.runner.systemRequests.value.none { it.effectId == photo.effectId })
            } finally { unlock.countDown(); fileLock.join(6000) }
            until { g.runner.state.value[first]?.phase in setOf(AgentPhase.failed, AgentPhase.cancelled) }
            g.call("requestPhotoSelection", JSONObject())
            val attachment = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.photo }
            kotlin.check(withContext(Dispatchers.Main) { g.vm.beginHost(attachment, "") })
            val sessionId = attachment.sessionId!!
            val image = Bitmap.createBitmap(180, 100, Bitmap.Config.ARGB_8888)
            val source = File(g.directory, "attachment.png")
            source.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }; image.recycle()
            g.media.markPickerLaunched(sessionId)
            kotlin.check(g.media.acceptPickedPhoto(sessionId, app.contentResolver, Uri.fromFile(source)).accepted)
            kotlin.check(g.media.previewCrop(sessionId).accepted)
            kotlin.check(g.media.applyCrop(sessionId) is MediaApplyResult.Prepared)
            val closedDir = File(g.directory, "media-drafts/closed")
            kotlin.check(closedDir.setWritable(false) && !closedDir.canWrite())
            val firstReceipt = try { g.vm.completeHost(attachment, "", AgentNativeResult.Completed) }
                finally { kotlin.check(closedDir.setWritable(true)) }
            val toolAfterSave = g.conversations.tool(first, attachment.runId, attachment.toolCallId)!!
            check("media-result-saved-before-close-failure", !firstReceipt.accepted && toolAfterSave.state == ConversationToolState.completed &&
                g.vm.state.host == attachment && g.media.current(sessionId) == null)
            val retried = g.vm.completeHost(attachment, "", AgentNativeResult.Completed)
            check("media-retry-only-closes-after-saved-receipt", retried.accepted && g.vm.state.host == null && g.media.current(sessionId) == null &&
                g.conversations.tool(first, attachment.runId, attachment.toolCallId) == toolAfterSave)
            until { g.runner.state.value[first]?.phase == AgentPhase.completed }
            val originalEntries = exploreEntries(requireNotNull(g.vm.current())).map { it.id }
            val originalInput = g.vm.state.input
            val selectedPhoto = requireNotNull(withContext(Dispatchers.Main) {
                g.vm.sheet(ExploreSheet.attachments)
                g.vm.photoAttachment()
            })
            check("attachment-tap-returns-only-its-own-photo-request", selectedPhoto.conversationId == first &&
                selectedPhoto.kind == AgentSystemKind.photo && selectedPhoto.runId != attachment.runId &&
                g.runner.isPending(selectedPhoto) && g.vm.state.sheet == ExploreSheet.attachments)
            kotlin.check(withContext(Dispatchers.Main) { g.vm.beginHost(selectedPhoto, "") })
            val reopened = requireNotNull(ConversationStore(g.directory).state.value).conversations.single { it.id == first }
            check("attachment-host-leaves-picker-request-recoverable", reopened.runs.single { it.id == selectedPhoto.runId }.state ==
                ConversationRunState.waiting_user &&
                reopened.tools.single { it.call.id == selectedPhoto.toolCallId && it.runId == selectedPhoto.runId }.let {
                    it.state == ConversationToolState.waiting_user && it.effectId == selectedPhoto.effectId && !it.result.isNullOrBlank()
                })
            g.bind()
            val reattached = withContext(Dispatchers.Main) {
                !g.vm.restorePhotoAttachment(selectedPhoto.copy(effectId = "wrong-effect")) &&
                    g.vm.restorePhotoAttachment(selectedPhoto)
            }
            check("attachment-restores-only-original-request", reattached && g.vm.state.host == selectedPhoto &&
                g.vm.state.sheet == ExploreSheet.attachments && g.vm.state.input == originalInput)
            val photoCancelled = g.vm.completeHost(selectedPhoto, "", AgentNativeResult.Cancelled)
            check("attachment-cancel-retains-panel-and-visible-conversation", photoCancelled.accepted && g.vm.state.host == null &&
                g.vm.state.sheet == ExploreSheet.attachments && g.vm.state.input == originalInput &&
                exploreEntries(requireNotNull(g.vm.current())).map { it.id } == originalEntries)
            val sheetLocked = CountDownLatch(1); val releaseSheet = CountDownLatch(1)
            val sheetFileLock = thread {
                g.conversations.store.update { archive -> sheetLocked.countDown(); releaseSheet.await(6, TimeUnit.SECONDS); archive }
            }
            try {
                kotlin.check(sheetLocked.await(5, TimeUnit.SECONDS))
                val opening = async(Dispatchers.Main) { g.vm.photoAttachment() }
                until { g.vm.state.busy }
                withContext(Dispatchers.Main) {
                    g.vm.sheet(ExploreSheet.compose)
                    g.vm.sheet(ExploreSheet.none)
                    g.vm.sheet(ExploreSheet.attachments)
                }
                releaseSheet.countDown(); sheetFileLock.join(6000)
                check("attachment-early-dismissal-cancels-only-that-launch", opening.await() == null && g.vm.state.host == null &&
                    g.vm.state.sheet == ExploreSheet.attachments && g.vm.state.input == originalInput &&
                    g.runner.systemRequests.value.none { it.conversationId == first && it.kind == AgentSystemKind.photo } &&
                    exploreEntries(requireNotNull(g.vm.current())).map { it.id } == originalEntries)
            } finally { releaseSheet.countDown(); sheetFileLock.join(6000) }
            withContext(Dispatchers.Main) { g.vm.sheet(ExploreSheet.none) }
            val second = g.conversations.create("另一个会话", ConversationContext.Global).entityId!!
            until { g.vm.state.conversationId == second }
            check("old-card-cannot-act-in-another-conversation", g.vm.cardTarget(fileCard, "share-artifact") == null)
            g.conversations.select(first)
            until { g.vm.state.conversationId == first }
            val guide = "第一天参观天坛，停留30分钟。"
            g.call("extractGuide", obj("guide" to guide, "city" to "北京"))
            val noKeyGuide = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.guide }
            kotlin.check(withContext(Dispatchers.Main) { g.vm.beginHost(noKeyGuide, "fixture-model") })
            withContext(Dispatchers.Main) { g.vm.extractGuide(noKeyGuide, "fixture-model", DeepSeekClient(g.credentials)) }
            until { !g.vm.state.guideReceiving && g.runner.state.value[first]?.phase == AgentPhase.failed && g.vm.state.host == null }
            check("failed-guide-receipt-closes-host-with-reason", g.vm.state.host == null && g.vm.state.message.isNotBlank() && g.forbiddenNetwork == 0)
            g.credentials.writeCredential(Provider.DeepSeek, "synthetic-local-only")
            var requests = 0
            val http = OkHttpClient.Builder().addInterceptor { chain ->
                requests++
                val extracted = obj("title_suggestion" to "真实提取回执", "city" to "北京", "events" to JSONArray().put(obj(
                    "day" to 1, "place_name" to "天坛", "source_quote" to guide, "time_facts" to obj("duration" to obj("min" to 30, "max" to 30)))))
                fun frame(delta: JSONObject, finish: Any = JSONObject.NULL) = "data: " + obj("model" to "fixture-model", "choices" to JSONArray().put(obj("index" to 0, "delta" to delta, "finish_reason" to finish))) + "\n\n"
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("synthetic")
                    .body((frame(obj("content" to extracted.toString())) + frame(JSONObject(), "stop") + "data: [DONE]\n\n").toResponseBody("text/event-stream".toMediaType())).build()
            }.build()
            try {
                g.call("extractGuide", obj("guide" to guide, "city" to "北京"))
                val extraction = g.runner.systemRequests.value.first { it.kind == AgentSystemKind.guide }
                kotlin.check(withContext(Dispatchers.Main) { g.vm.beginHost(extraction, "fixture-model") })
                withContext(Dispatchers.Main) { g.vm.extractGuide(extraction, "fixture-model", DeepSeekClient(g.credentials, http)) }
                until { !g.vm.state.guideReceiving && g.runner.state.value[first]?.phase == AgentPhase.completed && g.vm.state.host == null }
                val guideCard = g.conversation().cards.last()
                val actualDraft = JSONObject(g.vm.cardTarget(guideCard, "preview-trip-draft")!!.draftJson!!)
                check("controlled-c03-produces-real-candidate-not-core", requests == 1 && g.forbiddenNetwork == 0 &&
                    ImportActions.allEvents(actualDraft).single().getJSONObject("sourceFacts").getJSONObject("duration").getDouble("min") == 30.0 &&
                    g.workspace.snapshot()!!.getJSONArray("trips").length() == 1)
            } finally { http.connectionPool.evictAll(); http.dispatcher.executorService.shutdown() }
            val dayId = g.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getString("id")
            g.conversations.selectTarget(first, ConversationContext(tripId, dayId))
            val beforeAssessment = g.workspace.raw.value
            val assessmentCard = g.call("evaluateDay", obj("tripId" to tripId, "dayId" to dayId))
            val actualAssessment = JSONObject(assessmentCard.dataJson).getJSONObject("data")
            check("assessment-card-from-real-service-without-write", actualAssessment.toString() == g.assessment.evaluateDay(tripId, dayId).toJson().toString() &&
                JSONObject(currentAssessmentCard(assessmentCard, g.assessment).dataJson).getJSONObject("data").getString("status") == "incomplete" && g.workspace.raw.value == beforeAssessment)
            g.conversations.selectTarget(first, ConversationContext.Global)
            // Explicit UI-only layout input. This is not a supplier reply or a production default conversation.
            val layoutRun = g.conversations.beginRun(first, "长回复排版夹具", ConversationContext.Global).entityId!!
            g.conversations.appendMessage(first, ConversationMessage("layout-reply", layoutRun, ConversationRole.assistant,
                "用于滚动与字号检查的合成段落，保留当前会话的真实卡片和文件。\n".repeat(400), ConversationContext.Global, System.currentTimeMillis()))
            g.conversations.setRunState(first, layoutRun, ConversationRunState.completed)
            val conversationSeed = File(g.directory, "ui-seed-conversations.json").apply { writeText(g.conversations.store.file.readText(), Charsets.UTF_8) }
            val coreSeed = File(g.directory, "ui-seed-core.json").apply { writeText(g.workspace.raw.value, Charsets.UTF_8) }
            File(g.directory, "ui-seed-manifest.json").writeText(obj("conversationFile" to conversationSeed.absolutePath,
                "coreFile" to coreSeed.absolutePath, "assetDirectory" to g.assets.directory.absolutePath,
                "scope" to "synthetic native UI seed; normal app same authority; layout reply is synthetic; no supplier/system UI").toString(), Charsets.UTF_8)
            result.getJSONObject(result.length() - 1).put("uiSeedDirectory", g.directory.absolutePath)
        } finally { g.close() }
        val transition = ExploreStreamReveal()
        val graphemes = listOf(1, 6, 7)
        val emojiText = AnnotatedString("一👩‍💻二")
        val startGlyph = transition.frame(emojiText, graphemes, 0)
        val beforeNext = transition.frame(emojiText, graphemes, 29_999_999)
        val nextGlyph = transition.frame(emojiText, graphemes, 30_000_000)
        val thirdGlyph = transition.frame(emojiText, graphemes, 60_000_000)
        val settledFirst = transition.frame(emojiText, graphemes, 90_000_000)
        val settledAll = transition.frame(emojiText, graphemes, 150_000_000)
        check("stream-reveals-graphemes-with-30ms-stagger-and-90ms-clarity",
            startGlyph.text == "一" && startGlyph.spanStyles.single().item.shadow?.blurRadius == 6f &&
                beforeNext.text == "一" && nextGlyph.text == "一👩‍💻" && thirdGlyph.text == emojiText.text &&
                settledFirst.spanStyles.none { it.start == 0 } && settledAll.spanStyles.isEmpty())
        val formatted = formatAssistantReply("第一站是 **👩‍💻天坛**。\n保留 *、\\**文字** 和 **未闭合")
        check("assistant-emphasis-preserves-newlines-emoji-and-literal-stars",
            formatted.text == "第一站是 👩‍💻天坛。\n保留 *、\\**文字** 和 **未闭合" &&
                formatted.spanStyles.single().let { it.item.fontWeight == FontWeight.Bold && formatted.text.substring(it.start, it.end) == "👩‍💻天坛" })
        val chunks = listOf("到*", "到**", "到**👩‍💻", "到**👩‍💻天坛*", "到**👩‍💻天坛**")
        check("assistant-stream-emphasis-does-not-show-split-delimiters",
            chunks.map { formatAssistantReply(it, streaming = true).text } == listOf("到", "到", "到👩‍💻", "到👩‍💻天坛", "到👩‍💻天坛") &&
                chunks.takeLast(3).all { formatAssistantReply(it, streaming = true).spanStyles.single().item.fontWeight == FontWeight.Bold })
        val withLiteral = formatAssistantReply("原样输入 `**原文**`、`**未闭合`，再去 **天坛**。")
        val pendingLiteral = "原样输入 `**原文**"
        check("assistant-emphasis-preserves-literal-examples",
            withLiteral.text == "原样输入 `**原文**`、`**未闭合`，再去 天坛。" &&
                withLiteral.spanStyles.single().let { withLiteral.text.substring(it.start, it.end) == "天坛" } &&
                formatAssistantReply(pendingLiteral, streaming = true) == AnnotatedString(pendingLiteral))
        val readPrefix = formatAssistantReply("正文已经读完。**未闭合", streaming = true)
        val revised = formatAssistantReply("正文已经读完。**未闭合\n下一行", streaming = true)
        val continued = ExploreStreamReveal().apply { acceptAll(readPrefix.text, readPrefix.length) }
            .frame(revised, (1..revised.length).toList(), 0)
        check("assistant-emphasis-revision-keeps-reading-position",
            continued.text.startsWith("正文已经读完。**") && continued.length > readPrefix.length)
        val animatedStrong = ExploreStreamReveal().frame(formatAssistantReply("**👩‍💻**"), listOf(5), 0)
        check("assistant-emphasis-keeps-reveal-annotation-on-the-display-grapheme",
            animatedStrong.text == "👩‍💻" && animatedStrong.spanStyles.size == 2 &&
                animatedStrong.spanStyles.any { it.item.fontWeight == FontWeight.Bold } &&
                animatedStrong.spanStyles.any { it.item.shadow?.blurRadius == 6f })
        val releaseSecondChunk = CountDownLatch(1)
        val releaseStream = CountDownLatch(1)
        val initialChunk = "受控**流式分片"
        val secondChunk = "后续分片👩‍💻**"
        val outgoingText = "发送**原文**仍有记录"
        var nativeCall: Call? = null
        val streamingHttp = OkHttpClient.Builder().addInterceptor { chain ->
            nativeCall = chain.call()
            fun frame(text: String, finish: Any = JSONObject.NULL) = "data: " + obj("model" to "fixture-model", "choices" to JSONArray().put(
                obj("index" to 0, "delta" to obj("content" to text), "finish_reason" to finish))) + "\n\n"
            val body = object : ResponseBody() {
                private var part = 0
                private val input = object : Source {
                    override fun read(sink: Buffer, byteCount: Long): Long {
                        if (part > 2) return -1
                        val value = when (part++) {
                            0 -> frame(initialChunk)
                            1 -> {
                                releaseSecondChunk.await(15, TimeUnit.SECONDS)
                                if (chain.call().isCanceled()) throw IOException("controlled call cancelled")
                                frame(secondChunk)
                            }
                            else -> {
                                releaseStream.await(15, TimeUnit.SECONDS)
                                if (chain.call().isCanceled()) throw IOException("controlled call cancelled")
                                frame("", "stop") + "data: [DONE]\n\n"
                            }
                        }
                        return value.toByteArray(Charsets.UTF_8).size.toLong().also { sink.writeUtf8(value) }
                    }
                    override fun timeout() = Timeout.NONE
                override fun close() { releaseSecondChunk.countDown(); releaseStream.countDown() }
                }.buffer()
                override fun contentType() = "text/event-stream".toMediaType()
                override fun contentLength() = -1L
                override fun source() = input
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("synthetic").body(body).build()
        }.build()
        val streamed = Graph(app, streamingHttp)
        var activity: ComponentActivity? = null
        fun visibleNode(label: String): AccessibilityNodeInfo? {
            fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (node.isVisibleToUser && (node.text?.toString() == label ||
                        node.contentDescription?.endsWith(" · $label") == true)) return node
                for (idx in 0 until node.childCount) node.getChild(idx)?.let { find(it)?.let { box -> return box } }
                return null
            }
            return instrumentation?.uiAutomation?.rootInActiveWindow?.let(::find)
        }
        fun visibleBounds(label: String) = visibleNode(label)?.let { Rect().also(it::getBoundsInScreen) }
        fun saveScreenshot(name: String) {
            val screenshot = requireNotNull(instrumentation?.uiAutomation?.takeScreenshot())
            try {
                File(app.filesDir, name).outputStream().use { output ->
                    kotlin.check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally { screenshot.recycle() }
        }
        try {
            streamed.credentials.writeCredential(Provider.DeepSeek, "synthetic-stream-only")
            streamed.bind()
            val id = streamed.conversations.create("真实Runner流式停止", ConversationContext.Global).entityId!!
            until { streamed.vm.state.conversationId == id }
            if (instrumentation != null) {
                streamed.preferences.saveChatBubbleColors(true, true)
                val rendered = instrumentation.startActivitySync(Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
                activity = rendered
                withContext(Dispatchers.Main) {
                    rendered.setContent {
                        WarmTheme(DisplayPreferences()) {
                            ExploreChatPage(streamed.vm, streamed.conversations, streamed.runner, streamed.registry,
                                streamed.profileStore, streamed.preferences, streamed.media, streamed.assets, streamed.workspace,
                                streamed.assessment, onHistory = {}, onSettings = {}, onCardTarget = {},
                                onNativeRequest = {}, onImeVisible = {}, workspaceBusy = false,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars))
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) { streamed.vm.input(outgoingText); streamed.vm.send("fixture-model") }
            until { streamed.runner.state.value[id]?.text == initialChunk }
            check("real-runner-stream-reaches-visible-projection", visibleStream(streamed.conversation(), streamed.runner.state.value[id]) == initialChunk)
            if (instrumentation != null) {
                until { listOf("受控流式分片", outgoingText, "停止", "我的消息", "助手消息").all { visibleBounds(it) != null } }
                val incoming = requireNotNull(visibleBounds("受控流式分片"))
                val outgoing = requireNotNull(visibleBounds(outgoingText))
                val assistantName = requireNotNull(visibleBounds("助手消息"))
                val userName = requireNotNull(visibleBounds("我的消息"))
                check("stream-actual-role-bubbles", assistantName.centerX() < userName.centerX() &&
                    outgoing.top < incoming.top && incoming.left >= assistantName.left && outgoing.right <= userName.right)
                saveScreenshot("qa-ui68-stream.png")
                releaseSecondChunk.countDown()
                val twoChunks = "受控流式分片后续分片👩‍💻"
                until { visibleBounds(twoChunks) != null }
                check("second-sse-fragment-visible-in-original-thread",
                    streamed.runner.state.value[id]?.text == initialChunk + secondChunk && streamed.vm.state.conversationId == id)
                var stop = visibleNode("停止")
                while (stop != null && !stop.isClickable) stop = stop.parent
                check("stop-is-clicked-in-the-production-composer",
                    stop?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
            } else {
                withContext(Dispatchers.Main) { streamed.vm.stop() }
            }
            until { nativeCall?.isCanceled() == true }
            releaseSecondChunk.countDown()
            releaseStream.countDown()
            until { !streamed.vm.state.busy && streamed.runner.state.value[id]?.phase == AgentPhase.cancelled }
            check("vm-stop-cancels-stream-and-keeps-saved-user-message", streamed.conversation().messages.any { it.text == outgoingText } &&
                streamed.conversation().messages.none { it.role == ConversationRole.assistant && it.text.contains("后续分片") } &&
                visibleStream(streamed.conversation(), streamed.runner.state.value[id]).isEmpty())
            if (instrumentation != null) {
                val savedRun = streamed.conversations.beginRun(id, "回看原始正文", ConversationContext.Global).entityId!!
                val savedReply = "第一站是 **天坛**。"
                streamed.conversations.appendMessage(id, ConversationMessage("emphasis-history", savedRun,
                    ConversationRole.assistant, savedReply, ConversationContext.Global, System.currentTimeMillis()))
                streamed.conversations.setRunState(id, savedRun, ConversationRunState.completed)
                until { visibleBounds("第一站是 天坛。") != null }
                check("saved-assistant-emphasis-keeps-the-stored-reply",
                    ConversationStore(streamed.directory).state.value?.conversations?.single { it.id == id }
                        ?.messages?.any { it.id == "emphasis-history" && it.text == savedReply } == true &&
                        visibleBounds(savedReply) == null)
                saveScreenshot("qa-emphasis-history.png")
                val tripTitle = "北京春日慢旅行跨区散步和公共交通安排"
                val assessmentTrip = WarmAssessmentChecks.fixture().put("title", tripTitle)
                val fixture = obj("trips" to JSONArray().put(assessmentTrip), "activeTripId" to "trip")
                kotlin.check(streamed.workspace.replace(JSONObject(export(fixture)), saveRestorePoint = false).accepted)
                val target = ConversationContext("trip", "day")
                val assessmentId = streamed.conversations.create("合成评估会话", target).entityId!!
                until { streamed.vm.state.conversationId == assessmentId }
                val toolInput = obj("tripId" to "trip", "dayId" to "day")
                val assessmentCard = streamed.call("evaluateDay", toolInput)
                val assessed = exploreCardContent(streamed.conversation(), currentAssessmentCard(assessmentCard, streamed.assessment))
                check("live-assessment-title-identifies-day-and-status", assessed.title == "Day 1 · 时间安排合理" &&
                    assessed.assessmentStatus == "within-window" && assessed.fields.none { it.label == "结果" })
                val metricLabels = listOf("预计结束", "目标结束", "可用余量")
                until { visibleBounds("11:00") != null && metricLabels.all { visibleBounds(it) != null } }
                val metrics = metricLabels.map { requireNotNull(visibleBounds(it)) }
                val fontScale = app.resources.configuration.fontScale
                val sequential = metrics.zipWithNext()
                check("live-assessment-row-or-stack", if (fontScale > 1.3f) sequential.all { (a, b) -> a.top < b.top && a.left == b.left }
                    else sequential.all { (a, b) -> a.left < b.left })
                saveScreenshot("qa-card22-assessment-before.png")
                kotlin.check(streamed.workspace.mutate { next ->
                    next.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0)
                        .getJSONObject("plan").getJSONObject("end").put("minute", 668)
                    MutationStatus.applied
                }.accepted)
                until { visibleBounds("11:08") != null && visibleBounds("11:00") == null }
                check("existing-assessment-card-refreshes-actual-deadline",
                    streamed.conversation().cards.single().id == assessmentCard.id && streamed.vm.state.conversationId == assessmentId)
                instrumentation.uiAutomation.waitForIdle(180, 2000)
                saveScreenshot("qa-card22-assessment-after.png")

                val fileId = streamed.conversations.create("合成长图文件会话", target).entityId!!
                until { streamed.vm.state.conversationId == fileId }
                val fileCard = streamed.call("renderLongImage", toolInput.put("notes", true)
                    .put("transport", true).put("unscheduled", false))
                val fileName = "$tripTitle.png"
                val buttons = listOf("预览", "保存图片", "分享")
                until { visibleBounds(fileName) != null && buttons.all { visibleBounds(it) != null } }
                val nameNode = requireNotNull(visibleNode(fileName))
                val file = requireNotNull(streamed.vm.cardTarget(fileCard, "preview-artifact")?.artifact)
                val positions = buttons.map { requireNotNull(visibleBounds(it)) }
                check("real-png-card-keeps-filename-and-reachable-actions", nameNode.text.toString() == file.displayName &&
                    file.mimeType == "image/png" && positions.zipWithNext().none { (a, b) -> Rect.intersects(a, b) })
                saveScreenshot("qa-card22-png.png")
            }
        } finally {
            activity?.let { rendered -> withContext(Dispatchers.Main) { rendered.finish() } }
            releaseSecondChunk.countDown(); releaseStream.countDown(); streamed.close()
            streamingHttp.connectionPool.evictAll(); streamingHttp.dispatcher.executorService.shutdown()
        }
        return@runBlocking result
    }
    private suspend fun until(test: () -> Boolean) = withTimeout(10000) { while (!test()) delay(10) }
    @JvmStatic fun main(args: Array<String>) {
        val values = pure(); println(values)
        kotlin.check((0 until values.length()).all { values.getJSONObject(it).getBoolean("passed") })
    }
}

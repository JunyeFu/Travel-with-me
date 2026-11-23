package me.travel.journal.repairs

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.system.Os
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.services.deepseek.DeepSeekToolCall
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject

/** Real Runner/Actions/Stores/C03 with synthetic SSE and credentials. No external network or picker UI. */
object WarmAgentRunnerChecks {
    private val target = ConversationContext("trip", "day", "event")
    private const val model = "a02-fixture-model"
    private const val syntheticKey = "a02-synthetic-never-a-provider-key"
    private fun evidenceRoot(context: Context) = File(context.filesDir, "qa-warm-agent").apply { mkdirs() }

    private fun call(id: String, name: String, args: String = "{}") = DeepSeekToolCall(id, name, args)
    private fun stay(id: String = "stay") = call(id, "setCurrentEventStay", "{\"minMinutes\":45,\"maxMinutes\":60}")
    private fun frame(delta: JSONObject, finish: String? = null) = "data: " + obj("model" to model, "choices" to
        JSONArray().put(obj("index" to 0, "delta" to delta, "finish_reason" to (finish ?: JSONObject.NULL)))).toString() + "\n\n"
    private fun sse(vararg calls: DeepSeekToolCall): String = frame(obj("reasoning_content" to "仅协议内部字段",
        "tool_calls" to JSONArray(calls.mapIndexed { i, c -> c.toJson().put("index", i) }))) +
        frame(JSONObject(), "tool_calls") + "data: [DONE]\n\n"
    private fun text() = frame(obj("content" to "已处理本机结果")) + frame(JSONObject(), "stop") + "data: [DONE]\n\n"
    private data class Reply(val body: String, val code: Int = 200, val hold: Boolean = false, val before: (() -> Unit)? = null)

    private class Fixture(context: Context, replies: List<Reply>,
        val dir: File = File(evidenceRoot(context), uid()).apply { mkdirs() },
        assessmentTrip: JSONObject? = null,
        conversationDirectory: File = dir,
    ) {
        private val seed = export(obj("trips" to JSONArray().put(assessmentTrip ?: obj("id" to "trip", "title" to "真实本机夹具",
            "city" to "测试城", "locations" to JSONObject(), "unscheduled" to JSONArray(), "days" to JSONArray().put(
                obj("id" to "day", "title" to "第一天", "events" to JSONArray().put(obj("id" to "event", "title" to "当前事件",
                    "note" to "保留人工备注", "visit" to obj("min" to 10, "max" to 20))))))), "activeTripId" to "trip"))
        val workspace = WorkspaceStore(File(dir, "workspace.json"), File(dir, "restore.json")) { seed }
        val assets = AssetStore(dir)
        val presentation = PresentationStore(dir, assets)
        val actions = WorkspaceActions(workspace, presentation)
        val assessment = DayPlanService(workspace)
        private val profile = ProfileStore(dir, assets)
        val media = MediaActions(dir, assets, actions, presentation, profile)
        val credentials = CredentialStore(dir)
        val conversations = ConversationActions(ConversationStore(conversationDirectory), workspace)
        private val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = preferenceScope,
            produceFile = { File(dir, "preferences.preferences_pb") }))
        private val routes = DayRouteActions(workspace)
        val registry = ToolRegistry(actions, presentation, conversations, DayPlanActions(workspace), assessment,
            ImportActions(actions), ArtifactActions(context, workspace, presentation), media, ProfileActions(profile),
            preferences, credentials, NavigationActions(workspace, preferences), routes,
            DayJourneyActions(workspace, routes, DayJourneyStore(dir)))
        val requests = CopyOnWriteArrayList<JSONObject>()
        val calls = CopyOnWriteArrayList<Call>()
        val holding = CopyOnWriteArrayList<Call>()
        private val queue = ArrayDeque(replies)
        private val http = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor { chain ->
            val reply = synchronized(queue) { queue.removeFirstOrNull() } ?: throw IOException("No fixture response")
            val body = Buffer().also { chain.request().body!!.writeTo(it) }.readUtf8()
            requests.add(JSONObject(body))
            reply.before?.invoke()
            if (reply.hold) {
                holding.add(chain.call())
                while (!chain.call().isCanceled()) Thread.sleep(5)
                throw IOException("Fixture cancelled")
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(reply.code)
                .message("fixture").body(reply.body.toResponseBody("text/event-stream".toMediaType())).build()
        }.build()
        private val client = DeepSeekClient(credentials, Call.Factory { request -> http.newCall(request).also(calls::add) })
        val runner = AgentRunner(conversations, actions, assessment, media, credentials, client, registry)

        init { if (conversationDirectory == dir) check(credentials.writeCredential(Provider.DeepSeek, syntheticKey).accepted) }
        fun add(vararg replies: Reply) { synchronized(queue) { queue.addAll(replies) } }
        fun create() = conversations.create("A02夹具", target).entityId!!
        fun saved(id: String) = conversations.store.state.value!!.conversations.first { it.id == id }
        fun visit() = workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days")
            .getJSONObject(0).getJSONArray("events").getJSONObject(0).getJSONObject("visit")
        suspend fun phase(id: String, expected: AgentPhase) {
            fun failure(): String {
                val current = saved(id)
                val actual = runner.state.value[id]
                return "Agent QA ${current.messages.firstOrNull { it.role == ConversationRole.user }?.text}: " +
                    "expected=$expected actual=${actual?.phase} reason=${actual?.message} http=${requests.size} " +
                    "runs=${current.runs.map { it.state }} tools=${current.tools.map { it.call.name to it.state }}"
            }
            try {
                withTimeout(8000) {
                    while (true) {
                        val actual = runner.state.value[id]?.phase
                        if (actual == expected) break
                        check(actual !in setOf(AgentPhase.failed, AgentPhase.cancelled,
                            AgentPhase.completed, AgentPhase.interrupted, AgentPhase.needs_verification)) { failure() }
                        delay(5)
                    }
                    // A waiting/completed state is published immediately before the worker returns.
                    delay(20)
                }
            } catch (timeout: TimeoutCancellationException) {
                throw IllegalStateException(failure(), timeout)
            }
        }
        suspend fun close() {
            runner.cancelAllAndJoin()
            preferenceScope.cancel()
            http.dispatcher.executorService.shutdown()
            http.connectionPool.evictAll()
        }
        fun reopened() = AgentRunner(ConversationActions(ConversationStore(dir), workspace), actions, assessment, media, credentials, client)
    }

    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val out = pure()
        fun check(id: String, value: Boolean, observed: JSONObject? = null) {
            out.put(obj("id" to id, "passed" to value).apply { observed?.let { put("observed", it) } })
        }
        val update = call("stay", "updateEvent", obj("tripId" to "trip", "dayId" to "day", "eventId" to "event",
            "fields" to obj("visit" to obj("min" to 45, "max" to 60))).toString())
        val evaluate = call("assessment", "evaluateDay", obj("tripId" to "trip", "dayId" to "day").toString())
        val chain = Fixture(context, listOf(Reply(sse(update)), Reply(sse(evaluate)), Reply(text())),
            assessmentTrip = WarmAssessmentChecks.fixture())
        try {
            val id = chain.create()
            val before = chain.assessment.evaluateDay("trip", "day")
            val result = chain.runner.send(id, "修改停留并评估", target, model)
            chain.phase(id, AgentPhase.completed)
            val c = chain.saved(id)
            val actual = chain.assessment.evaluateDay("trip", "day")
            val tools = chain.registry.definitions()
            check("A02-real-stay-and-assessment-chain", result.accepted && chain.visit().getInt("min") == 45 &&
                chain.visit().getInt("max") == 60 && JSONObject(c.tools.last().result!!).getJSONObject("data").toString() ==
                actual.toJson().toString() && c.tools.map { it.call } == listOf(update, evaluate) &&
                before.completionSeconds == AssessmentRange(34200.0, 34800.0) &&
                actual.latest && actual.completionSeconds == AssessmentRange(36300.0, 37200.0) &&
                actual.marginSeconds == AssessmentRange(2400.0, 3300.0),
                obj("before" to before.toJson(), "after" to actual.toJson(), "runId" to result.entityId))
            val received = chain.requests.drop(1).map { request -> objects(request.getJSONArray("messages")).last() }
            check("A02-real-result-before-model-roundtrip", chain.requests.size == 3 &&
                chain.requests.all { it.getString("model") == model && it.getJSONArray("tools").toString() == tools.toString() } &&
                received.map { it.getString("tool_call_id") to it.getString("content") } == c.tools.map { it.call.id to it.result } &&
                chain.requests[1].getJSONArray("messages").getJSONObject(2).getString("reasoning_content") == "仅协议内部字段" &&
                c.messages.last().text == "已处理本机结果" && c.runs.single().state == ConversationRunState.completed,
                obj("requestCount" to chain.requests.size, "toolIds" to JSONArray(received.map { it.getString("tool_call_id") })))
            check("A02-no-credential-in-conversation", !chain.conversations.store.file.readText().contains(syntheticKey))
        } finally { chain.close() }

        val dedupe = Fixture(context, emptyList())
        try {
            dedupe.add(Reply(sse(stay())), Reply(sse(stay()), before = {
                check(dedupe.actions.updateEvent("trip", "day", "event", obj("visit" to obj("min" to 80, "max" to 90))).accepted)
            }), Reply(text()))
            val id = dedupe.create()
            val first = dedupe.runner.send(id, "相同消息", target, model).entityId!!
            dedupe.phase(id, AgentPhase.completed)
            check("A02-duplicate-id-reuses-saved-result", dedupe.visit().getInt("min") == 80 && dedupe.saved(id).tools.size == 1 &&
                dedupe.saved(id).messages.count { it.role == ConversationRole.tool } == 2)
            dedupe.add(Reply(sse(stay())), Reply(text()))
            val second = dedupe.runner.send(id, "相同消息", target, model).entityId!!
            dedupe.phase(id, AgentPhase.completed)
            check("A02-identical-text-is-new-run", first != second && dedupe.visit().getInt("min") == 45 &&
                dedupe.saved(id).tools.map { it.runId }.distinct().size == 2)
        } finally { dedupe.close() }

        val wait = Fixture(context, listOf(Reply(sse(call("photo", "requestPhotoSelection"), stay(), call("after-photo", "getDayAssessment"))), Reply(text())))
        try {
            val id = wait.create()
            wait.runner.send(id, "改停留后选图", target, model)
            wait.phase(id, AgentPhase.waiting_user)
            val request = wait.runner.systemRequests.value.single()
            val session = wait.media.current(request.sessionId!!)!!
            check("A02-photo-wait-has-real-owner-session", session.request.owner == MediaOwner(id, request.runId) &&
                session.request.target == MediaTarget.Attachment(request.effectId) && wait.visit().getInt("min") == 10 &&
                wait.saved(id).tools.size == 1 && wait.requests.size == 1)
            check("A02-same-conversation-one-run", !wait.runner.send(id, "不能并发", target, model).accepted)
            check("A02-photo-no-result-no-resume", !wait.runner.resume(request, model).accepted && wait.requests.size == 1)
            check("A02-forged-system-owner-rejected", !wait.runner.resume(request.copy(effectId = uid()), model).accepted)
            kotlin.check(wait.runner.claimSystemRequest(request).status == MutationStatus.applied)
            kotlin.check(wait.runner.claimSystemRequest(request).status != MutationStatus.applied)
            val bitmap = Bitmap.createBitmap(96, 60, Bitmap.Config.ARGB_8888)
            val photo = File(wait.dir, "synthetic.png")
            photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
            val launched = wait.media.markPickerLaunched(request.sessionId)
            kotlin.check(launched.accepted) { "A02 photo fixture launch: ${launched.status} ${launched.message}" }
            val picked = wait.media.acceptPickedPhoto(request.sessionId, context.contentResolver, Uri.fromFile(photo))
            kotlin.check(picked.accepted) { "A02 photo fixture import: ${picked.status} ${picked.message}" }
            val preview = wait.media.previewCrop(request.sessionId)
            kotlin.check(preview.accepted) { "A02 photo fixture preview: ${preview.status} ${preview.message}" }
            val applied = wait.media.applyCrop(request.sessionId)
            kotlin.check(applied is MediaApplyResult.Prepared) { "A02 photo fixture apply: $applied" }
            check("A02-real-media-prepared-before-resume", wait.media.current(request.sessionId)?.let {
                it.phase == MediaPhase.Prepared && it.resultAssetId == applied.assetId
            } == true)
            val resumed = wait.runner.resume(request, model)
            kotlin.check(resumed.accepted) { "A02 photo fixture resume: ${resumed.status} ${resumed.message}" }
            check("A02-valid-photo-resume-accepted", resumed.accepted)
            wait.phase(id, AgentPhase.completed)
            check("A02-resume-finishes-batch-before-network", wait.saved(id).tools.size == 3 &&
                wait.saved(id).tools.all { it.state == ConversationToolState.completed } && wait.requests.size == 2 &&
                wait.visit().getInt("min") == 45 && wait.runner.systemRequests.value.isEmpty() && JSONObject(wait.saved(id).tools[0].result!!).getJSONObject("data")
                    .getString("assetId") == (applied as MediaApplyResult.Prepared).assetId)
        } finally { wait.close() }

        val cancelWait = Fixture(context, listOf(Reply(sse(stay(), call("photo", "requestPhotoSelection")))))
        try {
            val id = cancelWait.create()
            cancelWait.runner.send(id, "改完再选图", target, model)
            cancelWait.phase(id, AgentPhase.waiting_user)
            val request = cancelWait.runner.systemRequests.value.single()
            val reopened = cancelWait.reopened()
            check("A02-reopen-wait-display-only", reopened.systemRequests.value.single().restored &&
                reopened.state.value[id]?.phase == AgentPhase.waiting_user && cancelWait.requests.size == 1)
            cancelWait.runner.cancelRequest(request)
            check("A02-cancel-preserves-save-rejects-late-callback", cancelWait.visit().getInt("min") == 45 &&
                cancelWait.media.current(request.sessionId!!) == null && !cancelWait.runner.resume(request, model).accepted &&
                cancelWait.saved(id).runs.single().state == ConversationRunState.cancelled && cancelWait.requests.size == 1)
            // The second Runner is a process-recovery fixture only; it has launched no work.
        } finally { cancelWait.close() }

        val secure = Fixture(context, listOf(Reply(sse(call("config", "requestServiceConfiguration", "{\"provider\":\"AMapWeb\"}"))), Reply(text())))
        try {
            val id = secure.create()
            secure.runner.send(id, "打开安全配置", target, model)
            secure.phase(id, AgentPhase.waiting_user)
            val request = secure.runner.systemRequests.value.single()
            check("A02-config-needs-real-native-save", request.provider == Provider.AMapWeb && !secure.runner.resume(request, model).accepted)
            check(secure.credentials.writeCredential(Provider.AMapWeb, "a02-synthetic-map-key").accepted)
            secure.runner.resume(request, model)
            secure.phase(id, AgentPhase.completed)
            val data = JSONObject(secure.saved(id).tools.single().result!!).getJSONObject("data")
            check("A02-config-result-status-only", data.getBoolean("configured") && data.getString("provider") == "AMapWeb" &&
                !secure.conversations.store.file.readText().contains("a02-synthetic-map-key"))
        } finally { secure.close() }

        val savedWait = Fixture(context, listOf(Reply(sse(call("config", "requestServiceConfiguration", "{\"provider\":\"AMapWeb\"}"),
            call("after-recovery", "getDayAssessment"))), Reply("controlled provider error", 401)))
        val cut = File(savedWait.dir, "receipt-cut").apply { mkdirs() }
        val id = savedWait.create()
        lateinit var savedRequest: AgentSystemRequest
        lateinit var storedReceipt: String
        try {
            savedWait.runner.send(id, "保存系统结果后退出", target, model)
            savedWait.phase(id, AgentPhase.waiting_user)
            val request = savedWait.runner.systemRequests.value.single()
            savedRequest = request
            kotlin.check(savedWait.runner.claimSystemRequest(request).status == MutationStatus.applied)
            val afterClaim = savedWait.reopened()
            check("A02-claimed-before-result-stays-unknown", afterClaim.state.value[id]?.phase == AgentPhase.needs_verification &&
                afterClaim.systemRequests.value.isEmpty() && !afterClaim.continueSavedResult(id, request.runId, model).accepted && savedWait.requests.size == 1,
                obj("reopenedPhase" to afterClaim.state.value[id]?.phase?.name, "requestCount" to savedWait.requests.size))
            check(savedWait.credentials.writeCredential(Provider.AMapWeb, "a02-recovery-map-key").accepted)
            val captured = CompletableDeferred<String>()
            val observer = launch(Dispatchers.Unconfined) {
                savedWait.conversations.store.state.collect { archive ->
                    val tool = archive?.conversations?.firstOrNull { it.id == id }?.tools?.firstOrNull { it.call.id == request.toolCallId }
                    if (!captured.isCompleted && tool?.state == ConversationToolState.completed) {
                        savedWait.conversations.store.file.copyTo(File(cut, "conversations.json"))
                        captured.complete(requireNotNull(tool.result))
                    }
                }
            }
            try {
                kotlin.check(savedWait.runner.resume(request, model).accepted)
                storedReceipt = withTimeout(8000) { captured.await() }
            } finally { observer.cancelAndJoin() }
            savedWait.phase(id, AgentPhase.failed)
            val reopenedFailure = ConversationStore(savedWait.dir).state.value!!.conversations.single()
            check("A02-provider-failure-keeps-confirmed-receipt", savedWait.requests.size == 2 &&
                savedWait.runner.state.value.getValue(id).message.startsWith("provider_") &&
                reopenedFailure.runs.single().state == ConversationRunState.failed &&
                reopenedFailure.tools.first().let { it.state == ConversationToolState.completed && it.result == storedReceipt } &&
                reopenedFailure.cards.any { it.id == "${request.runId}:${request.toolCallId}" && it.dataJson == storedReceipt } &&
                savedWait.runner.systemRequests.value.isEmpty(),
                obj("runId" to request.runId, "failure" to savedWait.runner.state.value.getValue(id).message,
                    "receipt" to JSONObject(storedReceipt), "requestCount" to savedWait.requests.size))
        } finally { savedWait.close() }
        val replay = File(savedWait.dir, "receipt-replayed").apply { mkdirs() }
        val cutArchive = File(cut, "conversations.json")
        cutArchive.copyTo(File(replay, "conversations.json"))
        val recoveryCut = Fixture(context, listOf(Reply(text())), dir = savedWait.dir, conversationDirectory = replay)
        try {
            val restored = recoveryCut.runner
            check("A02-completed-wait-recovery-offers-explicit-continue", restored.state.value[id]?.canContinueSavedResult == true &&
                restored.systemRequests.value.isEmpty() && recoveryCut.requests.isEmpty() &&
                recoveryCut.saved(id).tools.single().result == storedReceipt,
                obj("runId" to savedRequest.runId, "reopenedPhase" to restored.state.value[id]?.phase?.name,
                    "requestCount" to recoveryCut.requests.size, "durableArchive" to cutArchive.absolutePath))
            if (restored.state.value[id]?.canContinueSavedResult == true) {
                kotlin.check(restored.continueSavedResult(id, savedRequest.runId, model).accepted)
                recoveryCut.phase(id, AgentPhase.completed)
                val received = objects(recoveryCut.requests.single().getJSONArray("messages")).filter { it.getString("role") == "tool" }
                val known = recoveryCut.saved(id).tools
                check("A02-explicit-recovery-uses-result-then-remaining-tools", known.size == 2 &&
                    known.all { it.state == ConversationToolState.completed } &&
                    received.map { it.getString("tool_call_id") to it.getString("content") } == known.map { it.call.id to it.result } &&
                    known.first().result == storedReceipt && recoveryCut.saved(id).runs.single().state == ConversationRunState.completed)
            } else check("A02-explicit-recovery-uses-result-then-remaining-tools", false)
        } finally { recoveryCut.close() }

        val cancelFailure = Fixture(context, emptyList())
        try {
            val id = cancelFailure.create()
            kotlin.check(cancelFailure.runner.runTool(id, "requestPhotoSelection", JSONObject(), target).accepted)
            cancelFailure.phase(id, AgentPhase.waiting_user)
            val request = cancelFailure.runner.systemRequests.value.single()
            kotlin.check(cancelFailure.runner.claimSystemRequest(request).status == MutationStatus.applied)
            val draftDir = File(cancelFailure.dir, "media-drafts/${request.sessionId}")
            Os.chmod(draftDir.path, 320) // 0500 makes deletion of this private fixture's draft file fail.
            try {
                val result = cancelFailure.runner.resume(request, "", AgentNativeResult.Cancelled)
                cancelFailure.phase(id, AgentPhase.failed)
                val tool = cancelFailure.saved(id).tools.single()
                check("A02-native-cancel-reports-real-cleanup-failure", result.status == MutationStatus.save_failed &&
                    result.message.isNotBlank() && tool.state == ConversationToolState.failed &&
                    JSONObject(requireNotNull(tool.result)).getString("code") == "save_failed" && draftDir.exists() &&
                    !cancelFailure.runner.resume(request, "").accepted && cancelFailure.requests.isEmpty(),
                    obj("status" to result.status.name, "toolState" to tool.state.name))
            } finally { Os.chmod(draftDir.path, 448) } // 0700 restores this fixture's access.
        } finally { cancelFailure.close() }

        val cancelling = Fixture(context, listOf(Reply("", hold = true), Reply("", hold = true)))
        try {
            val first = cancelling.create(); val second = cancelling.create()
            check("A02-model-id-required-before-begin", !cancelling.runner.send(first, "未配置模型", target, "").accepted && cancelling.saved(first).runs.isEmpty())
            cancelling.runner.send(first, "等待网络甲", target, model)
            cancelling.runner.send(second, "等待网络乙", target, model)
            withTimeout(8000) { while (cancelling.holding.size != 2) delay(5) }
            withTimeout(8000) { cancelling.runner.cancelAllAndJoin() }
            val before = cancelling.requests.size
            delay(30)
            check("A02-cancel-all-joins-two-http-runs", cancelling.calls.all { it.isCanceled() } &&
                listOf(first, second).all { cancelling.saved(it).runs.single().state == ConversationRunState.cancelled && cancelling.saved(it).tools.isEmpty() } &&
                cancelling.requests.size == before)
        } finally { cancelling.close() }

        val midStep = Fixture(context, listOf(Reply(sse(stay(), call("must-not-start", "listTrips")))))
        try {
            val id = midStep.create()
            val atStarted = CompletableDeferred<Unit>()
            val releaseStart = CountDownLatch(1)
            // Observe the real write-before-publish boundary synchronously: the tool step monitor is held,
            // but the shared WorkspaceAction has not begun. Cancellation must not wait for that monitor.
            val observer = launch(Dispatchers.Unconfined) {
                midStep.conversations.store.state.collect { archive ->
                    if (!atStarted.isCompleted && archive?.conversations?.firstOrNull { it.id == id }?.tools?.any {
                        it.state == ConversationToolState.started
                    } == true) {
                        atStarted.complete(Unit)
                        check(releaseStart.await(5, TimeUnit.SECONDS))
                    }
                }
            }
            midStep.runner.send(id, "工具开始登记时停止", target, model)
            withTimeout(8000) { atStarted.await() }
            val stopping = CompletableDeferred<Unit>()
            val cancelled = launch(Dispatchers.IO) { stopping.complete(Unit); midStep.runner.cancel(id) }
            stopping.await(); delay(30); releaseStart.countDown()
            withTimeout(8000) { cancelled.join() }
            observer.cancelAndJoin()
            check("A02-stop-during-start-record-blocks-unstarted-actions", midStep.visit().getInt("min") == 10 &&
                midStep.saved(id).tools.size == 1 && midStep.saved(id).tools.single().state == ConversationToolState.cancelled &&
                midStep.saved(id).runs.single().state == ConversationRunState.cancelled && midStep.requests.size == 1)
        } finally { midStep.close() }

        val recovery = Fixture(context, emptyList())
        try {
            val id = recovery.create()
            val run = recovery.conversations.beginRun(id, "真实写入后中断", target).entityId!!
            recovery.conversations.recordToolStart(id, run, stay())
            check(recovery.actions.updateEvent("trip", "day", "event", obj("visit" to obj("min" to 45, "max" to 60))).accepted)
            val restored = recovery.reopened()
            check("A02-write-before-result-gap-needs-verification", restored.state.value[id]?.phase == AgentPhase.needs_verification &&
                recovery.visit().getInt("min") == 45 && recovery.requests.isEmpty())
            val idle = recovery.create()
            recovery.conversations.beginRun(idle, "接收中关闭", target)
            check("A02-reopen-receiving-interrupted-no-network", recovery.reopened().state.value[idle]?.phase == AgentPhase.interrupted && recovery.requests.isEmpty())
        } finally { recovery.close() }

        val failures = Fixture(context, listOf(Reply("provider body must not leak", 401),
            Reply(sse(call("bad", "setCurrentEventStay", "{\"minMinutes\":90,\"maxMinutes\":20}"))),
            Reply(sse(stay()).substringBefore("data: [DONE]"))))
        try {
            val auth = failures.create(); failures.runner.send(auth, "供应商失败", target, model); failures.phase(auth, AgentPhase.failed)
            check("A02-provider-failure-no-business-success", failures.saved(auth).tools.isEmpty() &&
                failures.saved(auth).runs.single().state == ConversationRunState.failed && failures.visit().getInt("min") == 10)
            val params = failures.create(); failures.runner.send(params, "错误参数", target, model); failures.phase(params, AgentPhase.failed)
            check("A02-invalid-parameters-actual-failed-result", failures.saved(params).tools.single().state == ConversationToolState.failed && failures.visit().getInt("min") == 10)
            val truncated = failures.create(); failures.runner.send(truncated, "未结束响应", target, model); failures.phase(truncated, AgentPhase.failed)
            check("A02-incomplete-sse-never-executes-tool", failures.saved(truncated).tools.isEmpty() && failures.visit().getInt("min") == 10)
        } finally { failures.close() }

        val budget = Fixture(context, (1..9).map { Reply(sse(call("round-$it", "listTrips"))) })
        try {
            val id = budget.create(); budget.runner.send(id, "不停工具", target, model); budget.phase(id, AgentPhase.failed)
            check("A02-eight-round-limit-before-ninth-action", budget.saved(id).tools.size == 8 && budget.requests.size == 9 &&
                !budget.requests.last().has("tools") && budget.runner.state.value[id]!!.message.contains("tool_round_limit"))
        } finally { budget.close() }
        out
    }

    private fun pure(): JSONArray {
        val context = target
        val dangling = ConversationMessage("orphan", "old", ConversationRole.assistant, "", context, 0,
            toolCalls = listOf(call("unconfirmed", "setCurrentEventStay")))
        val current = ConversationMessage("new", "new", ConversationRole.user, "新消息", context, 1)
        val c = Conversation("c", "会话", 0, 0, runs = listOf(ConversationRun("old", ConversationRunState.interrupted, context),
            ConversationRun("new", ConversationRunState.receiving, context)), messages = listOf(dangling, current))
        val history = AgentRunner.history(c, "new", context)
        return JSONArray().put(obj("id" to "A02-history-excludes-interrupted-tool-pairs", "passed" to (history.length() == 2 &&
            history.getJSONObject(1).getString("content") == "新消息")))
    }

    @JvmStatic fun main(args: Array<String>) {
        val results = pure()
        println(results.toString())
        check((0 until results.length()).all { results.getJSONObject(it).getBoolean("passed") })
    }
}

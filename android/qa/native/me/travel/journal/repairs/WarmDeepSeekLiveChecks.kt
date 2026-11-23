package me.travel.journal.repairs

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.DeepSeekClient
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.json.JSONArray
import org.json.JSONObject

/** Explicit live phase only. The default protocol suite never enters this object. */
object WarmDeepSeekLiveChecks {
    private const val MODEL = "deepseek-flash"
    private const val TRIP = "v02-trip"
    private const val TOOL = "getTrip"
    private val target = ConversationContext(TRIP)
    private val terminal = setOf(AgentPhase.completed, AgentPhase.failed, AgentPhase.cancelled,
        AgentPhase.waiting_user, AgentPhase.needs_verification)

    @JvmStatic fun run(app: Context): JSONArray = runBlocking {
        val results = JSONArray()
        val input = File(app.cacheDir, "v02-live-input")
        val key = try { input.readText().trim() } catch (_: IOException) { "" }
        val removed = !input.exists() || input.delete()
        val root = File(app.cacheDir, "v02-live-${UUID.randomUUID()}").apply { mkdirs() }
        val credentials = CredentialStore(root)
        try {
            val ready = removed && key.isNotBlank() && credentials.writeCredential(Provider.DeepSeek, key).accepted
            if (ready) verify(app, root, credentials, results)
            else results.put(result("V02-live-credential-ingress", false, obj("inputRemoved" to removed)))
        } finally {
            results.put(result("V02-live-credential-cleared", credentials.clearCredential(Provider.DeepSeek).accepted &&
                credentials.states.value[Provider.DeepSeek] == CredentialState.NotConfigured && !input.exists()))
        }
        results
    }

    private suspend fun verify(app: Context, root: File, credentials: CredentialStore, results: JSONArray) {
        val title = "V02-${UUID.randomUUID()}"
        val trip = obj("id" to TRIP, "title" to title, "city" to "测试城", "locations" to JSONObject(),
            "days" to JSONArray().put(obj("id" to "v02-day", "title" to "第1天", "events" to JSONArray())),
            "unscheduled" to JSONArray())
        val initial = export(obj("trips" to JSONArray().put(trip), "activeTripId" to TRIP))
        val store = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { initial }
        val core = store.raw.value
        val assets = AssetStore(root)
        val presentation = PresentationStore(root, assets)
        val workspace = WorkspaceActions(store, presentation)
        val conversations = ConversationActions(ConversationStore(root), store)
        val assessment = DayPlanService(store)
        val profiles = ProfileStore(root, assets)
        val media = MediaActions(root, assets, workspace, presentation, profiles)
        val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = preferenceScope) { File(root, "preferences.preferences_pb") })
        val routes = DayRouteActions(store)
        val registry = ToolRegistry(workspace, presentation, conversations, DayPlanActions(store), assessment,
            ImportActions(workspace), ArtifactActions(app, store, presentation), media, ProfileActions(profiles),
            preferences, credentials, NavigationActions(store, preferences), routes,
            DayJourneyActions(store, routes, DayJourneyStore(root)))
        val transport = LiveTransport()
        val runner = AgentRunner(conversations, workspace, assessment, media, credentials,
            DeepSeekClient(credentials, transport.http), registry)
        try {
            val id = requireNotNull(conversations.create("V02 合成验证", target).entityId)
            fun saved() = requireNotNull(conversations.store.state.value).conversations.single { it.id == id }
            val prompt = "请调用一次 getTrip，参数 tripId=$TRIP。收到本机结果后只回复结果中的行程标题。不用其他工具。"
            val begin = runner.send(id, prompt, target, MODEL)
            val progress = withTimeoutOrNull(55_000) { runner.state.first { it[id]?.phase in terminal }[id] }
            val closed = saved()
            val call = closed.tools.singleOrNull()
            val toolMessage = closed.messages.singleOrNull { it.role == ConversationRole.tool }
            val local = call?.result?.let(::JSONObject)?.optJSONObject("data")?.let {
                it.optString("id") == TRIP && it.optString("title") == title
            } == true
            val output = closed.messages.lastOrNull()?.let { it.role == ConversationRole.assistant &&
                it.toolCalls.isEmpty() && title in it.text } == true
            val trace = transport.rounds.toList()
            val closedLoop = begin.accepted && progress?.phase == AgentPhase.completed &&
                closed.runs.singleOrNull()?.state == ConversationRunState.completed && trace.size == 2 &&
                trace.all { it.status == 200 && it.model.isNotBlank() } &&
                closed.messages.flatMap { it.toolCalls }.singleOrNull() == call?.call &&
                call?.call?.name == TOOL && call.state == ConversationToolState.completed && local &&
                toolMessage?.toolCallId == call.call.id && toolMessage.text == call.result &&
                trace[1].toolId == call.call.id && trace[1].toolContent == call.result && output && core == store.raw.value
            results.put(result("V02-live-tool-roundtrip", closedLoop, obj("requestModel" to MODEL,
                "rounds" to transport.receipts(), "phase" to progress?.phase?.name,
                "failureCategory" to progress?.message?.substringBefore(':')?.takeIf { it.startsWith("provider_") || it == "protocol" },
                "tool" to call?.call?.name, "localResultMatched" to local, "finalTitleMatched" to output)))
            if (!closedLoop) return

            // Keep the completed result in this conversation and end the next real receiving run mid-stream.
            transport.armCancellation()
            val stopRun = runner.send(id, "请再读取一次 $TRIP 的行程标题，先调用 getTrip。", target, MODEL)
            val receiving = withTimeoutOrNull(30_000) { transport.receiving.await(); true } == true
            val phaseAtStop = runner.state.value[id]?.phase
            val callOpenAtStop = receiving && transport.rounds.lastOrNull()?.call?.isCanceled() == false &&
                transport.responseClosed.count == 1L
            val stopping = runner.cancel(id)
            transport.release.countDown()
            val bodyClosed = receiving && withContext(Dispatchers.IO) { transport.responseClosed.await(3, TimeUnit.SECONDS) }
            val after = saved()
            val reopened = requireNotNull(ConversationStore(root).state.value).conversations.single { it.id == id }
            val cancelled = stopRun.accepted && callOpenAtStop && phaseAtStop == AgentPhase.receiving && stopping.accepted && bodyClosed &&
                transport.rounds.size == 3 && transport.rounds.last().call.isCanceled() &&
                after.runs.last().state == ConversationRunState.cancelled && after.tools == closed.tools &&
                reopened.tools == closed.tools && after.messages.none { it.runId == stopRun.entityId && it.role != ConversationRole.user } &&
                runner.systemRequests.value.isEmpty() && core == store.raw.value
            results.put(result("V02-live-cancel-receiving", cancelled, obj("rounds" to transport.receipts(),
                "firstProviderFrameDelivered" to receiving, "phaseAtStop" to phaseAtStop?.name,
                "callOpenAtStop" to callOpenAtStop, "responseBodyClosed" to bodyClosed,
                "callCancelled" to (transport.rounds.lastOrNull()?.call?.isCanceled() == true && callOpenAtStop),
                "runState" to after.runs.last().state.name, "afterToolCount" to after.tools.size,
                "savedResultReopened" to (reopened.tools == closed.tools))))
        } finally {
            transport.release.countDown()
            runner.cancelAllAndJoin()
            transport.http.dispatcher.cancelAll()
            transport.http.connectionPool.evictAll()
            preferenceScope.cancel()
        }
    }

    private fun result(id: String, passed: Boolean, actual: JSONObject = JSONObject()) =
        obj("id" to id, "passed" to passed, "actual" to actual)

    private class Round(val call: Call, val toolId: String?, val toolContent: String?) {
        val sent = AtomicBoolean()
        @Volatile var status = 0
        @Volatile var model = ""
    }

    private class LiveTransport {
        private val requests = AtomicInteger()
        @Volatile private var limit = 2
        val rounds = CopyOnWriteArrayList<Round>()
        val receiving = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val responseClosed = CountDownLatch(1)
        fun armCancellation() { limit = 3 }

        val http = OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS).callTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).addInterceptor { chain ->
                val number = requests.incrementAndGet()
                if (number > limit) throw IOException("V02 request budget reached")
                val request = chain.request()
                val payload = JSONObject(Buffer().apply { requireNotNull(request.body).writeTo(this) }.readUtf8())
                val message = objects(payload.getJSONArray("messages")).last()
                val round = Round(chain.call(), message.optString("tool_call_id").ifBlank { null },
                    message.optString("content").takeIf { message.optString("role") == "tool" })
                rounds.add(round)
                val readTool = objects(payload.getJSONArray("tools")).single { it.getJSONObject("function").getString("name") == TOOL }
                // Constrain the live QA budget and advertise only the actual read-only registry definition.
                payload.put("tools", JSONArray().put(readTool)).put("max_tokens", 512)
                if (number == 2) payload.put("tool_choice", "none")
                val response = chain.proceed(request.newBuilder().tag(Round::class.java, round).post(payload.toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())).build())
                round.status = response.code
                if (!response.isSuccessful) response else observe(response, round, number == 3)
            }.addNetworkInterceptor { chain ->
                val round = requireNotNull(chain.request().tag(Round::class.java))
                if (!round.sent.compareAndSet(false, true)) throw IOException("V02 repeated network exchange blocked")
                chain.proceed(chain.request())
            }.build()

        fun receipts() = JSONArray(rounds.map { obj("sent" to it.sent.get(), "http" to it.status, "responseModel" to it.model) })

        private fun observe(response: Response, round: Round, pause: Boolean): Response {
            val body = response.body ?: return response
            try {
                val peek = body.source().peek()
                var firstFrameBytes = 0L
                while (true) {
                    val newline = peek.indexOf('\n'.code.toByte())
                    if (newline < 0) return response
                    firstFrameBytes += newline + 1
                    val line = peek.readUtf8(newline + 1).trimEnd('\r', '\n')
                    if (line.startsWith("data: {") || line.startsWith("data:{"))
                        round.model = JSONObject(line.substringAfter(':').trimStart()).optString("model", round.model)
                    if (line.isEmpty() && round.model.isNotBlank()) break
                }
                if (!pause) return response
                val source = object : ForwardingSource(body.source()) {
                    private var remaining = firstFrameBytes
                    override fun read(sink: Buffer, byteCount: Long): Long {
                        if (remaining == 0L) {
                            receiving.complete(Unit)
                            release.await(30, TimeUnit.SECONDS)
                            throw IOException("V02 live stop observation ended")
                        }
                        val count = super.read(sink, minOf(byteCount, remaining))
                        if (count > 0) remaining -= count
                        return count
                    }

                    override fun close() {
                        try { super.close() } finally { responseClosed.countDown() }
                    }
                }.buffer()
                return response.newBuilder().body(object : ResponseBody() {
                    override fun contentLength() = body.contentLength()
                    override fun contentType() = body.contentType()
                    override fun source() = source
                }).build()
            } catch (e: IOException) {
                response.close()
                throw e
            } catch (_: org.json.JSONException) {
                // Let the production parser classify an invalid provider frame.
                return response
            }
        }
    }
}

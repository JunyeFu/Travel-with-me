package me.travel.journal.repairs

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.travel.journal.services.deepseek.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Synthetic protocol and loopback HTTP only. Never reads a user's provider credential. */
object WarmDeepSeekChecks {
    @JvmStatic fun run(): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(JSONObject().put("id", id).put("passed", passed)) }
        val stream = toolStream()
        val expected = read(stream)
        val bytes = stream.toByteArray(Charsets.UTF_8)
        val splits = (1 until bytes.size).all { boundary ->
            val events = mutableListOf<DeepSeekEvent>()
            DeepSeekSse.read(object : ByteArrayInputStream(bytes) {
                override fun read(b: ByteArray, off: Int, len: Int): Int =
                    super.read(b, off, minOf(len, if (pos < boundary) boundary - pos else len))
            }, events::add)
            events == expected
        }
        val bytewise = mutableListOf<DeepSeekEvent>()
        DeepSeekSse.read(object : ByteArrayInputStream(bytes) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, 1))
        }, bytewise::add)
        check("C03-utf8-every-boundary", splits && bytewise == expected)
        val done = expected.last() as DeepSeekEvent.Completed
        check("C03-interleaved-tool-ids", done.assistant.content == "北京欢迎你" &&
            done.assistant.toolCalls == listOf(DeepSeekToolCall("call-a", "listTrips", "{\"city\":\"北京\"}"),
                DeepSeekToolCall("call-b", "getDayAssessment", "{\"dayId\":\"第二天\"}")))
        val message = done.assistant.toMessage()
        check("C03-reasoning-history-only", message.getString("reasoning_content") == "协议内部字段" &&
            expected.filterIsInstance<DeepSeekEvent.TextDelta>().joinToString("") { it.text } == "北京欢迎你")
        val toolResult = done.assistant.toolCalls[1].resultMessage("{\"assessment\":\"incomplete\"}")
        val nextRequest = DeepSeekRequest("configured-model", JSONArray().put(message).put(toolResult), tools = JSONArray())
        check("C03-result-roundtrip-shape", toolResult.getString("role") == "tool" &&
            toolResult.getString("tool_call_id") == "call-b" && nextRequest.toJson().getJSONArray("messages")
                .getJSONObject(0).getJSONArray("tool_calls").getJSONObject(0).getString("id") == "call-a")
        check("C03-no-release-before-done", rejects(stream.substringBefore("data: [DONE]")))
        check("C03-no-finish-no-release", rejects(stream.replace(frame(JSONObject(), "tool_calls"), "")))
        check("C03-length-no-release", rejects(stream.replace("\"finish_reason\":\"tool_calls\"", "\"finish_reason\":\"length\"")))
        check("C03-missing-id-no-release", rejects(stream.replace("\"id\":\"call-b\",", "")))
        check("C03-duplicate-id-no-release", rejects(stream.replace("call-b", "call-a")))
        check("C03-incomplete-arguments-no-release", rejects(stream.replace("第二天\\\"}", "第二天")))
        check("C03-wrong-finish-no-release", rejects(stream.replace("\"finish_reason\":\"tool_calls\"", "\"finish_reason\":\"stop\"")))
        val streamError = read("data: {\"error\":{\"message\":\"synthetic-secret\"}}\n\n")
        check("C03-stream-error-no-release", (streamError.single() as DeepSeekEvent.Failed).kind == DeepSeekFailure.Provider &&
            !streamError.toString().contains("synthetic-secret"))
        val invalidUtf8 = mutableListOf<DeepSeekEvent>()
        val invalidRejected = try {
            DeepSeekSse.read(ByteArrayInputStream(byteArrayOf(0xc3.toByte(), 0x28)), invalidUtf8::add); false
        } catch (_: DeepSeekProtocolException) { true }
        check("C03-invalid-utf8", invalidRejected && invalidUtf8.isEmpty())
        val textOnly = frame(JSONObject().put("content", "中文正文")) + frame(JSONObject(), "stop") + "data: [DONE]\n\n"
        check("C03-text-only", (read(textOnly).last() as DeepSeekEvent.Completed).assistant.content == "中文正文")
        check("C03-sse-comments-multiline-crlf", read(": heartbeat\r\n\r\n" + textOnly
            .replace("{\"index\":0,", "{\"index\":0,\ndata: ").replace("\n", "\r\n")) == read(textOnly))

        val unusedServer = LocalResponse(ByteArray(0))
        unusedServer.close()
        check("C03-fixture-close-before-connect", unusedServer.acceptClosed.count == 0L)

        val http = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        try {
            LocalResponse(stream.toByteArray()).use { server ->
                val call = http.newCall(server.request())
                check("C03-loopback-http-sse", withTimeout(5000) { deepSeekEvents(call).toList() } == expected)
            }
            for ((status, kind) in listOf(401 to DeepSeekFailure.Authentication, 429 to DeepSeekFailure.Provider)) {
                LocalResponse("synthetic-secret".toByteArray(), status).use { server ->
                    val events = withTimeout(5000) { deepSeekEvents(http.newCall(server.request())).toList() }
                    val failure = events.single() as DeepSeekEvent.Failed
                    check("C03-http-$status-redacted", failure.kind == kind && failure.httpStatus == status &&
                        failure.provider == "DeepSeek" && !failure.toString().contains("synthetic-secret"))
                }
            }
            LocalResponse((frame(JSONObject().put("content", "已接收")) +
                frame(JSONObject().put("tool_calls", JSONArray().put(callPart(0, "call-wait", "listTrips", "{"))))).toByteArray(), hold = true).use { server ->
                val call = http.newCall(server.request())
                val events = mutableListOf<DeepSeekEvent>()
                val receiving = CompletableDeferred<Unit>()
                val job = launch {
                    deepSeekEvents(call).collect { event ->
                        events.add(event)
                        if (event is DeepSeekEvent.TextDelta) receiving.complete(Unit)
                    }
                }
                withTimeout(5000) { receiving.await() }
                job.cancelAndJoin()
                check("V02-cancel-closes-socket-no-tool", call.isCanceled() && server.closed.await(3, TimeUnit.SECONDS) &&
                    events.none { it is DeepSeekEvent.ToolCallReady || it is DeepSeekEvent.Completed || it is DeepSeekEvent.Failed })
            }
            LocalResponse(frame(JSONObject().put("content", "半条响应")).toByteArray()).use { server ->
                val events = withTimeout(5000) { deepSeekEvents(http.newCall(server.request())).toList() }
                check("C03-http-truncation", events.last() is DeepSeekEvent.Failed &&
                    (events.last() as DeepSeekEvent.Failed).kind == DeepSeekFailure.Protocol && events.none { it is DeepSeekEvent.ToolCallReady })
            }
            val bufferedText = (1..65).joinToString("") { frame(JSONObject().put("content", "片段$it")) }
            LocalResponse(bufferedText.toByteArray()).use { server ->
                val events = mutableListOf<DeepSeekEvent>()
                withTimeout(5000) {
                    deepSeekEvents(http.newCall(server.request())).collect {
                        if (events.isEmpty()) delay(250) // Hold the consumer while all 64 buffered deltas arrive.
                        events.add(it)
                    }
                }
                check("C03-slow-consumer-keeps-terminal-failure", events.filterIsInstance<DeepSeekEvent.TextDelta>().size == 65 &&
                    (events.last() as? DeepSeekEvent.Failed)?.kind == DeepSeekFailure.Protocol)
            }
            val refusedPort = ServerSocket(0, 1, InetAddress.getByName("localhost")).use { it.localPort }
            val offline = withTimeout(5000) {
                deepSeekEvents(http.newCall(Request.Builder().url("http://localhost:$refusedPort/").build())).toList()
            }
            check("C03-http-network-failure", (offline.single() as DeepSeekEvent.Failed).kind == DeepSeekFailure.Network)
        } finally {
            http.connectionPool.evictAll()
            http.dispatcher.executorService.shutdown()
        }
        results
    }

    @JvmStatic fun main(args: Array<String>) {
        val results = run()
        println(results.toString())
        kotlin.check((0 until results.length()).all { results.getJSONObject(it).getBoolean("passed") })
    }

    private fun read(sse: String): List<DeepSeekEvent> = mutableListOf<DeepSeekEvent>().also {
        DeepSeekSse.read(sse.byteInputStream(), it::add)
    }

    private fun rejects(sse: String): Boolean {
        val events = mutableListOf<DeepSeekEvent>()
        val rejected = try { DeepSeekSse.read(sse.byteInputStream(), events::add); false }
            catch (_: DeepSeekProtocolException) { true }
        return rejected && events.none { it is DeepSeekEvent.ToolCallReady || it is DeepSeekEvent.Completed }
    }

    private fun frame(delta: JSONObject, finish: String? = null): String = "data: " + JSONObject()
        .put("model", "fixture-model").put("choices", JSONArray().put(JSONObject().put("index", 0)
            .put("delta", delta).put("finish_reason", finish ?: JSONObject.NULL))) + "\n\n"

    private fun callPart(index: Int, id: String, name: String, arguments: String): JSONObject = JSONObject()
        .put("index", index).put("id", id).put("type", "function")
        .put("function", JSONObject().put("name", name).put("arguments", arguments))

    private fun toolStream(): String = frame(JSONObject().put("reasoning_content", "协议内部字段")) +
        frame(JSONObject().put("content", "北京")) +
        frame(JSONObject().put("tool_calls", JSONArray()
            .put(callPart(1, "call-b", "getDayAssessment", "{\"dayId\":"))
            .put(callPart(0, "call-a", "listTrips", "{\"city\":\"北")))) +
        frame(JSONObject().put("content", "欢迎你").put("tool_calls", JSONArray()
            .put(JSONObject().put("index", 0).put("function", JSONObject().put("arguments", "京\"}")))
            .put(JSONObject().put("index", 1).put("function", JSONObject().put("arguments", "\"第二天\"}"))))) +
        frame(JSONObject(), "tool_calls") + "data: [DONE]\n\n"

    private class LocalResponse(val body: ByteArray, val status: Int = 200, val hold: Boolean = false) : Closeable {
        private val server = ServerSocket(0, 1, InetAddress.getByName("localhost"))
        val closed = CountDownLatch(1)
        val acceptClosed = CountDownLatch(1)
        private val worker = thread(isDaemon = true, name = "deepseek-qa-loopback") {
            val accepted = try { server.accept() } catch (e: SocketException) {
                if (!server.isClosed) throw e
                acceptClosed.countDown()
                return@thread
            }
            accepted.use { socket ->
                socket.soTimeout = 5000
                val input = socket.getInputStream().bufferedReader()
                var size = 0
                while (true) {
                    val line = input.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Content-Length:", true)) size = line.substringAfter(':').trim().toInt()
                }
                repeat(size) { input.read() }
                val output = socket.getOutputStream()
                val headers = "HTTP/1.1 $status QA\r\nContent-Type: text/event-stream\r\n" +
                    (if (hold) "Connection: close\r\n" else "Content-Length: ${body.size}\r\n") + "\r\n"
                output.write(headers.toByteArray(Charsets.US_ASCII)); output.write(body); output.flush()
                if (hold && input.read() == -1) closed.countDown()
            }
        }

        fun request(): Request = Request.Builder().url("http://localhost:${server.localPort}/chat/completions")
            .header("Authorization", "Bearer synthetic-secret").post("{}".toRequestBody()).build()

        override fun close() { server.close(); worker.join(5500) }
    }
}

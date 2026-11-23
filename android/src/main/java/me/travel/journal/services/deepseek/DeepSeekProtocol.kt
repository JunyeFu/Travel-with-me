package me.travel.journal.services.deepseek

import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.CodingErrorAction
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

data class DeepSeekRequest(
    val model: String,
    val messages: JSONArray,
    val tools: JSONArray? = null,
    val thinking: Boolean? = null,
    val jsonOutput: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("model", model).put("messages", messages).put("stream", true).apply {
        tools?.let { put("tools", it) }
        thinking?.let { put("thinking", JSONObject().put("type", if (it) "enabled" else "disabled")) }
        if (jsonOutput) put("response_format", JSONObject().put("type", "json_object"))
    }
}

data class DeepSeekToolCall(val id: String, val name: String, val arguments: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("type", "function")
        .put("function", JSONObject().put("name", name).put("arguments", arguments))

    fun resultMessage(content: String): JSONObject = JSONObject().put("role", "tool")
        .put("tool_call_id", id).put("content", content)
}

/** reasoningContent is protocol history, never a product card or text delta. */
data class DeepSeekAssistant(val content: String, val reasoningContent: String, val toolCalls: List<DeepSeekToolCall>) {
    fun toMessage(): JSONObject = JSONObject().put("role", "assistant").put("content", content).apply {
        if (reasoningContent.isNotEmpty()) put("reasoning_content", reasoningContent)
        if (toolCalls.isNotEmpty()) put("tool_calls", JSONArray().apply { toolCalls.forEach { put(it.toJson()) } })
    }
}

enum class DeepSeekFailure { Configuration, Authentication, Network, Provider, Protocol }

sealed interface DeepSeekEvent {
    data object NotConfigured : DeepSeekEvent
    data class TextDelta(val text: String) : DeepSeekEvent
    data class ToolCallReady(val call: DeepSeekToolCall) : DeepSeekEvent
    data class Completed(val assistant: DeepSeekAssistant, val model: String) : DeepSeekEvent
    data class Failed(val kind: DeepSeekFailure, val reason: String, val httpStatus: Int? = null) : DeepSeekEvent {
        val provider: String get() = "DeepSeek"
    }
}

internal class DeepSeekProtocolException(message: String) : IOException(message)

/** One completion only; no business execution. Holds all calls until finish + [DONE]. */
internal object DeepSeekSse {
    fun read(input: InputStream, emit: (DeepSeekEvent) -> Unit) {
        val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val reader = InputStreamReader(input, decoder).buffered()
        val text = StringBuilder()
        val reasoning = StringBuilder()
        val calls = sortedMapOf<Int, PartialCall>()
        var model = ""
        var finish: String? = null
        val data = mutableListOf<String>()

        fun consume(payload: String): Boolean {
            if (payload == "[DONE]") {
                if (finish == null) fail("响应缺少正常结束信号")
                if (finish != "stop" && finish != "tool_calls") fail("响应非正常结束")
                if ((finish == "tool_calls") != calls.isNotEmpty()) fail("工具调用与结束信号不一致")
                val complete = calls.values.map { it.complete() }
                if (complete.map { it.id }.distinct().size != complete.size) fail("工具调用ID重复")
                complete.forEach { emit(DeepSeekEvent.ToolCallReady(it)) }
                emit(DeepSeekEvent.Completed(DeepSeekAssistant(text.toString(), reasoning.toString(), complete), model))
                return true
            }
            val chunk = JSONObject(payload)
            if (chunk.has("error")) {
                emit(DeepSeekEvent.Failed(DeepSeekFailure.Provider, "DeepSeek在流内返回供应商错误"))
                return true
            }
            if (chunk.has("model")) model = chunk.getString("model")
            val choices = chunk.getJSONArray("choices")
            if (choices.length() == 0) return false
            if (choices.length() != 1) fail("响应包含未请求的多个候选")
            val choice = choices.getJSONObject(0)
            if (choice.getInt("index") != 0) fail("响应候选索引不匹配")
            if (finish != null) fail("结束信号后仍有候选数据")
            val delta = choice.getJSONObject("delta")
            if (!delta.isNull("reasoning_content")) reasoning.append(delta.getString("reasoning_content"))
            if (!delta.isNull("content")) {
                val part = delta.getString("content")
                text.append(part)
                if (part.isNotEmpty()) emit(DeepSeekEvent.TextDelta(part))
            }
            delta.optJSONArray("tool_calls")?.let { fragments ->
                for (i in 0 until fragments.length()) {
                    val fragment = fragments.getJSONObject(i)
                    val index = fragment.getInt("index")
                    if (index < 0) fail("工具调用索引无效")
                    calls.getOrPut(index) { PartialCall() }.append(fragment)
                }
            }
            if (!choice.isNull("finish_reason")) {
                finish = choice.getString("finish_reason")
                if (finish != "stop" && finish != "tool_calls") fail("响应非正常结束")
            }
            return false
        }

        try {
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) {
                    if (data.isNotEmpty()) {
                        val payload = data.joinToString("\n")
                        data.clear()
                        if (consume(payload)) return
                    }
                } else if (line == "data") data.add("")
                else if (line.startsWith("data:")) data.add(line.substring(5).removePrefix(" "))
            }
            fail("响应中断，未收到完整结束帧")
        } catch (_: JSONException) {
            fail("响应JSON或工具参数不完整")
        } catch (_: java.nio.charset.CharacterCodingException) {
            fail("响应UTF-8编码无效")
        }
    }

    private class PartialCall {
        var id: String? = null
        var type: String? = null
        val name = StringBuilder()
        val arguments = StringBuilder()

        fun append(fragment: JSONObject) {
            if (!fragment.isNull("id")) {
                val next = fragment.getString("id")
                if (id != null && id != next) fail("工具调用ID发生变化")
                id = next
            }
            if (!fragment.isNull("type")) type = fragment.getString("type")
            fragment.optJSONObject("function")?.let {
                if (!it.isNull("name")) name.append(it.getString("name"))
                if (!it.isNull("arguments")) arguments.append(it.getString("arguments"))
            }
        }

        fun complete(): DeepSeekToolCall {
            val callId = id?.takeIf { it.isNotBlank() } ?: fail("工具调用缺少ID")
            if (type != "function" || name.isBlank()) fail("工具调用缺少函数信息")
            val raw = arguments.toString()
            val json = JSONTokener(raw)
            if (json.nextValue() !is JSONObject || json.nextClean() != '\u0000') fail("工具参数不是完整JSON对象")
            return DeepSeekToolCall(callId, name.toString(), raw)
        }
    }

    private fun fail(reason: String): Nothing = throw DeepSeekProtocolException(reason)
}

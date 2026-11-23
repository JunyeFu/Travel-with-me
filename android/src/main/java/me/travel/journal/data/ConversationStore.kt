package me.travel.journal.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.services.deepseek.DeepSeekToolCall
import me.travel.journal.writeAtomic
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

data class ConversationContext(val tripId: String?, val dayId: String? = null, val eventId: String? = null) {
    init { require(tripId != null || (dayId == null && eventId == null)) { "全局目标不能包含日期或活动" } }
    val isGlobal: Boolean get() = tripId == null
    companion object { val Global = ConversationContext(null) }
}
enum class ConversationRole { user, assistant, tool }
enum class ConversationRunState { receiving, executing_tool, waiting_user, completed, cancelled, failed, interrupted, needs_verification }
enum class ConversationToolState { started, waiting_user, completed, cancelled, failed, needs_verification }

data class ConversationMessage(
    val id: String, val runId: String, val role: ConversationRole, val text: String,
    val context: ConversationContext, val createdAt: Long,
    val reasoningContent: String? = null, val toolCalls: List<DeepSeekToolCall> = emptyList(), val toolCallId: String? = null,
) {
    /** Protocol history only; reasoningContent is excluded from every product preview/search. */
    fun toProtocolMessage(): JSONObject = JSONObject().put("role", role.name).put("content", text).apply {
        reasoningContent?.let { put("reasoning_content", it) }
        if (toolCalls.isNotEmpty()) put("tool_calls", JSONArray().apply { toolCalls.forEach { put(it.toJson()) } })
        toolCallId?.let { put("tool_call_id", it) }
    }
}

data class ConversationCard(
    val id: String, val runId: String, val kind: String, val state: String,
    val context: ConversationContext, val text: String, val dataJson: String = "{}", val knownActions: List<String> = emptyList(),
)
data class ConversationRun(val id: String, val state: ConversationRunState, val context: ConversationContext)
data class ConversationTool(
    val runId: String, val call: DeepSeekToolCall, val context: ConversationContext,
    val state: ConversationToolState, val result: String? = null, val effectId: String? = null,
)
data class Conversation(
    val id: String, val name: String, val createdAt: Long, val updatedAt: Long, val pinned: Boolean = false,
    val target: ConversationContext? = null, val messages: List<ConversationMessage> = emptyList(),
    val cards: List<ConversationCard> = emptyList(), val runs: List<ConversationRun> = emptyList(),
    val tools: List<ConversationTool> = emptyList(),
) {
    val preview: String get() = messages.lastOrNull { it.role != ConversationRole.tool && it.text.isNotBlank() }?.text
        ?: cards.lastOrNull { it.text.isNotBlank() }?.text.orEmpty()
}
data class ConversationArchive(val currentId: String? = null, val conversations: List<Conversation> = emptyList())

/** Sole owner of private conversations.json; immutable published values, write-before-publish. */
class ConversationStore(directory: File) {
    val file = File(directory, "conversations.json")
    private val current = MutableStateFlow(read())
    val state = current.asStateFlow()

    @Synchronized internal fun update(change: (ConversationArchive) -> ConversationArchive?): MutationResult {
        val before = current.value ?: return MutationResult(MutationStatus.save_failed, "会话文件无法读取，原文件已保留")
        val next = change(before) ?: return MutationResult(MutationStatus.missing_entity, "会话或运行已不存在")
        if (next == before) return MutationResult(MutationStatus.unchanged)
        try { writeAtomic(file, encode(next).toString()) }
        catch (_: IOException) { return MutationResult(MutationStatus.save_failed, "会话保存失败，请重试") }
        current.value = next
        return MutationResult(MutationStatus.applied)
    }

    private fun read(): ConversationArchive? = try {
        if (file.exists() || File(file.path + ".bak").exists()) {
            val saved = AtomicFile(file).openRead().bufferedReader().use { decode(JSONObject(it.readText())) }
            // Display recovery only. No network, business executor or system effect is invoked here.
            saved.copy(conversations = saved.conversations.map { conversation -> conversation.copy(
                runs = conversation.runs.map { run -> run.copy(state = when {
                    conversation.tools.any { it.runId == run.id && it.state == ConversationToolState.started } -> ConversationRunState.needs_verification
                    run.state == ConversationRunState.receiving -> ConversationRunState.interrupted
                    run.state == ConversationRunState.executing_tool -> ConversationRunState.needs_verification
                    else -> run.state
                }) },
                tools = conversation.tools.map { tool -> if (tool.state == ConversationToolState.started)
                    tool.copy(state = ConversationToolState.needs_verification) else tool },
            ) })
        } else ConversationArchive()
    } catch (_: IOException) { null } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null }

    private fun encode(archive: ConversationArchive) = JSONObject().put("version", 2)
        .put("currentId", archive.currentId ?: JSONObject.NULL)
        .put("conversations", array(archive.conversations) { c -> JSONObject()
            .put("id", c.id).put("name", c.name).put("createdAt", c.createdAt).put("updatedAt", c.updatedAt).put("pinned", c.pinned)
            .put("target", c.target?.let(::contextJson) ?: JSONObject.NULL)
            .put("messages", array(c.messages) { m -> m.toProtocolMessage().put("id", m.id).put("runId", m.runId)
                .put("context", contextJson(m.context)).put("createdAt", m.createdAt) })
            .put("cards", array(c.cards) { card -> JSONObject().put("id", card.id).put("runId", card.runId)
                .put("kind", card.kind).put("state", card.state).put("context", contextJson(card.context)).put("text", card.text)
                .put("data", JSONObject(card.dataJson)).put("knownActions", JSONArray(card.knownActions)) })
            .put("runs", array(c.runs) { run -> JSONObject().put("id", run.id).put("state", run.state.name).put("context", contextJson(run.context)) })
            .put("tools", array(c.tools) { tool -> JSONObject().put("runId", tool.runId).put("call", tool.call.toJson())
                .put("context", contextJson(tool.context)).put("state", tool.state.name).put("result", tool.result ?: JSONObject.NULL)
                .put("effectId", tool.effectId ?: JSONObject.NULL) })
        })

    private fun decode(root: JSONObject): ConversationArchive {
        val version = root.getInt("version")
        require(version == 1 || version == 2)
        fun readContext(value: JSONObject): ConversationContext {
            val rawTripId = value.get("tripId")
            val tripId = if (version == 2 && rawTripId === JSONObject.NULL) null else {
                require(rawTripId is String && rawTripId.isNotBlank())
                rawTripId
            }
            return ConversationContext(tripId, optional(value, "dayId"), optional(value, "eventId"))
        }
        val conversations = list(root.getJSONArray("conversations")) { c ->
            val runs = list(c.getJSONArray("runs")) { run -> ConversationRun(id(run, "id"),
                ConversationRunState.valueOf(run.getString("state")), readContext(run.getJSONObject("context"))) }
            require(runs.map { it.id }.distinct().size == runs.size)
            val messages = list(c.getJSONArray("messages")) { m -> ConversationMessage(id(m, "id"), id(m, "runId"),
                ConversationRole.valueOf(m.getString("role")), m.getString("content"), readContext(m.getJSONObject("context")),
                m.getLong("createdAt"), optional(m, "reasoning_content"), m.optJSONArray("tool_calls")?.let { list(it, ::call) } ?: emptyList(),
                optional(m, "tool_call_id")) }
            val cards = list(c.getJSONArray("cards")) { card -> ConversationCard(id(card, "id"), id(card, "runId"), id(card, "kind"),
                id(card, "state"), readContext(card.getJSONObject("context")), card.getString("text"), card.getJSONObject("data").toString(),
                card.getJSONArray("knownActions").let { a -> (0 until a.length()).map { a.getString(it) } }) }
            val tools = list(c.getJSONArray("tools")) { tool -> ConversationTool(id(tool, "runId"), call(tool.getJSONObject("call")),
                readContext(tool.getJSONObject("context")), ConversationToolState.valueOf(tool.getString("state")), optional(tool, "result"), optional(tool, "effectId")) }
            require(messages.map { it.id }.distinct().size == messages.size && cards.map { it.id }.distinct().size == cards.size)
            require(tools.map { it.runId to it.call.id }.distinct().size == tools.size)
            messages.forEach { m -> require(runs.any { it.id == m.runId && it.context == m.context }); validateMessage(m) }
            cards.forEach { card -> require(runs.any { it.id == card.runId && it.context == card.context }); safeObject(card.dataJson) }
            tools.forEach { tool -> require(runs.any { it.id == tool.runId && it.context == tool.context }); safeObject(tool.call.arguments) }
            Conversation(id(c, "id"), id(c, "name"), c.getLong("createdAt"), c.getLong("updatedAt"), c.getBoolean("pinned"),
                c.optJSONObject("target")?.let(::readContext), messages, cards, runs, tools)
        }
        require(conversations.map { it.id }.distinct().size == conversations.size)
        val currentId = optional(root, "currentId")
        require(currentId == null || conversations.any { it.id == currentId })
        return ConversationArchive(currentId, conversations)
    }

    private fun contextJson(c: ConversationContext) = JSONObject().put("tripId", c.tripId ?: JSONObject.NULL)
        .put("dayId", c.dayId ?: JSONObject.NULL).put("eventId", c.eventId ?: JSONObject.NULL)
    private fun call(o: JSONObject): DeepSeekToolCall {
        require(o.getString("type") == "function")
        val f = o.getJSONObject("function")
        return DeepSeekToolCall(id(o, "id"), id(f, "name"), f.getString("arguments"))
    }
    private fun id(o: JSONObject, key: String) = o.getString(key).also { require(it.isNotBlank()) }
    private fun optional(o: JSONObject, key: String): String? = if (o.isNull(key)) null else o.getString(key)
    private fun <T> array(values: List<T>, json: (T) -> JSONObject) = JSONArray().apply { values.forEach { put(json(it)) } }
    private fun <T> list(values: JSONArray, parse: (JSONObject) -> T) = (0 until values.length()).map { parse(values.getJSONObject(it)) }
}

internal fun validateMessage(message: ConversationMessage) {
    require(message.id.isNotBlank() && message.runId.isNotBlank())
    require(message.role == ConversationRole.assistant || (message.reasoningContent == null && message.toolCalls.isEmpty()))
    require((message.role == ConversationRole.tool) == (message.toolCallId != null))
    require(message.toolCalls.map { it.id }.distinct().size == message.toolCalls.size)
    message.toolCalls.forEach { require(it.id.isNotBlank() && it.name.isNotBlank()); safeObject(it.arguments) }
}

/** Credentials are not business payload fields. Free user text is never used as a credential form. */
internal fun safeObject(raw: String): JSONObject {
    val parser = JSONTokener(raw)
    val value = parser.nextValue()
    require(value is JSONObject && parser.nextClean() == '\u0000')
    rejectCredentialFields(value)
    return value
}
private fun rejectCredentialFields(value: Any?) {
    when (value) {
        is JSONObject -> value.keys().forEach { key ->
            require(key.lowercase() !in setOf("apikey", "api_key", "authorization", "credentials", "secret", "access_token"))
            rejectCredentialFields(value.opt(key))
        }
        is JSONArray -> (0 until value.length()).forEach { rejectCredentialFields(value.opt(it)) }
    }
}

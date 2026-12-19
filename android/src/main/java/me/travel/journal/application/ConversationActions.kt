package me.travel.journal.application

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import me.travel.journal.data.*
import me.travel.journal.platform.ArtifactSystemStatus
import me.travel.journal.services.deepseek.DeepSeekToolCall
import org.json.JSONException
import org.json.JSONObject

enum class ConversationTargetState { ready, not_selected, missing }
data class ConversationGroup(val label: String, val conversations: List<Conversation>)

class ConversationActions(val store: ConversationStore, private val workspace: WorkspaceStore) {
    fun create(name: String = "新会话", target: ConversationContext? = null): MutationResult =
        create(name, target, null, emptyList())

    internal fun createFromLibrary(name: String, target: ConversationContext, source: JSONObject, draftActions: List<String>): MutationResult =
        create(name, target, source, draftActions)

    private fun create(name: String, target: ConversationContext?, source: JSONObject?, draftActions: List<String>): MutationResult {
        if (name.isBlank()) return invalid("请填写会话名称")
        return workspace.withSnapshot { current ->
            if (target != null && !validTarget(current, target)) return@withSnapshot invalid("请选择有效的行程和日期")
            val now = System.currentTimeMillis()
            val conversation = Conversation(UUID.randomUUID().toString(), name, now, now, target = target)
            val initialized = if (source == null) conversation else {
                val context = requireNotNull(target)
                val runId = UUID.randomUUID().toString()
                val call = DeepSeekToolCall(UUID.randomUUID().toString(), "importLibraryDraft", "{}")
                val result = JSONObject().put("status", "prepared").put("data", source).toString()
                val draft = source.optJSONObject("draft")
                conversation.copy(
                    runs = listOf(ConversationRun(runId, ConversationRunState.completed, context)),
                    tools = listOf(ConversationTool(runId, call, context, ConversationToolState.completed, result)),
                    cards = if (draft == null) emptyList() else listOf(ConversationCard("$runId:${call.id}", runId,
                        "trip_draft", "completed", context, draft.getString("title"), result, draftActions)),
                )
            }
            store.update { it.copy(currentId = conversation.id, conversations = it.conversations + initialized) }
                .let { if (it.accepted) it.copy(entityId = conversation.id) else it }
        }
    }

    fun select(conversationId: String): MutationResult = store.update { archive ->
        if (archive.conversations.none { it.id == conversationId }) null else archive.copy(currentId = conversationId)
    }

    fun rename(conversationId: String, name: String): MutationResult {
        if (name.isBlank()) return invalid("请填写会话名称")
        return edit(conversationId) { it.copy(name = name) }
    }

    fun pin(conversationId: String, pinned: Boolean): MutationResult = edit(conversationId) { it.copy(pinned = pinned) }

    fun delete(conversationId: String, confirmed: Boolean): MutationResult {
        if (!confirmed) return MutationResult(MutationStatus.unchanged)
        return store.update { archive ->
            if (archive.conversations.none { it.id == conversationId }) null else archive.copy(
                currentId = archive.currentId.takeUnless { it == conversationId },
                conversations = archive.conversations.filterNot { it.id == conversationId },
            )
        }
    }

    fun selectTarget(conversationId: String, target: ConversationContext): MutationResult = workspace.withSnapshot { current ->
        if (!validTarget(current, target)) invalid("请选择有效的行程和日期")
        else edit(conversationId) { it.copy(target = target) }
    }

    fun targetState(target: ConversationContext?): ConversationTargetState = when {
        target == null -> ConversationTargetState.not_selected
        workspace.withSnapshot { validTarget(it, target) } -> ConversationTargetState.ready
        else -> ConversationTargetState.missing
    }

    /** Records a request only. The caller supplies the exact target shown to the user. */
    fun beginRun(conversationId: String, text: String, target: ConversationContext): MutationResult = workspace.withSnapshot { current ->
        if (!validTarget(current, target)) return@withSnapshot invalid("目标已不存在，请重新选择")
        if (text.isBlank()) return@withSnapshot invalid("请输入消息")
        val runId = UUID.randomUUID().toString()
        edit(conversationId) { c ->
            require(c.target == target) { "工作目标已变化，请确认后重新发送" }
            require(c.runs.none { it.state in activeStates }) { "当前会话已有进行中的请求" }
            c.copy(runs = c.runs + ConversationRun(runId, ConversationRunState.receiving, target),
                messages = c.messages + ConversationMessage(UUID.randomUUID().toString(), runId, ConversationRole.user, text, target, System.currentTimeMillis()))
        }.let { if (it.accepted) it.copy(entityId = runId) else it }
    }

    fun appendMessage(conversationId: String, message: ConversationMessage): MutationResult = input {
        validateMessage(message)
        edit(conversationId) { c ->
            val run = activeRun(c, message.runId)
            require(message.context == run.context) { "消息目标与所属请求不一致" }
            require(c.messages.none { it.id == message.id }) { "消息ID已存在" }
            if (message.role == ConversationRole.tool) require(c.tools.any {
                it.runId == message.runId && it.call.id == message.toolCallId && it.result == message.text && it.state != ConversationToolState.started
            }) { "工具消息必须来自已保存的实际结果" }
            c.copy(messages = c.messages + message.copy(toolCalls = message.toolCalls.toList()))
        }
    }

    fun saveCard(conversationId: String, card: ConversationCard): MutationResult = input {
        require(card.id.isNotBlank() && card.kind.isNotBlank() && card.state.isNotBlank())
        safeObject(card.dataJson)
        edit(conversationId) { c ->
            require(activeRun(c, card.runId).context == card.context) { "卡片目标与所属请求不一致" }
            val prior = c.cards.firstOrNull { it.id == card.id }
            require(prior == null || (prior.runId == card.runId && prior.context == card.context)) { "卡片不能改写所属请求或目标" }
            c.copy(cards = c.cards.filterNot { it.id == card.id } + card.copy(knownActions = card.knownActions.toList()))
        }
    }

    fun recordArtifactSave(conversationId: String, cardId: String, runId: String, artifactId: String,
        destination: ArtifactSystemStatus): MutationResult = input {
        require(destination == ArtifactSystemStatus.savedToAlbum || destination == ArtifactSystemStatus.savedToFile)
        edit(conversationId) { c ->
            val card = requireNotNull(c.cards.firstOrNull { it.id == cardId && it.runId == runId })
            val receipt = JSONObject(card.dataJson)
            val data = receipt.getJSONObject("data")
            require(data.getJSONObject("artifact").getString("localId") == artifactId)
            if (data.optString("savedDestination") == destination.name) c
            else {
                data.put("savedDestination", destination.name)
                c.copy(cards = c.cards.map { if (it.id == cardId) card.copy(dataJson = receipt.toString()) else it })
            }
        }
    }

    /** Only an applied result authorizes a later executor to start. unchanged means do not replay. */
    fun recordToolStart(conversationId: String, runId: String, call: DeepSeekToolCall, effectId: String? = null): MutationResult = input {
        require(call.id.isNotBlank() && call.name.isNotBlank()); safeObject(call.arguments)
        edit(conversationId) { c ->
            val run = activeRun(c, runId)
            if (c.tools.any { it.runId == runId && it.call.id == call.id }) c else c.copy(
                runs = c.runs.map { if (it.id == runId) it.copy(state = ConversationRunState.executing_tool) else it },
                tools = c.tools + ConversationTool(runId, call, run.context, ConversationToolState.started, effectId = effectId),
            )
        }
    }

    /** Only applied grants a waiting callback permission to perform its local side effect. */
    fun claimWaitingTool(conversationId: String, runId: String, callId: String, effectId: String): MutationResult = edit(conversationId) { c ->
        val run = activeRun(c, runId)
        val tool = c.tools.firstOrNull { it.runId == runId && it.call.id == callId }
        require(tool != null && effectId.isNotBlank() && tool.effectId == effectId) { "等待操作已不存在或归属不一致" }
        if (tool.state == ConversationToolState.completed) c else {
            require(run.state == ConversationRunState.waiting_user && tool.state == ConversationToolState.waiting_user) {
                "该操作已不再等待，不能重复执行"
            }
            c.copy(
                runs = c.runs.map { if (it.id == runId) it.copy(state = ConversationRunState.executing_tool) else it },
                tools = c.tools.map { if (it.runId == runId && it.call.id == callId)
                    it.copy(state = ConversationToolState.started, result = null) else it },
            )
        }
    }

    /** Records an actual result, never executes a tool or opens a system page. */
    fun recordToolResult(conversationId: String, runId: String, callId: String,
        state: ConversationToolState, result: String): MutationResult = edit(conversationId) { c ->
        activeRun(c, runId)
        require(state in setOf(ConversationToolState.completed, ConversationToolState.waiting_user, ConversationToolState.failed, ConversationToolState.cancelled))
        val tool = c.tools.firstOrNull { it.runId == runId && it.call.id == callId }
        require(tool != null) { "工具尚未记录开始状态" }
        if (tool.state == ConversationToolState.completed) c else c.copy(tools = c.tools.map {
            if (it.runId == runId && it.call.id == callId) it.copy(state = state, result = result) else it
        })
    }

    /** Settles the receipt of a launched native handoff without resuming its cancelled run. */
    fun recordHandoffReceipt(conversationId: String, runId: String, callId: String, effectId: String,
        expectedLaunchJson: String, resultJson: String, cardText: String): MutationResult = edit(conversationId) { c ->
        val run = c.runs.firstOrNull { it.id == runId && it.state == ConversationRunState.cancelled }
        require(run != null && effectId.isNotBlank()) { "原生回执的请求已不存在或状态不符" }
        val tool = c.tools.firstOrNull { it.runId == runId && it.call.id == callId }
        val card = c.cards.firstOrNull { it.id == "$runId:$callId" }
        val message = c.messages.singleOrNull { it.runId == runId && it.role == ConversationRole.tool && it.toolCallId == callId }
        require(tool != null && tool.effectId == effectId && tool.context == run.context &&
            tool.state == ConversationToolState.completed && tool.result == expectedLaunchJson &&
            card != null && card.runId == runId && card.context == run.context && card.kind == "tool-result" &&
            card.state == "launched" && card.dataJson == expectedLaunchJson &&
            message != null && message.context == run.context && message.text == expectedLaunchJson &&
            safeObject(expectedLaunchJson).optString("status") == "launched") { "原生回执归属不一致或已处理" }
        val status = safeObject(resultJson).optString("status")
        val toolState = when (status) {
            "tested", "initialized", "imported", "restored" -> ConversationToolState.completed
            "cancelled" -> ConversationToolState.cancelled
            "failed" -> ConversationToolState.failed
            else -> throw IllegalArgumentException("原生回执状态无效")
        }
        c.copy(
            tools = c.tools.map { if (it == tool) it.copy(state = toolState, result = resultJson) else it },
            cards = c.cards.map { if (it == card) it.copy(state = status, dataJson = resultJson, text = cardText) else it },
            messages = c.messages.map { if (it == message) it.copy(text = resultJson) else it },
        )
    }

    fun setRunState(conversationId: String, runId: String, state: ConversationRunState): MutationResult = edit(conversationId) { c ->
        val run = c.runs.firstOrNull { it.id == runId }
        require(run != null) { "请求已不存在" }
        if (run.state == state) c else {
            require(run.state in activeStates) { "已结束或中断的请求不能自动继续" }
            require(state !in setOf(ConversationRunState.interrupted, ConversationRunState.needs_verification))
            require(state != ConversationRunState.completed || c.tools.none { it.runId == runId && it.state == ConversationToolState.started }) {
                "工具结果尚未确认，不能标记完成"
            }
            c.copy(runs = c.runs.map { if (it.id == runId) it.copy(state = state) else it })
        }
    }

    fun tool(conversationId: String, runId: String, callId: String): ConversationTool? =
        store.state.value?.conversations?.firstOrNull { it.id == conversationId }?.tools?.firstOrNull { it.runId == runId && it.call.id == callId }

    private fun edit(id: String, change: (Conversation) -> Conversation): MutationResult = input {
        store.update { archive ->
            val c = archive.conversations.firstOrNull { it.id == id } ?: return@update null
            val next = change(c)
            if (next == c) archive else archive.copy(conversations = archive.conversations.map {
                if (it.id == id) next.copy(updatedAt = System.currentTimeMillis()) else it
            })
        }
    }

    private fun activeRun(c: Conversation, id: String): ConversationRun = c.runs.firstOrNull { it.id == id && it.state in activeStates }
        ?: throw IllegalArgumentException("请求已停止或不存在")
    private fun input(action: () -> MutationResult): MutationResult = try { action() }
        catch (_: JSONException) { invalid("会话内容格式无效") }
        catch (error: IllegalArgumentException) { invalid(error.message ?: "会话内容格式无效") }
    private fun invalid(message: String) = MutationResult(MutationStatus.invalid_input, message)

    companion object {
        private val activeStates = setOf(ConversationRunState.receiving, ConversationRunState.executing_tool, ConversationRunState.waiting_user)
        fun validTarget(workspace: JSONObject?, target: ConversationContext): Boolean {
            if (target.isGlobal) return workspace != null
            val trips = workspace?.optJSONArray("trips") ?: return false
            val trip = (0 until trips.length()).map { trips.getJSONObject(it) }.firstOrNull { it.optString("id") == target.tripId } ?: return false
            val days = trip.getJSONArray("days")
            val day = (0 until days.length()).map { days.getJSONObject(it) }.firstOrNull { it.optString("id") == target.dayId }
            if (target.dayId != null && day == null) return false
            if (target.eventId == null) return true
            val lists = if (day != null) listOf(day.getJSONArray("events")) else
                (0 until days.length()).map { days.getJSONObject(it).getJSONArray("events") } + trip.getJSONArray("unscheduled")
            return lists.any { events -> (0 until events.length()).any { events.getJSONObject(it).optString("id") == target.eventId } }
        }

        fun search(conversations: List<Conversation>, query: String): List<Conversation> {
            if (query.isBlank()) return emptyList()
            return conversations.filter { c -> c.name.contains(query, true) || c.messages.any {
                it.role != ConversationRole.tool && it.text.contains(query, true)
            } || c.cards.any { it.text.contains(query, true) } }.sortedByDescending { it.updatedAt }
        }

        fun groups(conversations: List<Conversation>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): List<ConversationGroup> {
            val ordered = conversations.sortedByDescending { it.updatedAt }
            val groups = linkedMapOf<String, MutableList<Conversation>>()
            ordered.filter { it.pinned }.takeIf { it.isNotEmpty() }?.let { groups["置顶"] = it.toMutableList() }
            ordered.filterNot { it.pinned }.forEach { c ->
                val date = Instant.ofEpochMilli(c.updatedAt).atZone(zone).toLocalDate()
                val label = when {
                    date == today -> "今天"
                    date == today.minusDays(1) -> "昨天"
                    date >= today.minusDays(6) -> "过去7天"
                    else -> "更早"
                }
                groups.getOrPut(label) { mutableListOf() }.add(c)
            }
            return groups.map { ConversationGroup(it.key, it.value) }
        }
    }
}

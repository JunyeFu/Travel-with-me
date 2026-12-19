package me.travel.journal.ui.explore.chat

import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.writeAtomic
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.services.deepseek.DeepSeekEvent
import org.json.JSONException
import org.json.JSONObject

enum class ExploreSheet { none, attachments, compose }
data class ExploreUiState(val conversationId: String? = null, val input: String = "", val compose: String = "",
    val sheet: ExploreSheet = ExploreSheet.none, val busy: Boolean = false, val message: String = "",
    val ready: Boolean = false, val host: AgentSystemRequest? = null, val guideReceiving: Boolean = false,
    val mediaClosePending: Boolean = false, val nativeReceiptPending: Boolean = false, val attachmentError: String = "")

/** Retained UI state only. The one application Runner owns jobs, formal results and all tool execution. */
class ExploreViewModel : ViewModel() {
    var state by mutableStateOf(ExploreUiState()); private set
    private var conversations: ConversationActions? = null
    private var runner: AgentRunner? = null
    private var registry: ToolRegistry? = null
    private var media: MediaActions? = null
    private var draftFile: File? = null
    private var observation: Job? = null
    private val draftLock = Mutex()
    private val drafts = linkedMapOf<String, Pair<String, String>>()
    @Volatile private var revision = 0
    private var saveJob: Job? = null
    private var presentationRevision = 0
    private var storedMediaReceipt: AgentSystemRequest? = null
    private var receiptJob: Deferred<MutationResult>? = null
    private var guideJob: Job? = null
    private var requestObservation: Job? = null

    fun bind(actions: ConversationActions, agent: AgentRunner, tools: ToolRegistry, photos: MediaActions) {
        if (conversations === actions) return
        conversations = actions; runner = agent; registry = tools; media = photos
        draftFile = File(actions.store.file.parentFile, "explore-inputs.json")
        observation?.cancel()
        requestObservation?.cancel()
        requestObservation = viewModelScope.launch {
            agent.systemRequests.collect { pending ->
                val host = state.host
                if (host != null && pending.none { it.effectId == host.effectId && it.runId == host.runId && it.conversationId == host.conversationId }) {
                    guideJob?.cancel()
                    if (receiptJob?.isActive != true && storedMediaReceipt != host) state = state.copy(host = null)
                }
            }
        }
        observation = viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val file = draftFile!!
                    if (file.exists() || File(file.path + ".bak").exists())
                        AtomicFile(file).openRead().bufferedReader().use { JSONObject(it.readText()) } else JSONObject()
                }
                saved.keys().forEach { id -> saved.getJSONObject(id).let { drafts[id] = it.getString("input") to it.getString("compose") } }
            } catch (_: IOException) { state = state.copy(message = "本机输入暂时无法恢复") }
              catch (_: JSONException) { state = state.copy(message = "本机输入格式无法恢复") }
            actions.store.state.collect { archive ->
                val id = archive?.currentId
                if (!state.ready || id != state.conversationId) {
                    rememberInput()
                    val input = drafts[id]
                    state = state.copy(conversationId = id, input = input?.first.orEmpty(), compose = input?.second.orEmpty(),
                        sheet = ExploreSheet.none, message = "", ready = true)
                }
            }
        }
    }

    fun input(value: String) { state = state.copy(input = value); persist() }
    fun compose(value: String) { state = state.copy(compose = value); persist() }
    fun sheet(value: ExploreSheet) {
        if (state.sheet != value) leavePresentation()
        state = state.copy(sheet = value, attachmentError = "")
    }
    fun useComposedText() {
        val joined = listOf(state.input, state.compose).filter(String::isNotBlank).joinToString("\n\n")
        state = state.copy(input = joined, compose = "", sheet = ExploreSheet.none); persist()
    }
    fun message(value: String) { state = state.copy(message = value) }
    fun current(): Conversation? = conversations?.store?.state?.value?.let { archive ->
        archive.conversations.firstOrNull { it.id == archive.currentId && it.id == state.conversationId }
    }
    fun newConversation() = action {
        val result = withContext(Dispatchers.IO) { conversations!!.create() }
        show(result)
    }
    fun send(modelId: String) {
        val conversation = current() ?: return message("请先新建或选择会话")
        val target = conversation.target ?: return message("请先选择工作目标")
        val text = state.input
        if (text.isBlank()) return
        action {
            val result = runner!!.send(conversation.id, text, target, modelId)
            if (result.accepted) {
                val draft = drafts[conversation.id]
                if (draft?.first == text) drafts[conversation.id] = "" to draft.second
                if (state.conversationId == conversation.id && state.input == text) state = state.copy(input = "", message = "")
                persist()
            } else show(result, conversation.id)
        }
    }
    fun stop() {
        val id = state.conversationId ?: return
        action {
            guideJob?.cancelAndJoin()
            show(runner!!.cancel(id), id)
            if (state.host?.conversationId == id) state = state.copy(host = null)
        }
    }
    fun continueSaved(modelId: String, runId: String) {
        val id = state.conversationId ?: return
        action { show(runner!!.continueSavedResult(id, runId, modelId), id) }
    }
    suspend fun photoAttachment(): AgentSystemRequest? {
        if (state.busy || !state.ready || state.sheet != ExploreSheet.attachments) return null
        val conversation = current() ?: return null
        val sourceRevision = presentationRevision
        fun report(reason: String) {
            if (presentationRevision == sourceRevision && state.conversationId == conversation.id)
                state = state.copy(attachmentError = reason)
        }
        val target = conversation.target
        if (target == null) {
            report("请先选择工作目标")
            return null
        }
        val agent = checkNotNull(runner)
        val caller = currentCoroutineContext()
        state = state.copy(busy = true, attachmentError = "")
        return try {
            // A local tool may be persisted after its sheet has closed. Settle that exact request before leaving.
            withContext(NonCancellable) {
                val result = agent.runTool(conversation.id, "requestPhotoSelection", JSONObject(), target)
                if (!result.accepted) {
                    report(result.message.ifBlank { "未打开照片，请重试" })
                    return@withContext null
                }
                val runId = requireNotNull(result.entityId)
                val (request, progress) = combine(agent.systemRequests, agent.state) { pending, progress ->
                    pending.firstOrNull { it.conversationId == conversation.id && it.runId == runId && it.kind == AgentSystemKind.photo } to
                        progress[conversation.id]?.takeIf { it.runId == runId }
                }.first { (request, progress) ->
                    request != null || progress?.phase in setOf(AgentPhase.completed, AgentPhase.cancelled, AgentPhase.failed,
                        AgentPhase.interrupted, AgentPhase.needs_verification)
                }
                if (!caller.isActive || presentationRevision != sourceRevision || current()?.id != conversation.id) {
                    if (request != null) agent.cancelRequest(request)
                    return@withContext null
                }
                if (request == null) report(progress?.message.orEmpty().ifBlank { "未打开照片，请重试" })
                request
            }
        } catch (_: IOException) {
            report("照片操作未保存，请重试")
            null
        } finally { state = state.copy(busy = false) }
    }
    fun cardTarget(card: ConversationCard, action: String): AgentCardTarget? {
        val owner = current()?.takeIf { c -> c.cards.any { it.id == card.id && it.runId == card.runId } } ?: return null
        val live = owner.cards.first { it.id == card.id && it.runId == card.runId }
        return registry!!.resolveCardAction(live, action)
    }
    fun artifactAction(card: ConversationCard, actionName: String) {
        val target = cardTarget(card, actionName) ?: return message("文件或原目标已失效")
        val artifact = target.artifact ?: return
        val conversation = current() ?: return
        val context = conversation.target ?: return message("请先选择工作目标")
        val tool = if (actionName == "save-artifact") "saveArtifact" else "shareArtifact"
        val args = JSONObject().put("artifactId", artifact.localId).apply { if (actionName == "save-artifact") put("destination", "file") }
        action { show(runner!!.runTool(conversation.id, tool, args, context), conversation.id) }
    }
    fun adoptDraft(card: ConversationCard) = draftAction(card, "adopt-trip-draft", "adoptTripDraft")
    fun resizeDraft(card: ConversationCard, days: Int) =
        draftAction(card, "resize-trip-draft", "resizeTripDraft", JSONObject().put("days", days))
    fun moveDraftEvent(card: ConversationCard, eventId: String, dayId: String) =
        draftAction(card, "move-trip-draft-event", "moveTripDraftEvent", JSONObject().put("eventId", eventId).put("targetDayId", dayId))
    fun chooseDraftCover(card: ConversationCard) = draftAction(card, "choose-draft-cover", "requestDraftCoverPhoto")

    private fun draftAction(card: ConversationCard, name: String, tool: String, args: JSONObject = JSONObject()) {
        val target = cardTarget(card, name) ?: return message("草稿已采用、失效或结果待核实")
        val draftId = JSONObject(requireNotNull(target.draftJson)).getString("id")
        val conversation = current() ?: return
        val context = conversation.target ?: return message("请先选择工作目标")
        action { show(runner!!.runTool(conversation.id, tool, args.put("draftId", draftId), context), conversation.id) }
    }

    /** Native place/road hosts call before their first actual query; local confirmation writes are Runner-owned. */
    suspend fun claimHostIO(request: AgentSystemRequest, modelId: String): MutationResult {
        if (state.host != request || runner?.isPending(request) != true)
            return MutationResult(MutationStatus.invalid_input, "该原生流程已停止或结果待核实")
        val caller = currentCoroutineContext()
        val visibleRevision = presentationRevision
        val result = withContext(NonCancellable) { runner!!.claimSystemRequest(request) }
        if (result.status == MutationStatus.applied && (!caller.isActive || visibleRevision != presentationRevision ||
                state.host != request || current()?.id != request.conversationId || runner?.isPending(request) != true)) {
            withContext(NonCancellable) { completeHost(request, modelId, AgentNativeResult.Failed("原生查询未启动，来源页面已离开")) }
            return MutationResult(MutationStatus.invalid_input, "原生查询未启动，来源页面已离开")
        }
        return result
    }

    /** Called by the explicit Continue button, never by composition/restoration. */
    fun leavePresentation() { presentationRevision++ }
    /** Root calls only after its completed workspace/media replacement barrier. */
    fun workspaceReplaced() {
        leavePresentation(); guideJob?.cancel(); storedMediaReceipt = null
        state = state.copy(host = null, mediaClosePending = false, sheet = ExploreSheet.none)
    }

    suspend fun beginHost(request: AgentSystemRequest, modelId: String): Boolean {
        if (state.busy || state.nativeReceiptPending || current()?.id != request.conversationId || runner?.isPending(request) != true) {
            message("该操作已停止、切换会话或结果待核实"); return false
        }
        val attachmentPhoto = request.kind == AgentSystemKind.photo && request.payloadJson == "{}" &&
            request.sessionId != null && state.sheet == ExploreSheet.attachments
        val visibleRevision = presentationRevision
        val caller = currentCoroutineContext()
        state = state.copy(busy = true, message = "")
        return try {
            if (!attachmentPhoto && request.kind !in setOf(AgentSystemKind.confirmation, AgentSystemKind.place, AgentSystemKind.road)) {
                // A durable claim must be settled even if the launching page disappears while awaiting IO.
                val result = withContext(NonCancellable) { runner!!.claimSystemRequest(request) }
                if (result.status != MutationStatus.applied) { show(result, request.conversationId); return false }
                if (!caller.isActive || visibleRevision != presentationRevision || current()?.id != request.conversationId || runner?.isPending(request) != true) {
                    withContext(NonCancellable) { runner!!.resume(request, modelId,
                        AgentNativeResult.Failed("原生操作未启动，来源页面已离开")) }
                    return false
                }
            }
            state = state.copy(host = request)
            true
        } finally { state = state.copy(busy = false) }
    }

    /** Reattaches the original picker result to its saved draft without claiming or relaunching a tool. */
    internal suspend fun restorePhotoAttachment(request: AgentSystemRequest): Boolean {
        val sessionId = request.sessionId ?: return false
        if (request.kind != AgentSystemKind.photo || request.payloadJson != "{}" || state.host != null ||
            current()?.id != request.conversationId || runner?.isPending(request) != true) return false
        val draft = try { withContext(Dispatchers.IO) { media?.current(sessionId) } }
            catch (_: IOException) { null } ?: return false
        if (draft.request.owner != MediaOwner(request.conversationId, request.runId) ||
            draft.request.target != MediaTarget.Attachment(request.effectId) || draft.request.sourceRoute != request.sourceRoute ||
            current()?.id != request.conversationId || runner?.isPending(request) != true) return false
        state = state.copy(host = request, sheet = ExploreSheet.attachments)
        return true
    }

    /** Root/MediaPage awaits this durable receipt before invalidating its media draft or leaving. */
    suspend fun completeHost(request: AgentSystemRequest, modelId: String, native: AgentNativeResult): MutationResult {
        val completion = withContext(Dispatchers.Main.immediate) {
            if (receiptJob?.isActive == true) null else {
                state = state.copy(nativeReceiptPending = true)
                viewModelScope.async {
                    try { receiveHost(request, modelId, native) }
                    finally { state = state.copy(nativeReceiptPending = false) }
                }.also { receiptJob = it }
            }
        } ?: return MutationResult(MutationStatus.invalid_input, "正在保存此原生结果")
        return completion.await()
    }
    private suspend fun receiveHost(request: AgentSystemRequest, modelId: String, native: AgentNativeResult): MutationResult {
        val closeOnly = storedMediaReceipt == request && native == AgentNativeResult.Completed
        if (state.host != request || (!closeOnly && runner?.isPending(request) != true)) {
            if (state.host == request && !closeOnly) state = state.copy(host = null)
            return MutationResult(MutationStatus.invalid_input, "该操作已停止或不再属于此流程")
        }
        val result = if (closeOnly) MutationResult(MutationStatus.unchanged) else runner!!.resume(request, modelId, native)
        if (state.host != request) return result
        show(result, request.conversationId)
        if (result.accepted) {
            if (request.kind == AgentSystemKind.photo && native == AgentNativeResult.Completed && request.sessionId != null) {
                storedMediaReceipt = request
                state = state.copy(mediaClosePending = true)
                val invalidated = withContext(Dispatchers.IO) { media!!.invalidateSession(request.sessionId) }
                if (state.host != request) return result
                if (!invalidated.durable || !invalidated.result.accepted) {
                    show(invalidated.result, request.conversationId)
                    return invalidated.result
                }
                storedMediaReceipt = null
                state = state.copy(mediaClosePending = false)
            }
            if (state.host == request) state = state.copy(host = null,
                sheet = if (request.kind == AgentSystemKind.photo && native == AgentNativeResult.Completed) ExploreSheet.none else state.sheet)
        } else if (runner?.isPending(request) != true && state.host == request) {
            state = state.copy(host = null)
        }
        return result
    }

    /** User presses Extract in the native guide form; rotation neither restarts nor duplicates this IO. */
    fun extractGuide(request: AgentSystemRequest, modelId: String, client: DeepSeekClient) {
        if (guideJob?.isActive == true || state.host != request || runner?.isPending(request) != true) return
        if (modelId.isBlank()) { message("请先在助手设置中选择模型"); return }
        state = state.copy(guideReceiving = true, message = "")
        guideJob = viewModelScope.launch {
            var terminal = false
            try {
                val payload = JSONObject(request.payloadJson)
                client.extractGuide(modelId, payload.getString("guide"), payload.optString("city")).collect { event ->
                    if (runner?.isPending(request) != true) return@collect
                    when (event) {
                        DeepSeekEvent.NotConfigured -> { terminal = true; completeHost(request, modelId, AgentNativeResult.Failed("请先配置DeepSeek服务")) }
                        is DeepSeekEvent.Failed -> { terminal = true; completeHost(request, modelId, AgentNativeResult.Failed(event.reason)) }
                        is DeepSeekEvent.Completed -> {
                            terminal = true
                            require(event.assistant.toolCalls.isEmpty()) { "行程文本返回了非预期工具调用" }
                            completeHost(request, modelId, AgentNativeResult.GuideExtracted(event.assistant.content))
                        }
                        else -> Unit
                    }
                }
                if (!terminal && runner?.isPending(request) == true)
                    completeHost(request, modelId, AgentNativeResult.Failed("提取没有完整结束，原文已保留"))
            } catch (error: CancellationException) { throw error }
              catch (error: IllegalArgumentException) { completeHost(request, modelId, AgentNativeResult.Failed(error.message ?: "行程文本无法处理")) }
              catch (_: JSONException) { completeHost(request, modelId, AgentNativeResult.Failed("行程文本数据无法读取")) }
            finally { state = state.copy(guideReceiving = false) }
        }
    }
    suspend fun cancelGuide(request: AgentSystemRequest, modelId: String): MutationResult {
        guideJob?.cancelAndJoin()
        return completeHost(request, modelId, AgentNativeResult.Cancelled)
    }
    suspend fun cancelHost(request: AgentSystemRequest): MutationResult {
        val result = runner!!.cancelRequest(request)
        show(result, request.conversationId)
        if (result.accepted && state.host == request) state = state.copy(host = null)
        return result
    }
    private fun show(result: MutationResult, conversationId: String? = state.conversationId) {
        if (state.conversationId == conversationId) state = state.copy(message = result.message)
    }
    private fun action(work: suspend () -> Unit) {
        if (state.busy || !state.ready) return
        state = state.copy(busy = true, message = "")
        viewModelScope.launch {
            try { work() }
            catch (error: CancellationException) { throw error }
            catch (_: IOException) { message("本机操作未保存，当前输入保留") }
            catch (error: IllegalArgumentException) { message(error.message ?: "当前目标或操作已失效") }
            catch (_: JSONException) { message("操作数据无法读取") }
            finally { state = state.copy(busy = false) }
        }
    }
    private fun rememberInput() {
        state.conversationId?.let { drafts[it] = state.input to state.compose }
    }
    private fun persist() {
        rememberInput()
        val file = draftFile ?: return
        val value = JSONObject().apply { drafts.forEach { (id, text) -> put(id, JSONObject().put("input", text.first).put("compose", text.second)) } }.toString()
        val stamp = ++revision
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            draftLock.withLock {
                if (stamp == revision) try { writeAtomic(file, value) }
                catch (_: IOException) { withContext(Dispatchers.Main) { if (stamp == revision) message("输入暂未保存，当前文字保留") } }
            }
        }
    }
    suspend fun flushInput() { saveJob?.join() }
}

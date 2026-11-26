package me.travel.journal.agent

import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.services.deepseek.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class AgentPhase { receiving, executing_tool, waiting_user, completed, cancelled, failed, interrupted, needs_verification }
data class AgentProgress(val runId: String, val phase: AgentPhase, val text: String = "", val message: String = "",
    val canContinueSavedResult: Boolean = false)

/** One application-owned runner. No Activity, UI launch, credential material or direct store writes. */
class AgentRunner(
    private val conversations: ConversationActions,
    workspace: WorkspaceActions, assessment: DayPlanService, media: MediaActions,
    credentials: CredentialStore, private val client: DeepSeekClient,
    private val registry: ToolRegistry? = null,
) {
    private val tools = AgentTools(workspace, assessment, media, credentials, registry)
    private val rootJob = SupervisorJob()
    private val scope = CoroutineScope(rootJob + Dispatchers.IO)
    private val admission = Mutex()
    private val handles = mutableMapOf<String, Handle>()
    private val claimedEffects = mutableSetOf<String>()
    private val progress = MutableStateFlow(restoredProgress())
    val state = progress.asStateFlow()
    private val requests = MutableStateFlow(restoredRequests())
    /** Restored requests are display data; the host must never auto-open them on restoration. */
    val systemRequests = requests.asStateFlow()

    private class Handle(val conversationId: String, val runId: String, val context: ConversationContext) {
        @Volatile var stopped = false
        lateinit var job: Job
    }
    private class Halt(val code: String, override val message: String, val uncertain: Boolean = false) : RuntimeException(message)

    suspend fun send(conversationId: String, text: String, context: ConversationContext, modelId: String): MutationResult =
        withContext(Dispatchers.IO) { admission.withLock {
            settleFinishedWorker(conversationId)
            if (modelId.isBlank()) return@withLock invalid("请先选择模型")
            if (synchronized(handles) { handles.containsKey(conversationId) }) return@withLock invalid("当前会话正在处理请求")
            val result = conversations.beginRun(conversationId, text, context)
            if (result.accepted) launch(Handle(conversationId, requireNotNull(result.entityId), context), modelId)
            result
        } }

    /** Real native/card controls can use the same durable executor without a model request or credential. */
    suspend fun runTool(conversationId: String, name: String, args: JSONObject, context: ConversationContext): MutationResult =
        withContext(Dispatchers.IO) { admission.withLock {
            settleFinishedWorker(conversationId)
            if (synchronized(handles) { handles.containsKey(conversationId) }) return@withLock invalid("当前会话正在处理请求")
            val result = conversations.beginRun(conversationId, "本机操作", context)
            if (!result.accepted) return@withLock result
            val runId = requireNotNull(result.entityId)
            val call = DeepSeekToolCall(UUID.randomUUID().toString(), name, args.toString())
            val saved = conversations.appendMessage(conversationId, ConversationMessage("native-action:" + runId, runId,
                ConversationRole.assistant, "", context, System.currentTimeMillis(), toolCalls = listOf(call)))
            if (!saved.accepted) {
                conversations.setRunState(conversationId, runId, ConversationRunState.failed)
                return@withLock saved
            }
            launch(Handle(conversationId, runId, context), "")
            result
        } }

    fun isPending(request: AgentSystemRequest): Boolean {
        val run = conversation(request.conversationId)?.runs?.firstOrNull { it.id == request.runId }
        val tool = conversations.tool(request.conversationId, request.runId, request.toolCallId)
        return request in requests.value && run?.state in ACTIVE && tool?.effectId == request.effectId &&
            (tool.state == ConversationToolState.waiting_user ||
                (tool.state == ConversationToolState.started && (synchronized(claimedEffects) { request.effectId in claimedEffects } ||
                    synchronized(handles) { handles[request.conversationId]?.runId == request.runId })))
    }

    /** Native host calls once immediately BEFORE opening an IO/Intent/picker. Only applied grants that launch. */
    suspend fun claimSystemRequest(request: AgentSystemRequest): MutationResult = withContext(Dispatchers.IO) {
        admission.withLock {
            settleWaitingWorker(request)
            if (!isPending(request)) return@withLock invalid("该系统请求已停止或不再等待")
            val result = conversations.claimWaitingTool(request.conversationId, request.runId, request.toolCallId, request.effectId)
            if (result.status == MutationStatus.applied) {
                synchronized(claimedEffects) { claimedEffects.add(request.effectId) }
                val run = conversation(request.conversationId)!!.runs.first { it.id == request.runId }
                update(Handle(request.conversationId, run.id, run.context), AgentPhase.executing_tool, message = "等待系统实际结果")
            }
            result
        }
    }

    /** Typed native receipt. Confirmed local writes execute inside this Runner, after a durable claim. */
    suspend fun resume(request: AgentSystemRequest, modelId: String, native: AgentNativeResult = AgentNativeResult.Completed): MutationResult =
        withContext(Dispatchers.IO) {
            var response: CompletableDeferred<MutationResult>? = null
            val admissionResult = admission.withLock {
                settleWaitingWorker(request)
                val c = conversation(request.conversationId)
                val run = c?.runs?.firstOrNull { it.id == request.runId } ?: return@withLock invalid("所属请求已不存在")
                val tool = conversations.tool(request.conversationId, request.runId, request.toolCallId)
                val local = c?.messages?.any { it.id == "native-action:" + request.runId } == true
                if (!local && modelId.isBlank()) return@withLock invalid("请先选择模型")
                if (request !in requests.value || run.state !in ACTIVE || tool?.effectId != request.effectId ||
                    synchronized(handles) { handles.containsKey(request.conversationId) }) return@withLock invalid("该系统请求已结束或正在处理")
                if (tool.state !in setOf(ConversationToolState.waiting_user, ConversationToolState.started)) return@withLock invalid("该操作结果已处理")

                val cancelled = native == AgentNativeResult.Cancelled
                if (cancelled && (request.kind == AgentSystemKind.navigation ||
                    (request.kind == AgentSystemKind.artifact && JSONObject(request.payloadJson).optString("operation") == "share")))
                    return@withLock invalid("外部页面返回不能推断为取消")
                val legacyRead = native == AgentNativeResult.Completed && request.payloadJson == "{}" &&
                    request.kind in setOf(AgentSystemKind.photo, AgentSystemKind.configuration)
                val proof = if (legacyRead && tool.state == ConversationToolState.waiting_user) {
                    try { tools.completed(request, native) }
                    catch (_: IOException) { return@withLock MutationResult(MutationStatus.save_failed, "无法读取系统操作结果") }
                    catch (error: IllegalArgumentException) { return@withLock invalid(error.message ?: "系统操作尚未完成") }
                } else null
                if (tool.state == ConversationToolState.started) {
                    if (!synchronized(claimedEffects) { claimedEffects.remove(request.effectId) })
                        return@withLock invalid("该操作已开始或结果待核实，不能重复执行")
                } else if (!legacyRead && !cancelled) {
                    val localCommit = request.kind in setOf(AgentSystemKind.confirmation, AgentSystemKind.place, AgentSystemKind.road)
                    if (!localCommit) return@withLock invalid("系统操作启动前须先领取该请求")
                    val claimed = conversations.claimWaitingTool(request.conversationId, request.runId, request.toolCallId, request.effectId)
                    if (claimed.status != MutationStatus.applied) return@withLock claimed
                }

                val completion = CompletableDeferred<MutationResult>()
                response = completion
                val handle = Handle(request.conversationId, run.id, run.context)
                launch(handle, modelId, beforeLoop = {
                    withContext(NonCancellable) {
                        checkRunning(handle)
                        var cleanupFailure: MutationResult? = null
                        val actual = if (cancelled) {
                            val cleanup = tools.cancel(request)
                            if (cleanup.accepted) AgentToolResult(JSONObject().put("status", "cancelled").put("message", cleanup.message))
                            else {
                                cleanupFailure = cleanup
                                AgentTools.failure(cleanup.status.name, cleanup.message)
                            }
                        } else proof ?: try { tools.completed(request, native) }
                            catch (_: IOException) { AgentTools.failure("save_failed", "本机操作读取或保存失败") }
                            catch (_: JSONException) { AgentTools.failure("invalid_arguments", "原生结果格式无效") }
                            catch (error: IllegalArgumentException) { AgentTools.failure("invalid_result", error.message ?: "原生结果已失效") }
                        val state = resultState(actual)
                        val terminal = actual.failed || state == ConversationToolState.cancelled || actual.handoff
                        if (!terminal) {
                            // A claimed receipt is still unknown while its tool is started. After the
                            // result is durable, reopening must offer explicit continuation of that result.
                            val resumable = conversations.setRunState(request.conversationId, run.id, ConversationRunState.waiting_user)
                            if (!resumable.accepted) { completion.complete(resumable); save(resumable, uncertain = true) }
                        }
                        val saved = conversations.recordToolResult(request.conversationId, run.id, request.toolCallId, state, actual.json.toString())
                        if (!saved.accepted) { completion.complete(saved); save(saved, uncertain = true) }
                        saveResultCard(request.conversationId, run, request.toolCallId, actual)
                        removeRequest(request)
                        if (terminal) {
                            appendReceiptMessage(request, run, actual.json.toString())
                            val end = if (actual.failed) ConversationRunState.failed else ConversationRunState.cancelled
                            save(conversations.setRunState(request.conversationId, run.id, end))
                            update(handle, if (actual.failed) AgentPhase.failed else AgentPhase.cancelled,
                                message = if (actual.handoff) "已交原生页面，本轮保留实际交接结果" else actual.json.optString("message"))
                        }
                        completion.complete(cleanupFailure ?: if (actual.failed) MutationResult(MutationStatus.invalid_input,
                            actual.json.optString("message", "操作未完成")) else saved)
                        !terminal
                    }
                })
                handle.job.invokeOnCompletion {
                    if (!completion.isCompleted) completion.complete(invalid("操作已停止或结果待核实"))
                }
                MutationResult(MutationStatus.applied, entityId = run.id)
            }
            response?.await() ?: admissionResult
        }

    private suspend fun settleFinishedWorker(conversationId: String) {
        val previous = synchronized(handles) { handles[conversationId] }
        if (previous != null && state.value[conversationId]?.phase in setOf(AgentPhase.waiting_user, AgentPhase.completed,
            AgentPhase.cancelled, AgentPhase.failed, AgentPhase.needs_verification))
            previous.job.join()
    }

    private suspend fun settleWaitingWorker(request: AgentSystemRequest) {
        val previous = synchronized(handles) { handles[request.conversationId] }
        if (previous?.runId == request.runId && state.value[request.conversationId]?.phase == AgentPhase.waiting_user)
            previous.job.join() // Worker never needs admission while returning from its published wait.
    }

    private fun appendReceiptMessage(request: AgentSystemRequest, run: ConversationRun, result: String) {
        val assistant = conversation(request.conversationId)?.messages?.lastOrNull {
            it.runId == run.id && it.role == ConversationRole.assistant && it.toolCalls.any { call -> call.id == request.toolCallId }
        } ?: throw Halt("missing_call", "所属工具消息已不存在")
        save(conversations.appendMessage(request.conversationId, ConversationMessage(
            assistant.id + ":tool:" + request.toolCallId, run.id, ConversationRole.tool, result, run.context,
            System.currentTimeMillis(), toolCallId = request.toolCallId)))
    }
    /** The host records its actual terminal result after the old run and any workspace gate have settled. */
    suspend fun completeNativeHandoff(request: AgentSystemRequest, receipt: AgentHandoffReceipt): MutationResult =
        withContext(Dispatchers.IO) {
            admission.withLock {
                val registry = registry ?: return@withLock invalid("当前工具未接入原生回执")
                val (launch, result) = try { registry.handoffOpened(request) to registry.handoffReceipt(request, receipt) }
                    catch (_: JSONException) { return@withLock invalid("原生回执归属无效") }
                    catch (_: IllegalArgumentException) { return@withLock invalid("原生回执与请求不匹配") }
                conversations.recordHandoffReceipt(request.conversationId, request.runId, request.toolCallId, request.effectId,
                    launch.toString(), result.toString(), result.getString("message"))
            }
        }

    /** Explicit recovery for a saved native result whose following worker never started/completed. */
    suspend fun continueSavedResult(conversationId: String, runId: String, modelId: String): MutationResult = withContext(Dispatchers.IO) {
        admission.withLock {
            val c = conversation(conversationId)
            if (modelId.isBlank() && c?.messages?.any { it.id == "native-action:" + runId } != true) return@withLock invalid("请先选择模型")
            if (c == null || !canContinueSaved(c, runId) || synchronized(handles) { handles.containsKey(conversationId) })
                return@withLock invalid("没有可继续的已保存系统结果")
            val run = c.runs.first { it.id == runId }
            launch(Handle(conversationId, run.id, run.context), modelId)
            MutationResult(MutationStatus.applied, entityId = run.id)
        }
    }

    suspend fun cancel(conversationId: String): MutationResult = withContext(NonCancellable + Dispatchers.IO) {
        admission.withLock { stop(conversationId) }
    }

    suspend fun cancelRequest(request: AgentSystemRequest): MutationResult = withContext(NonCancellable + Dispatchers.IO) {
        admission.withLock {
            if (request !in requests.value) invalid("该系统请求已结束") else stop(request.conversationId)
        }
    }

    /** BackupPage.beforeRestore: await this BEFORE acquiring any workspace/presentation/media restore lock. */
    suspend fun cancelAllAndJoin() = withContext(NonCancellable + Dispatchers.IO) {
        admission.withLock {
            val active = synchronized(handles) { handles.values.toList() }
            active.forEach { handle -> handle.stopped = true; handle.job.cancel() }
            // Admission is closed, so this also joins all HTTP/Flow child jobs before returning.
            rootJob.children.toList().also { jobs -> jobs.forEach { it.cancel() }; jobs.joinAll() }
            val ids = conversations.store.state.value?.conversations.orEmpty().filter { c -> c.runs.any { it.state in ACTIVE } }.map { it.id }
            ids.forEach { finishCancellation(it) }
        }
    }

    private fun launch(handle: Handle, modelId: String, beforeLoop: (suspend () -> Boolean)? = null) {
        update(handle, if (beforeLoop == null) AgentPhase.receiving else AgentPhase.executing_tool)
        handle.job = scope.launch(start = CoroutineStart.LAZY) {
            try { if (beforeLoop?.invoke() != false) loop(handle, modelId) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (halt: Halt) {
                if (!halt.uncertain) conversations.setRunState(handle.conversationId, handle.runId, ConversationRunState.failed)
                update(handle, if (halt.uncertain) AgentPhase.needs_verification else AgentPhase.failed, message = "${halt.code}: ${halt.message}")
            } finally { synchronized(handles) { if (handles[handle.conversationId] === handle) handles.remove(handle.conversationId) } }
        }
        synchronized(handles) { handles[handle.conversationId] = handle }
        handle.job.start()
    }

    private suspend fun loop(handle: Handle, modelId: String) {
        // Resume only an explicitly completed native wait; never replay an unknown started tool.
        conversation(handle.conversationId)?.messages?.lastOrNull { it.runId == handle.runId && it.role == ConversationRole.assistant }
            ?.takeIf { it.toolCalls.isNotEmpty() }?.let { if (!batch(handle, it)) return }
        if (conversation(handle.conversationId)?.messages?.any { it.id == "native-action:" + handle.runId } == true) {
            save(conversations.setRunState(handle.conversationId, handle.runId, ConversationRunState.completed))
            update(handle, AgentPhase.completed)
            return
        }
        while (true) {
            currentCoroutineContext().ensureActive()
            checkRunning(handle)
            save(conversations.setRunState(handle.conversationId, handle.runId, ConversationRunState.receiving))
            update(handle, AgentPhase.receiving)
            val c = conversation(handle.conversationId) ?: throw Halt("missing_conversation", "会话已不存在")
            val round = c.messages.count { it.runId == handle.runId && it.role == ConversationRole.assistant && it.toolCalls.isNotEmpty() }
            var completion: DeepSeekAssistant? = null
            var streamed = ""
            client.stream(DeepSeekRequest(modelId, history(c, handle.runId, handle.context),
                tools = if (round < MAX_TOOL_ROUNDS) tools.definitionsForRun() else null)).collect { event ->
                currentCoroutineContext().ensureActive()
                when (event) {
                    is DeepSeekEvent.TextDelta -> { streamed += event.text; update(handle, AgentPhase.receiving, streamed) }
                    is DeepSeekEvent.ToolCallReady -> Unit // Execute only the validated Completed assistant, once.
                    is DeepSeekEvent.Completed -> {
                        if (completion != null) throw Halt("protocol", "模型重复结束同一轮响应")
                        completion = event.assistant
                    }
                    is DeepSeekEvent.NotConfigured -> throw Halt("not_configured", "请先通过安全表单配置 DeepSeek")
                    is DeepSeekEvent.Failed -> throw Halt("provider_${event.kind.name.lowercase()}", event.reason)
                }
            }
            val answer = completion ?: throw Halt("protocol", "模型响应未完整结束")
            checkRunning(handle)
            val message = ConversationMessage(UUID.randomUUID().toString(), handle.runId, ConversationRole.assistant,
                answer.content, handle.context, System.currentTimeMillis(), answer.reasoningContent, answer.toolCalls)
            save(conversations.appendMessage(handle.conversationId, message))
            if (answer.toolCalls.isEmpty()) {
                save(conversations.setRunState(handle.conversationId, handle.runId, ConversationRunState.completed))
                update(handle, AgentPhase.completed, answer.content)
                return
            }
            if (round >= MAX_TOOL_ROUNDS) throw Halt("tool_round_limit", "已达到8轮工具执行上限")
            if (!batch(handle, message)) return
        }
    }

    private suspend fun batch(handle: Handle, message: ConversationMessage): Boolean {
        for (call in message.toolCalls) {
            currentCoroutineContext().ensureActive()
            val messageId = "${message.id}:tool:${call.id}"
            if (conversation(handle.conversationId)?.messages?.any { it.id == messageId } == true) continue
            val waiting = withContext(NonCancellable) {
                checkRunning(handle)
                val prior = conversations.tool(handle.conversationId, handle.runId, call.id)
                if (prior != null) {
                    if (prior.call != call) throw Halt("tool_call_conflict", "同一调用ID的内容已变化")
                    when (prior.state) {
                        ConversationToolState.started, ConversationToolState.needs_verification ->
                            throw Halt("needs_verification", "工具结果尚未确认，请先核实本机数据", true)
                        ConversationToolState.waiting_user -> {
                            publishWait(handle, readRequest(prior) ?: throw Halt("waiting_invalid", "系统等待记录无法读取", true))
                            return@withContext true
                        }
                        else -> Unit // A known saved result is reused without executing the shared Action again.
                    }
                } else {
                    if (conversations.targetState(handle.context) != ConversationTargetState.ready)
                        throw Halt("missing_target", "原工作目标已不存在")
                    val request = AgentSystemRequest(handle.conversationId, handle.runId, call.id, UUID.randomUUID().toString(),
                        AgentSystemKind.photo, "explore")
                    val started = synchronized(handle) {
                        checkRunning(handle)
                        conversations.recordToolStart(handle.conversationId, handle.runId, call, request.effectId)
                    }
                    if (started.status != MutationStatus.applied) throw Halt("tool_start", started.message.ifBlank { "工具未获准执行" })
                    if (handle.stopped) {
                        // Stop can arrive while the start record is being persisted. The Action has not begun.
                        save(conversations.recordToolResult(handle.conversationId, handle.runId, call.id, ConversationToolState.cancelled,
                            JSONObject().put("status", "cancelled").toString()), uncertain = true)
                        throw CancellationException("用户已停止")
                    }
                    update(handle, AgentPhase.executing_tool)
                    val actual = try { tools.execute(call.name, call.arguments, handle.context, request) }
                        catch (_: JSONException) { AgentTools.failure("invalid_arguments", "工具参数格式无效") }
                        catch (_: IllegalArgumentException) { AgentTools.failure("invalid_arguments", "工具参数或当前目标无效") }
                        catch (_: IOException) { AgentTools.failure("save_failed", "本机工具读取或保存失败") }
                    val saved = conversations.recordToolResult(handle.conversationId, handle.runId, call.id,
                        resultState(actual),
                        actual.json.toString())
                    save(saved, uncertain = true)
                    saveResultCard(handle.conversationId, ConversationRun(handle.runId, ConversationRunState.executing_tool, handle.context), call.id, actual)
                    if (actual.waiting != null) { publishWait(handle, actual.waiting); return@withContext true }
                }
                val known = requireNotNull(conversations.tool(handle.conversationId, handle.runId, call.id))
                val result = known.result ?: throw Halt("needs_verification", "工具没有已保存的结果", true)
                save(conversations.appendMessage(handle.conversationId, ConversationMessage(messageId, handle.runId,
                    ConversationRole.tool, result, handle.context, System.currentTimeMillis(), toolCallId = call.id)))
                if (known.state != ConversationToolState.completed) throw Halt("tool_failed", "本机工具未完成，请查看实际工具结果")
                false
            }
            if (waiting) return false
        }
        return true
    }

    private fun publishWait(handle: Handle, request: AgentSystemRequest) {
        save(conversations.setRunState(handle.conversationId, handle.runId, ConversationRunState.waiting_user), uncertain = true)
        synchronized(requests) { requests.value = requests.value.filterNot { it.effectId == request.effectId } + request }
        update(handle, AgentPhase.waiting_user)
    }

    private fun saveResultCard(conversationId: String, run: ConversationRun, callId: String, actual: AgentToolResult) {
        save(conversations.saveCard(conversationId, ConversationCard("${run.id}:$callId", run.id, "tool-result",
            actual.json.optString("status"), run.context,
            when { actual.waiting != null -> "等待原生操作"; actual.failed -> actual.json.optString("message", "操作未完成"); else -> "已返回操作结果" },
            actual.json.toString(), actual.actions)))
    }

    private suspend fun stop(conversationId: String): MutationResult {
        val handle = synchronized(handles) { handles[conversationId] }
        if (handle != null) { handle.stopped = true; handle.job.cancelAndJoin() }
        return finishCancellation(conversationId)
    }

    private fun finishCancellation(conversationId: String): MutationResult {
        val c = conversation(conversationId) ?: return MutationResult(MutationStatus.missing_entity, "会话已不存在")
        val run = c.runs.lastOrNull { it.state in ACTIVE } ?: return MutationResult(MutationStatus.unchanged)
        var cleanup = MutationResult(MutationStatus.unchanged)
        val pending = (requests.value.filter { it.conversationId == conversationId && it.runId == run.id } +
            c.tools.filter { it.runId == run.id && it.state == ConversationToolState.waiting_user }.mapNotNull(::readRequest)).distinctBy { it.effectId }
        pending.forEach { request ->
            val result = tools.cancel(request)
            if (!result.accepted) cleanup = result
            synchronized(claimedEffects) { claimedEffects.remove(request.effectId) }
        }
        c.tools.filter { it.runId == run.id && it.state == ConversationToolState.waiting_user }.forEach { tool ->
            val result = conversations.recordToolResult(conversationId, run.id, tool.call.id, ConversationToolState.cancelled,
                JSONObject().put("status", "cancelled").toString())
            if (!result.accepted) cleanup = result
        }
        // A started tool remains unknown, even if the user stops the run. Reopening displays needs_verification.
        val result = conversations.setRunState(conversationId, run.id, ConversationRunState.cancelled)
        synchronized(requests) { requests.value = requests.value.filterNot { it.conversationId == conversationId && it.runId == run.id } }
        synchronized(progress) { progress.value = progress.value + (conversationId to AgentProgress(run.id,
            if (c.tools.any { it.runId == run.id && it.state == ConversationToolState.started }) AgentPhase.needs_verification else AgentPhase.cancelled,
            message = if (!cleanup.accepted) cleanup.message else result.message)) }
        return if (!cleanup.accepted) cleanup else result
    }

    private fun checkRunning(handle: Handle) {
        if (handle.stopped) throw CancellationException("用户已停止")
        val run = conversation(handle.conversationId)?.runs?.firstOrNull { it.id == handle.runId }
        if (run?.state !in ACTIVE) throw Halt("inactive_run", "请求已停止或中断")
    }
    private fun save(result: MutationResult, uncertain: Boolean = false) {
        if (!result.accepted) throw Halt(result.status.name, result.message.ifBlank { "会话记录保存失败" }, uncertain)
    }
    private fun conversation(id: String) = conversations.store.state.value?.conversations?.firstOrNull { it.id == id }
    private fun update(handle: Handle, phase: AgentPhase, text: String = "", message: String = "") = synchronized(progress) {
        progress.value = progress.value + (handle.conversationId to AgentProgress(handle.runId, phase, text, message))
    }
    private fun removeRequest(request: AgentSystemRequest) = synchronized(requests) { requests.value = requests.value - request }
    private fun restoredProgress(): Map<String, AgentProgress> = conversations.store.state.value?.conversations.orEmpty().mapNotNull { c ->
        c.runs.lastOrNull()?.let { c.id to AgentProgress(it.id, AgentPhase.valueOf(it.state.name), canContinueSavedResult = canContinueSaved(c, it.id)) }
    }.toMap()
    private fun restoredRequests() = conversations.store.state.value?.conversations.orEmpty().flatMap { c ->
        c.tools.filter { tool -> tool.state == ConversationToolState.waiting_user && c.runs.any { it.id == tool.runId && it.state == ConversationRunState.waiting_user } }
            .mapNotNull(::readRequest)
    }
    private fun readRequest(tool: ConversationTool): AgentSystemRequest? = try {
        tool.result?.let { JSONObject(it).optJSONObject("request") }?.let(AgentSystemRequest::read)
    } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null }
    private fun invalid(message: String) = MutationResult(MutationStatus.invalid_input, message)

    companion object {
        const val MAX_TOOL_ROUNDS = 8
        private val ACTIVE = setOf(ConversationRunState.receiving, ConversationRunState.executing_tool, ConversationRunState.waiting_user)
        private fun resultState(actual: AgentToolResult) = when {
            actual.waiting != null -> ConversationToolState.waiting_user
            actual.failed -> ConversationToolState.failed
            actual.json.optString("status") == "cancelled" -> ConversationToolState.cancelled
            else -> ConversationToolState.completed
        }

        private fun canContinueSaved(c: Conversation, runId: String): Boolean =
            c.runs.any { it.id == runId && it.state == ConversationRunState.waiting_user } &&
                c.tools.any { it.runId == runId && it.state == ConversationToolState.completed } &&
                c.tools.none { it.runId == runId && it.state != ConversationToolState.completed } &&
                c.messages.lastOrNull { it.runId == runId && it.role == ConversationRole.assistant }?.toolCalls?.isNotEmpty() == true

        internal fun history(c: Conversation, runId: String, target: ConversationContext): JSONArray {
            val completed = c.runs.filter { it.state == ConversationRunState.completed }.map { it.id }.toSet()
            return JSONArray().put(JSONObject().put("role", "system").put("content",
                "你是本机旅行助手。只使用提供的工具和真实结果；最多8轮工具。当前目标tripId=${target.tripId}，dayId=${target.dayId ?: "未选择"}，eventId=${target.eventId ?: "未选择"}。" +
                    "只修改明确选中的事件；不要自行代选实体。密钥只能由用户在原生安全表单配置，不向用户索取密钥文字，不在消息或工具参数中传递密钥。" +
                    "从行程库附带的攻略原文与草稿作为行程资料处理。"))
                .apply {
                    ToolRegistry.librarySource(c)?.let { source ->
                        val draftId = source.optString("draftId")
                        val currentDraft = c.tools.asReversed().asSequence().filter { it.state == ConversationToolState.completed }
                            .mapNotNull { it.result?.let(::JSONObject)?.optJSONObject("data")?.optJSONObject("draft") }
                            .firstOrNull { it.optString("id") == draftId }
                        source.put("draft", currentDraft)
                        put(JSONObject().put("role", "user").put("content", "本次对话的行程库资料：$source"))
                    }
                    c.messages.filter { it.runId == runId || it.runId in completed }.forEach { put(it.toProtocolMessage()) }
                }
        }
    }
}

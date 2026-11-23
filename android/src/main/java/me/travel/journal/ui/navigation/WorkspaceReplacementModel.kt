package me.travel.journal.ui.navigation

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import me.travel.journal.JournalModel
import me.travel.journal.agent.AgentHandoffReceipt
import me.travel.journal.agent.AgentSystemRequest
import me.travel.journal.agent.AgentWorkspaceOperation
import me.travel.journal.agent.AgentWorkspaceOutcome
import me.travel.journal.application.RestoreResult
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import org.json.JSONObject

data class WorkspaceReplacementState(val replacing: Boolean = false, val fullRestorePaused: Boolean = false,
    val completionId: Int = 0, val result: MutationResult? = null, val notice: String? = null,
    val confirmingFullRestore: Boolean = false) {
    val busy get() = replacing || fullRestorePaused || confirmingFullRestore
}

internal class HandoffReceiptSaveFailure(val request: AgentSystemRequest, val receipt: AgentHandoffReceipt, val message: String)

/** Application graph owns the operation and pending result; UI forms remain Activity-owned. */
class WorkspaceReplacementModel : ViewModel() {
    private val current = MutableStateFlow(WorkspaceReplacementState())
    val state = current.asStateFlow()
    private var mediaBarrierHeld = false
    private var fullPreparation: Deferred<Unit>? = null
    private var fullConfirmation: Deferred<RestoreResult>? = null
    private data class Handoff(val request: AgentSystemRequest, val receiptPending: Boolean = true)
    private val handoffs = mutableStateMapOf<String, Handoff>()
    private val receiptFailures = mutableStateMapOf<String, HandoffReceiptSaveFailure>()
    internal val receiptSaveFailure get() = receiptFailures.values.firstOrNull()

    internal fun bindHandoff(entryKey: String, request: AgentSystemRequest) { handoffs[entryKey] = Handoff(request) }
    internal fun handoff(entryKey: String): AgentSystemRequest? = handoffs[entryKey]?.request
    internal fun releaseHandoff(entryKey: String) { handoffs.remove(entryKey) }
    private fun takeReceiptOwner(entryKey: String): AgentSystemRequest? {
        val handoff = handoffs[entryKey]?.takeIf { it.receiptPending } ?: return null
        handoffs[entryKey] = handoff.copy(receiptPending = false)
        return handoff.request
    }

    internal fun finishHandoff(model: JournalModel, entryKey: String, receipt: AgentHandoffReceipt) {
        val request = takeReceiptOwner(entryKey) ?: return
        viewModelScope.launch {
            val notice = saveHandoffReceipt(model, request, receipt)
            if (notice != null) current.value = current.value.copy(notice = notice)
        }
    }

    internal fun finishWorkspaceHandoff(model: JournalModel, entryKey: String, outcome: AgentWorkspaceOutcome) {
        val request = handoff(entryKey) ?: return
        finishHandoff(model, entryKey, AgentHandoffReceipt.WorkspaceFinished(request.workspaceOperation(), outcome))
    }

    private suspend fun saveHandoffReceipt(model: JournalModel, request: AgentSystemRequest, receipt: AgentHandoffReceipt): String? {
        val saved = model.agent.completeNativeHandoff(request, receipt)
        if (saved.accepted) return null
        val notice = "会话回执未保存：${saved.message}"
        if (saved.status != MutationStatus.save_failed) return notice
        receiptFailures[request.effectId] = HandoffReceiptSaveFailure(request, receipt, notice)
        return null
    }

    internal fun retryHandoffReceipt(model: JournalModel, failure: HandoffReceiptSaveFailure) {
        val effectId = failure.request.effectId
        if (receiptFailures[effectId] !== failure) return
        receiptFailures.remove(effectId)
        viewModelScope.launch {
            val notice = saveHandoffReceipt(model, failure.request, failure.receipt)
            if (notice != null) current.value = current.value.copy(notice = notice)
        }
    }

    suspend fun replaceCore(model: JournalModel, candidate: JSONObject, saveRestorePoint: Boolean,
        handoffEntryKey: String? = null): MutationResult {
        val job = withContext(Dispatchers.Main.immediate) {
            if (current.value.busy) return@withContext null
            val request = handoffEntryKey?.let(::takeReceiptOwner)
            current.value = current.value.copy(replacing = true, result = null, notice = null)
            viewModelScope.async {
                var endResult: MutationResult? = null
                val result = try {
                    model.agent.cancelAllAndJoin()
                    val cleared = withContext(Dispatchers.IO) { model.dayJourneyActions.clearForWorkspaceReplacement() }
                    if (!cleared.accepted) cleared else {
                        val barrier = withContext(Dispatchers.IO) { model.media.beginWorkspaceReplacement() }
                        mediaBarrierHeld = barrier.durable
                        if (!barrier.durable) barrier.result else try {
                            withContext(Dispatchers.IO) { model.actions.replaceWorkspace(candidate, saveRestorePoint) }
                        } finally { endResult = endMediaBarrier(model) }
                    }
                } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "导入无法完成，请重试") }
                val receiptNotice = request?.let {
                    saveHandoffReceipt(model, it, AgentHandoffReceipt.WorkspaceFinished(it.workspaceOperation(),
                        if (result.accepted) AgentWorkspaceOutcome.applied else AgentWorkspaceOutcome.failed))
                }
                val notice = listOfNotNull(endResult?.takeUnless { it.accepted }?.message, receiptNotice)
                    .joinToString("；").ifEmpty { null }
                if (result.accepted) handoffEntryKey?.let(::releaseHandoff)
                current.value = current.value.copy(replacing = result.accepted,
                    completionId = current.value.completionId + 1, result = result, notice = notice)
                result
            }
        } ?: return MutationResult(MutationStatus.invalid_input, "正在替换工作区，请稍候")
        return job.await()
    }

    suspend fun beforeFullRestore(model: JournalModel) {
        val preparation = withContext(Dispatchers.Main.immediate) {
            if (current.value.replacing && !current.value.fullRestorePaused) throw IOException("请先等待当前工作区替换结束")
            fullPreparation?.takeIf { it.isActive || (current.value.fullRestorePaused && mediaBarrierHeld && !it.isCancelled) } ?: run {
                current.value = current.value.copy(fullRestorePaused = true, notice = null)
                viewModelScope.async {
                    model.agent.cancelAllAndJoin()
                    val cleared = withContext(Dispatchers.IO) { model.dayJourneyActions.clearForWorkspaceReplacement() }
                    if (!cleared.accepted) {
                        current.value = current.value.copy(notice = cleared.message)
                        throw IOException(cleared.message)
                    }
                    val barrier = withContext(Dispatchers.IO) { model.media.beginWorkspaceReplacement() }
                    mediaBarrierHeld = barrier.durable
                    if (!barrier.durable) {
                        current.value = current.value.copy(notice = barrier.result.message)
                        throw IOException(barrier.result.message)
                    }
                }.also { fullPreparation = it }
            }
        }
        preparation.await()
    }

    internal suspend fun confirmFullHandoff(model: JournalModel, entryKey: String, previewId: String): RestoreResult {
        val confirmation = withContext(Dispatchers.Main.immediate) {
            if (current.value.confirmingFullRestore) throw IOException("正在恢复，请稍候")
            val request = takeReceiptOwner(entryKey)
            current.value = current.value.copy(confirmingFullRestore = true)
            viewModelScope.async {
                try {
                    val result = try {
                        beforeFullRestore(model)
                        withContext(Dispatchers.IO) { model.backup.confirmFullRestore(previewId) }
                    } catch (failure: IOException) {
                        request?.let { reportFullHandoff(model, it, AgentWorkspaceOutcome.failed) }
                        throw failure
                    }
                    request?.let { reportFullHandoff(model, it,
                        if (result.restored) AgentWorkspaceOutcome.applied else AgentWorkspaceOutcome.failed) }
                    result
                } finally {
                    current.value = current.value.copy(confirmingFullRestore = false)
                }
            }.also { fullConfirmation = it }
        }
        return confirmation.await()
    }

    private suspend fun reportFullHandoff(model: JournalModel, request: AgentSystemRequest, outcome: AgentWorkspaceOutcome) {
        val notice = saveHandoffReceipt(model, request, AgentHandoffReceipt.WorkspaceFinished(request.workspaceOperation(), outcome))
        if (notice != null) current.value = current.value.copy(notice = notice)
    }

    fun fullRestoreCompleted(model: JournalModel) {
        current.value = current.value.copy(replacing = true)
        viewModelScope.launch {
            fullConfirmation?.join()
            fullConfirmation = null
            fullPreparation?.join()
            val ended = endMediaBarrier(model)
            current.value = current.value.copy(completionId = current.value.completionId + 1,
                result = MutationResult(MutationStatus.applied), notice = ended.takeUnless { it.accepted }?.message ?: current.value.notice)
        }
    }

    fun finishFullRestore(model: JournalModel) {
        if (!current.value.fullRestorePaused) return
        current.value = current.value.copy(replacing = true)
        viewModelScope.launch {
            fullConfirmation?.join()
            fullConfirmation = null
            fullPreparation?.join()
            val ended = endMediaBarrier(model)
            current.value = current.value.copy(replacing = false, fullRestorePaused = false,
                notice = ended.takeUnless { it.accepted }?.message ?: current.value.notice)
        }
    }

    private suspend fun endMediaBarrier(model: JournalModel): MutationResult {
        if (!mediaBarrierHeld) return MutationResult(MutationStatus.unchanged)
        return withContext(Dispatchers.IO) { model.media.endWorkspaceReplacement() }.also {
            if (it.accepted) { mediaBarrierHeld = false; fullPreparation = null }
        }
    }
    fun consume(completionId: Int) {
        if (current.value.completionId == completionId && current.value.result != null)
            current.value = current.value.copy(replacing = false, fullRestorePaused = false, result = null)
    }
}

internal fun AgentSystemRequest.workspaceOperation() =
    AgentWorkspaceOperation.valueOf(JSONObject(payloadJson).getString("operation"))

package me.travel.journal.ui.export

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.LongImageOptions
import me.travel.journal.application.*
import me.travel.journal.data.MutationResult
import me.travel.journal.platform.*
import org.json.JSONException

enum class ArtifactPageStage { options, preview, saved, share }
internal enum class ArtifactSystemOperation { document, permission }
internal data class ArtifactSystemRequest(val ticket: String, val operation: ArtifactSystemOperation)

internal fun ArtifactRef.savedValues() = arrayListOf(localId, contentUri, mimeType, displayName)
internal fun Bundle.restoredArtifact(key: String): ArtifactRef? =
    getStringArrayList(key)?.takeIf { it.size == 4 }?.let { ArtifactRef(it[0], it[1], it[2], it[3]) }

data class ArtifactUiState(
    val entryId: String? = null,
    val stage: ArtifactPageStage = ArtifactPageStage.options,
    val choices: ArtifactChoices = ArtifactChoices("", emptyList()),
    val options: LongImageOptions = LongImageOptions(),
    val json: Boolean = false,
    val busy: Boolean = false,
    val generating: Boolean = false,
    val waitingSystem: Boolean = false,
    val artifact: ArtifactRef? = null,
    val result: ArtifactSystemResult? = null,
    val savedDisplayName: String? = null,
    val message: String = "",
)

/** Saves the active file and request so an already-open system panel can return to the same entry. */
class ArtifactUiModel(saved: SavedStateHandle = SavedStateHandle()) : ViewModel() {
    private val restored = saved.get<Bundle>("export")
    private var pending by mutableStateOf(restored?.getString("ticket")?.let { ticket ->
        restored.getString("operation")?.let { ArtifactSystemRequest(ticket, ArtifactSystemOperation.valueOf(it)) }
    })
    private var launchTicket: String? = null
    var state by mutableStateOf(restoreState()); private set
    private var taskVersion = 0
    private var tripId: String? = null
    private var actions: ArtifactActions? = null
    private var recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null
    private var job: Job? = null
    private var shareSource = restored?.getString("shareSource")?.let(ArtifactPageStage::valueOf) ?: ArtifactPageStage.preview
    private var shareResult = restored?.readResult("shareResult")

    init {
        saved.setSavedStateProvider("export") {
            Bundle().apply {
                putString("entry", state.entryId)
                putString("stage", state.stage.name)
                putString("day", state.options.dayId)
                putBoolean("notes", state.options.notes)
                putBoolean("transport", state.options.transport)
                putBoolean("unscheduled", state.options.unscheduled)
                putBoolean("json", state.json)
                putBoolean("busy", state.busy)
                putBoolean("generating", state.generating)
                putString("message", state.message)
                putString("name", state.savedDisplayName)
                putStringArrayList("artifact", state.artifact?.savedValues())
                putString("ticket", pending?.ticket)
                putString("operation", pending?.operation?.name)
                putResult("result", state.result)
                putString("shareSource", shareSource.name)
                putResult("shareResult", shareResult)
            }
        }
    }

    private fun restoreState(): ArtifactUiState {
        val data = restored ?: return ArtifactUiState()
        val entry = data.getString("entry") ?: return ArtifactUiState()
        val artifact = data.restoredArtifact("artifact")
        if (artifact == null) pending = null
        return ArtifactUiState(entryId = entry,
            stage = data.getString("stage")?.let(ArtifactPageStage::valueOf) ?: ArtifactPageStage.options,
            options = LongImageOptions(data.getString("day"), data.getBoolean("notes", true),
                data.getBoolean("transport"), data.getBoolean("unscheduled")),
            json = data.getBoolean("json"), waitingSystem = pending != null, artifact = artifact,
            result = data.readResult("result"), savedDisplayName = data.getString("name"),
            message = when {
                data.getBoolean("generating") -> "生成已中断，请重新生成"
                data.getBoolean("busy") && artifact != null -> "保存已中断，请检查保存位置后重试"
                else -> data.getString("message").orEmpty()
            })
    }

    private fun Bundle.putResult(key: String, result: ArtifactSystemResult?) {
        if (result != null) putStringArrayList(key, arrayListOf(result.status.name, result.message, result.uri.orEmpty()))
    }

    private fun Bundle.readResult(key: String): ArtifactSystemResult? =
        getStringArrayList(key)?.let { ArtifactSystemResult(ArtifactSystemStatus.valueOf(it[0]), it[1], it[2].ifEmpty { null }) }

    val savedResult: ArtifactSystemResult?
        get() = when (state.stage) {
            ArtifactPageStage.saved -> state.result
            ArtifactPageStage.share -> shareResult.takeIf { shareSource == ArtifactPageStage.saved }
            else -> null
        }

    fun open(value: ArtifactActions, entryId: String, selectedTripId: String?, initialDayId: String?) {
        if (isEntry(entryId) && actions != null) return
        if (!isEntry(entryId)) {
            reset()
            state = ArtifactUiState(entryId = entryId, options = LongImageOptions(dayId = initialDayId))
        }
        actions = value; tripId = selectedTripId
        if (state.stage == ArtifactPageStage.options && !locked()) loadChoices(value, selectedTripId)
    }
    private fun loadChoices(value: ArtifactActions, selectedTripId: String?) {
        task {
            val choices = withContext(Dispatchers.IO) { value.choices(selectedTripId) }
            return@task { state = state.copy(choices = choices) }
        }
    }
    fun openPreview(entryId: String, artifact: ArtifactRef, recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null) {
        if (isEntry(entryId) && state.artifact == artifact) {
            this.recordSave = recordSave
            return
        }
        reset()
        this.recordSave = recordSave
        state = ArtifactUiState(entryId = entryId, stage = ArtifactPageStage.preview, artifact = artifact)
    }
    fun isEntry(entryId: String) = state.entryId == entryId
    fun options(value: LongImageOptions) { if (!locked()) state = state.copy(options = value, message = "") }
    fun format(json: Boolean) { if (!locked()) state = state.copy(json = json, message = "") }
    fun adjust() { if (!locked()) {
        state = state.copy(stage = ArtifactPageStage.options, result = null, message = "")
        if (state.choices.tripTitle.isEmpty()) actions?.let { loadChoices(it, tripId) }
    } }
    fun showShare() { if (!locked() && state.artifact != null) {
        shareSource = state.stage
        shareResult = state.result
        state = state.copy(stage = ArtifactPageStage.share, message = "")
    } }
    fun preview() { if (!locked()) state = state.copy(stage = ArtifactPageStage.preview, message = "") }
    fun message(text: String) { state = state.copy(message = text) }
    fun locked() = state.busy || state.waitingSystem

    fun generate(entryId: String) {
        if (!isEntry(entryId) || locked()) return
        val client = actions ?: return
        val input = state.options
        val json = state.json
        val id = tripId
        state = state.copy(generating = true, artifact = null, result = null, savedDisplayName = null, message = "")
        task {
            val artifact = if (json) client.exportWorkspace() else client.renderLongImage(requireNotNull(id), input)
            return@task { state = state.copy(artifact = artifact, stage = ArtifactPageStage.preview) }
        }
    }
    fun cancelGeneration(entryId: String) { if (isEntry(entryId) && state.generating) {
        taskVersion++; job?.cancel()
        state = state.copy(busy = false, generating = false, message = "已取消生成")
    } }

    /** Explicit button only. The returned file snapshot is retained while the picker/permission UI is away. */
    fun beginSystem(entryId: String): ArtifactRef? = beginSystem(entryId, ArtifactSystemOperation.document)
    internal fun beginSystem(entryId: String, operation: ArtifactSystemOperation): ArtifactRef? {
        if (!isEntry(entryId) || locked()) return null
        val artifact = state.artifact ?: return null
        val request = ArtifactSystemRequest("export:${UUID.randomUUID()}", operation)
        pending = request
        launchTicket = request.ticket
        state = state.copy(waitingSystem = true, message = "")
        return artifact
    }
    internal fun systemRequest(entryId: String) = pending.takeIf { isEntry(entryId) }
    internal fun claimLaunch(request: ArtifactSystemRequest): Boolean {
        if (launchTicket != request.ticket) return false
        launchTicket = null
        return true
    }
    fun documentResult(context: Context, entryId: String, uri: Uri?, ticket: String?,
        recorder: ((ArtifactSystemStatus) -> MutationResult)? = recordSave) {
        val artifact = takePending(entryId, ticket, ArtifactSystemOperation.document) ?: return
        val app = context.applicationContext
        task { saveReceipt(app, ArtifactFiles.saveDocument(app, artifact, uri), recorder) }
    }
    fun permissionResult(context: Context, entryId: String, granted: Boolean, ticket: String?,
        recorder: ((ArtifactSystemStatus) -> MutationResult)? = recordSave) {
        val artifact = takePending(entryId, ticket, ArtifactSystemOperation.permission) ?: return
        if (!granted) {
            publish(ArtifactSystemResult(ArtifactSystemStatus.permissionDenied, "未获相册写入权限，可改存到文件位置"))
        } else saveAlbum(context, entryId, artifact, recorder)
    }
    fun cancelSystem(entryId: String) {
        if (!isEntry(entryId)) return
        takePending(entryId)
        publish(ArtifactSystemResult(ArtifactSystemStatus.cancelled, "已取消保存"))
    }
    fun systemLaunchFailed(entryId: String) {
        if (!isEntry(entryId)) return
        takePending(entryId)
        publish(ArtifactSystemResult(ArtifactSystemStatus.failed, "无法打开系统面板，请重试"))
    }
    fun saveAlbum(context: Context, entryId: String, artifact: ArtifactRef? = state.artifact,
        recorder: ((ArtifactSystemStatus) -> MutationResult)? = recordSave) {
        if (!isEntry(entryId) || locked() || artifact == null) return
        val app = context.applicationContext
        task { saveReceipt(app, ArtifactFiles.saveAlbum(app, artifact), recorder) }
    }
    private suspend fun saveReceipt(context: Context, result: ArtifactSystemResult,
        record: ((ArtifactSystemStatus) -> MutationResult)?): () -> Unit {
        val recorded = if (record != null &&
            result.status in setOf(ArtifactSystemStatus.savedToAlbum, ArtifactSystemStatus.savedToFile))
            withContext(Dispatchers.IO) { record(result.status).accepted } else true
        val name = result.uri?.let { uri ->
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.query(Uri.parse(uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                } catch (_: SecurityException) { null }
                  catch (_: IllegalArgumentException) { null }
            }
        }
        return {
            publish(result, name)
            if (!recorded) message("文件已保存，会话记录未更新。")
        }
    }
    fun shareLaunched(entryId: String) { if (isEntry(entryId)) publish(ArtifactSystemResult(ArtifactSystemStatus.launched, "已打开分享面板")) }
    /** True only when the export root closed; nested Back returns to its actual invoking page. */
    fun back(entryId: String): Boolean {
        if (!isEntry(entryId) || locked()) return false
        when (state.stage) {
            ArtifactPageStage.share -> state = state.copy(stage = shareSource, result = shareResult, message = "")
            ArtifactPageStage.preview -> if (actions == null) return close(entryId) else adjust()
            ArtifactPageStage.saved -> preview()
            ArtifactPageStage.options -> return close(entryId)
        }
        return false
    }
    fun close(entryId: String): Boolean {
        if (!isEntry(entryId) || locked()) return false
        reset()
        return true
    }
    /** Root route removal, including reconcile, is different from composition disposal on rotation. */
    fun invalidate(entryId: String) { if (isEntry(entryId)) reset() }
    private fun reset() {
        taskVersion++; job?.cancel(); job = null
        actions = null; recordSave = null; pending = null; launchTicket = null; shareResult = null; tripId = null; state = ArtifactUiState()
    }
    private fun takePending(entryId: String, ticket: String? = pending?.ticket,
        operation: ArtifactSystemOperation? = pending?.operation): ArtifactRef? {
        val request = pending ?: return null
        if (!isEntry(entryId) || request.ticket != ticket || request.operation != operation) return null
        pending = null; launchTicket = null; state = state.copy(waitingSystem = false)
        return state.artifact
    }
    private fun publish(result: ArtifactSystemResult, savedName: String? = state.savedDisplayName) {
        state = state.copy(result = result, message = result.message,
            savedDisplayName = savedName,
            stage = if (result.status in listOf(ArtifactSystemStatus.savedToAlbum, ArtifactSystemStatus.savedToFile)) ArtifactPageStage.saved else state.stage)
    }
    private fun task(work: suspend () -> (() -> Unit)) {
        val entryId = state.entryId ?: return
        val version = ++taskVersion
        fun ownsEntry() = isEntry(entryId) && taskVersion == version
        state = state.copy(busy = true)
        job = viewModelScope.launch {
            try { val commit = work(); if (ownsEntry()) commit() }
            catch (cancelled: CancellationException) { if (ownsEntry()) state = state.copy(message = "已取消生成"); throw cancelled }
            catch (_: IOException) { if (ownsEntry()) publish(ArtifactSystemResult(ArtifactSystemStatus.failed, "文件无法读写，请检查存储位置后重试")) }
            catch (_: SecurityException) { if (ownsEntry()) publish(ArtifactSystemResult(ArtifactSystemStatus.permissionDenied, "没有写入权限，请重新选择文件位置或授权")) }
            catch (_: JSONException) { if (ownsEntry()) publish(ArtifactSystemResult(ArtifactSystemStatus.failed, "行程内容无法读取，请返回检查后重试")) }
            catch (_: IllegalArgumentException) { if (ownsEntry()) publish(ArtifactSystemResult(ArtifactSystemStatus.failed, "内容无法生成，请减少导出范围后重试")) }
            finally { if (ownsEntry()) state = state.copy(busy = false, generating = false) }
        }
    }
}

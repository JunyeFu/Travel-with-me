package me.travel.journal.ui.export

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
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

/** Activity ViewModel retains work/results through rotation; it never launches a system effect. */
class ArtifactUiModel : ViewModel() {
    var state by mutableStateOf(ArtifactUiState()); private set
    private var taskVersion = 0
    private var tripId: String? = null
    private var actions: ArtifactActions? = null
    private var recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null
    private var job: Job? = null
    private var pending: Pair<String, ArtifactRef>? = null
    private var shareSource = ArtifactPageStage.preview
    private var shareResult: ArtifactSystemResult? = null

    val savedResult: ArtifactSystemResult?
        get() = when (state.stage) {
            ArtifactPageStage.saved -> state.result
            ArtifactPageStage.share -> shareResult.takeIf { shareSource == ArtifactPageStage.saved }
            else -> null
        }

    fun open(value: ArtifactActions, entryId: String, selectedTripId: String?, initialDayId: String?) {
        if (isEntry(entryId)) return
        reset()
        actions = value; tripId = selectedTripId
        state = ArtifactUiState(entryId = entryId, options = LongImageOptions(dayId = initialDayId))
        task {
            val choices = withContext(Dispatchers.IO) { value.choices(selectedTripId) }
            return@task { state = state.copy(choices = choices) }
        }
    }
    fun openPreview(entryId: String, artifact: ArtifactRef, recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null) {
        if (isEntry(entryId)) return
        reset()
        this.recordSave = recordSave
        state = ArtifactUiState(entryId = entryId, stage = ArtifactPageStage.preview, artifact = artifact)
    }
    fun isEntry(entryId: String) = state.entryId == entryId
    fun options(value: LongImageOptions) { if (!locked()) state = state.copy(options = value, message = "") }
    fun format(json: Boolean) { if (!locked()) state = state.copy(json = json, message = "") }
    fun adjust() { if (!locked()) state = state.copy(stage = ArtifactPageStage.options, result = null, message = "") }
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
    fun beginSystem(entryId: String): ArtifactRef? {
        if (!isEntry(entryId) || locked()) return null
        val artifact = state.artifact ?: return null
        pending = entryId to artifact
        state = state.copy(waitingSystem = true, message = "")
        return artifact
    }
    fun documentResult(context: Context, entryId: String, uri: Uri?) {
        val artifact = takePending(entryId) ?: return
        val app = context.applicationContext
        task { saveReceipt(app, ArtifactFiles.saveDocument(app, artifact, uri)) }
    }
    fun permissionResult(context: Context, entryId: String, granted: Boolean) {
        val artifact = takePending(entryId) ?: return
        if (!granted) {
            publish(ArtifactSystemResult(ArtifactSystemStatus.permissionDenied, "未获相册写入权限，可改存到文件位置"))
        } else saveAlbum(context, entryId, artifact)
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
    fun saveAlbum(context: Context, entryId: String, artifact: ArtifactRef? = state.artifact) {
        if (!isEntry(entryId) || locked() || artifact == null) return
        val app = context.applicationContext
        task { saveReceipt(app, ArtifactFiles.saveAlbum(app, artifact)) }
    }
    private suspend fun saveReceipt(context: Context, result: ArtifactSystemResult): () -> Unit {
        val record = recordSave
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
        actions = null; recordSave = null; pending = null; shareResult = null; tripId = null; state = ArtifactUiState()
    }
    private fun takePending(entryId: String): ArtifactRef? {
        if (!isEntry(entryId) || pending?.first != entryId) return null
        val artifact = pending?.second
        pending = null; state = state.copy(waitingSystem = false)
        return artifact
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

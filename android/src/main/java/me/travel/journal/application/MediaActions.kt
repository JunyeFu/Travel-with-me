package me.travel.journal.application

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import org.json.JSONException
import org.json.JSONObject

sealed interface MediaTarget {
    data class TripCover(val tripId: String) : MediaTarget
    data class DraftCover(val draftId: String) : MediaTarget
    data class Attachment(val attachmentId: String) : MediaTarget
    data class Avatar(val role: ProfileRole, val nameForNewProfile: String? = null) : MediaTarget
}

data class MediaOwner(val conversationId: String, val runId: String)
data class MediaRequest(val id: String, val target: MediaTarget, val sourceRoute: String, val owner: MediaOwner?) {
    val ratio get() = if (target is MediaTarget.Avatar) CropRatio.Avatar else CropRatio.Cover
}

enum class MediaPhase { AwaitingPhoto, Importing, Editing, PreparingPreview, Preview, Applying, Applied, Prepared, Review }

data class MediaSession(
    val request: MediaRequest,
    val phase: MediaPhase,
    val pickerLaunched: Boolean = false,
    val sourceAssetId: String? = null,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val transform: CropTransform = CropTransform(),
    val previewTransform: CropTransform? = null,
    val resultAssetId: String? = null,
    val message: String = "",
    val workspaceGeneration: String = "initial",
) {
    val geometry get() = CropGeometry(sourceWidth, sourceHeight, request.ratio, transform)
}

sealed interface MediaApplyResult {
    data class Applied(val request: MediaRequest, val assetId: String, val message: String = "") : MediaApplyResult
    /** Draft/attachment consumers receive an asset, never an unrequested formal workspace change. */
    data class Prepared(val request: MediaRequest, val assetId: String, val message: String = "") : MediaApplyResult
    data class Rejected(val result: MutationResult) : MediaApplyResult
}

/** A cleanup error can coexist with durable invalidation. Only durable=true permits workspace replacement. */
data class MediaInvalidationResult(val durable: Boolean, val result: MutationResult)

/** Shared manual/Agent operations. Only the UI launches the photo picker. Render/import/save run on IO. */
class MediaActions(
    directory: File,
    private val assets: AssetStore,
    private val workspace: WorkspaceActions,
    private val presentation: PresentationStore,
    private val profiles: ProfileStore,
) {
    private val directory = File(directory, "media-drafts").apply { mkdirs() }
    private val closedDirectory = File(this.directory, "closed").apply { mkdirs() }
    private val generationFile = File(this.directory, "workspace-generation")
    private val lock = Any()
    private val sessions = mutableMapOf<String, MutableStateFlow<MediaSession?>>()
    private val closed = mutableSetOf<String>()
    private var generation = readGeneration()
    private var replacingWorkspace = false
    private var replacementDurable = false

    fun beginPhotoSelection(target: MediaTarget, sourceRoute: String, owner: MediaOwner? = null): MediaSession = synchronized(lock) {
        val currentGeneration = requireAvailableGeneration()
        val request = MediaRequest(uid(), target, sourceRoute, owner)
        MediaSession(request, MediaPhase.AwaitingPhoto, workspaceGeneration = currentGeneration).also(::persistAndPublish)
    }

    fun beginCoverCrop(tripId: String, sourceAssetId: String, sourceRoute: String, owner: MediaOwner? = null): MediaSession {
        val startedIn = synchronized(lock) { requireAvailableGeneration() }
        val photo = PhotoRaster.decode(assets.file(sourceAssetId))
        try {
            val session = MediaSession(MediaRequest(uid(), MediaTarget.TripCover(tripId), sourceRoute, owner), MediaPhase.Editing,
                sourceAssetId = sourceAssetId, sourceWidth = photo.width, sourceHeight = photo.height, workspaceGeneration = startedIn)
            synchronized(lock) {
                if (requireAvailableGeneration() != startedIn) throw IOException("工作区已更换，请重新选择照片")
                persistAndPublish(session)
            }
            return session
        } finally { photo.recycle() }
    }

    fun state(id: String): StateFlow<MediaSession?> = synchronized(lock) { stateFlow(id).asStateFlow() }
    fun current(id: String): MediaSession? = synchronized(lock) { stateFlow(id).value }

    /** Explicit button action, never called from a restoration effect. */
    fun markPickerLaunched(id: String): MutationResult = synchronized(lock) {
        val session = stateFlow(id).value ?: return@synchronized missing()
        if (session.phase != MediaPhase.AwaitingPhoto) return@synchronized invalid("当前照片流程不能重新选图")
        save(session.copy(pickerLaunched = true, message = ""))
    }

    fun acceptPickedPhoto(id: String, resolver: ContentResolver, uri: Uri): MutationResult {
        val importing = synchronized(lock) {
            val current = stateFlow(id).value ?: return missing()
            if (current.phase != MediaPhase.AwaitingPhoto || !current.pickerLaunched) return missing()
            val next = current.copy(phase = MediaPhase.Importing)
            val saved = save(next)
            if (!saved.accepted) return saved
            next
        }
        val next = try {
            val sourceId = (resolver.openInputStream(uri) ?: throw IOException("照片无法读取"))
                .use(assets::prepare)
            val photo = PhotoRaster.decode(assets.file(sourceId))
            try { importing.copy(phase = MediaPhase.Editing, sourceAssetId = sourceId,
                sourceWidth = photo.width, sourceHeight = photo.height, transform = CropTransform(), message = "") }
            finally { photo.recycle() }
        } catch (_: IOException) { return importFailed(id, "照片暂时无法读取，请重新选择。") }
          catch (_: SecurityException) { return importFailed(id, "照片授权已失效，请重新选择。") }
        return synchronized(lock) {
            if (stateFlow(id).value?.phase != MediaPhase.Importing) missing() else {
                val saved = save(next)
                if (!saved.accepted) publish(next.copy(message = saved.message))
                saved
            }
        }
    }

    private fun importFailed(id: String, message: String): MutationResult = synchronized(lock) {
        val current = stateFlow(id).value ?: return@synchronized missing()
        if (current.phase != MediaPhase.Importing) return@synchronized missing()
        val next = current.copy(phase = MediaPhase.AwaitingPhoto, pickerLaunched = false, message = message)
        val saved = save(next)
        if (!saved.accepted) publish(next.copy(message = saved.message))
        if (!saved.accepted) saved else MutationResult(MutationStatus.invalid_input, message)
    }

    /** Gesture updates stay in memory; persist once on gesture/slider end or lifecycle stop. */
    fun updateCrop(id: String, transform: CropTransform): MutationResult = synchronized(lock) {
        val current = stateFlow(id).value ?: return@synchronized missing()
        if (current.phase !in setOf(MediaPhase.Editing, MediaPhase.Preview, MediaPhase.Review) || !transform.valid())
            return@synchronized invalid("当前取景参数无效")
        val fitted = CropGeometry(current.sourceWidth, current.sourceHeight, current.request.ratio, transform).transform
        publish(current.copy(phase = MediaPhase.Editing, transform = fitted, previewTransform = null, resultAssetId = null, message = ""))
        MutationResult(MutationStatus.applied)
    }

    fun saveDraft(id: String): MutationResult = synchronized(lock) {
        val current = stateFlow(id).value ?: return@synchronized missing()
        val saved = save(current)
        if (!saved.accepted) publish(current.copy(message = saved.message))
        saved
    }

    fun previewCrop(id: String): MutationResult {
        val captured = synchronized(lock) {
            val current = stateFlow(id).value ?: return missing()
            if (current.phase !in setOf(MediaPhase.Editing, MediaPhase.Preview, MediaPhase.Review) || current.sourceAssetId == null)
                return invalid("请先选择照片并调整取景")
            val next = current.copy(phase = MediaPhase.PreparingPreview, message = "")
            val saved = save(next)
            if (!saved.accepted) return saved
            next
        }
        try {
            val source = PhotoRaster.decode(assets.file(captured.sourceAssetId!!))
            val output = try { PhotoRaster.crop(source, captured.geometry) } finally { source.recycle() }
            try {
                return synchronized(lock) {
                    val current = stateFlow(id).value ?: return@synchronized missing()
                    if (current.phase != MediaPhase.PreparingPreview || current.transform != captured.transform) return@synchronized missing()
                    val file = AtomicFile(previewFile(id))
                    val stream = file.startWrite()
                    try {
                        if (!output.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw IOException("图片未生成")
                        file.finishWrite(stream)
                    } catch (error: IOException) { file.failWrite(stream); throw error }
                    val next = current.copy(phase = MediaPhase.Preview, previewTransform = captured.transform)
                    val saved = save(next)
                    if (!saved.accepted) publish(current.copy(phase = MediaPhase.Editing, previewTransform = null, message = saved.message))
                    saved
                }
            } finally { output.recycle() }
        } catch (_: IOException) { return previewFailed(id, "预览暂时无法保存，原图片未修改，请重试。") }
          catch (error: IllegalArgumentException) { return previewFailed(id, error.message ?: "当前取景无法生成，请重新调整。") }
    }

    private fun previewFailed(id: String, message: String): MutationResult = synchronized(lock) {
        val current = stateFlow(id).value ?: return@synchronized missing()
        if (current.phase != MediaPhase.PreparingPreview) return@synchronized missing()
        val next = current.copy(phase = MediaPhase.Editing, previewTransform = null, message = message)
        val saved = save(next)
        if (!saved.accepted) publish(next.copy(message = saved.message))
        if (!saved.accepted) saved else MutationResult(MutationStatus.save_failed, message)
    }

    fun adjustAgain(id: String): MutationResult = synchronized(lock) {
        val current = stateFlow(id).value ?: return@synchronized missing()
        if (current.phase != MediaPhase.Preview) return@synchronized invalid("请先生成预览")
        val next = current.copy(phase = MediaPhase.Editing)
        val saved = save(next)
        if (!saved.accepted) publish(next.copy(message = saved.message))
        saved
    }

    fun sourceBitmap(id: String): Bitmap {
        val source = current(id)?.sourceAssetId ?: throw IOException("照片草稿已失效，请重新选择")
        return PhotoRaster.decode(assets.file(source))
    }
    fun previewBitmap(id: String): Bitmap {
        current(id) ?: throw IOException("图片流程已结束")
        return BitmapFactory.decodeFile(previewFile(id).path) ?: throw IOException("预览文件暂时无法读取，请重新预览")
    }

    fun applyCrop(id: String): MediaApplyResult = synchronized(lock) {
            val current = stateFlow(id).value ?: return@synchronized MediaApplyResult.Rejected(missing())
            if (current.phase != MediaPhase.Preview || current.previewTransform != current.transform)
                return@synchronized MediaApplyResult.Rejected(invalid("取景已变化，请重新预览"))
            // This is a local, bounded PNG. Hold the media lock until it is fixed as a new immutable asset.
            val assetId = try { previewFile(id).inputStream().use(assets::prepare) }
                catch (_: IOException) { return@synchronized MediaApplyResult.Rejected(MutationResult(MutationStatus.save_failed, "图片暂时无法保存，旧图片已保留，请重试。")) }
            val applying = current.copy(phase = MediaPhase.Applying, resultAssetId = assetId)
            val saved = save(applying)
            if (!saved.accepted) return@synchronized MediaApplyResult.Rejected(saved)
            val target = current.request.target
            val mutation = when (target) {
                is MediaTarget.TripCover -> workspace.setCover(target.tripId, assetId)
                is MediaTarget.Avatar -> synchronized(profiles) {
                    val name = profiles.profile(target.role)?.optString("name")?.takeIf { it.isNotBlank() }
                        ?: target.nameForNewProfile?.trim()?.takeIf { it.isNotBlank() }
                    if (name == null) invalid("请先填写该身份的名字，再应用头像") else profiles.update(target.role, name, assetId)
                }
                is MediaTarget.DraftCover, is MediaTarget.Attachment -> MutationResult(MutationStatus.applied)
            }
            if (!mutation.accepted) {
                val next = current.copy(message = mutation.message.ifEmpty { "目标已变更，图片未应用" })
                val restored = save(next)
                if (!restored.accepted) publish(next.copy(message = "图片未应用，取景草稿暂时无法保存，请重试。"))
                return@synchronized MediaApplyResult.Rejected(mutation)
            }
            val prepared = target is MediaTarget.DraftCover || target is MediaTarget.Attachment
            var next = applying.copy(phase = if (prepared) MediaPhase.Prepared else MediaPhase.Applied)
            val finalized = save(next)
            if (!finalized.accepted) {
                next = next.copy(message = "图片已保存，取景记录暂时无法保存；返回后请查看图片。")
                publish(next)
            }
            if (prepared) MediaApplyResult.Prepared(next.request, assetId, next.message)
            else MediaApplyResult.Applied(next.request, assetId, next.message)
    }

    fun removeTripCover(tripId: String): MutationResult = workspace.setCover(tripId, null)

    fun cancel(id: String): MutationResult = invalidateSession(id).result

    /** Route loss/cancel closes the handle before IO. The marker is outside the directory being cleaned. */
    fun invalidateSession(id: String): MediaInvalidationResult = synchronized(lock) {
        val dir = sessionDirectory(id)
        closed.add(id)
        sessions[id]?.value = null
        val marker = File(closedDirectory, id)
        try {
            if (!hasClosedMarker(id)) writeAtomic(marker, "closed")
        } catch (_: IOException) {
            return@synchronized MediaInvalidationResult(false, MutationResult(MutationStatus.save_failed,
                "图片流程已停止，但关闭记录未能保存；请重试关闭，暂不能更换工作区。"))
        }
        val cleaned = !dir.exists() || dir.deleteRecursively()
        MediaInvalidationResult(true, if (cleaned) MutationResult(MutationStatus.applied) else
            MutationResult(MutationStatus.save_failed, "图片流程已结束，临时文件未能清理；旧选图和应用已失效。"))
    }

    /** Call outside Store/Backup locks, before any replacement. Keep the host busy until endWorkspaceReplacement. */
    fun beginWorkspaceReplacement(): MediaInvalidationResult = synchronized(lock) {
        replacingWorkspace = true
        replacementDurable = false
        sessions.values.forEach { it.value = null }
        generation = uid()
        try {
            writeAtomic(generationFile, generation!!)
            replacementDurable = true
            MediaInvalidationResult(true, MutationResult(MutationStatus.applied))
        } catch (_: IOException) {
            MediaInvalidationResult(false, MutationResult(MutationStatus.save_failed,
                "旧图片流程已停止，但失效记录未能保存；工作区尚不能替换，请重试。"))
        }
    }

    /** Also call after an aborted/failed replacement, but only after a durable begin barrier. */
    fun endWorkspaceReplacement(): MutationResult = synchronized(lock) {
        if (!replacingWorkspace) return@synchronized MutationResult(MutationStatus.unchanged)
        if (!replacementDurable || generation != readGeneration()) return@synchronized MutationResult(MutationStatus.save_failed,
            "图片失效记录尚未保存，请先重试关闭旧流程。")
        replacingWorkspace = false
        MutationResult(MutationStatus.applied)
    }

    private fun save(next: MediaSession): MutationResult = try {
        persistAndPublish(next); MutationResult(MutationStatus.applied)
    } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "取景草稿暂时无法保存，旧图片未修改，请重试。") }

    private fun persistAndPublish(next: MediaSession) {
        if (!isActive(next)) throw IOException("图片流程已结束，旧取景不会应用")
        val dir = sessionDirectory(next.request.id).apply { mkdirs() }
        writeAtomic(File(dir, "draft.json"), json(next).toString())
        publish(next)
    }
    private fun publish(next: MediaSession) {
        sessions.getOrPut(next.request.id) { MutableStateFlow(null) }.value = next.takeIf(::isActive)
    }
    private fun stateFlow(id: String): MutableStateFlow<MediaSession?> {
        val dir = sessionDirectory(id)
        val currentGeneration = readGeneration()
        generation = if (replacingWorkspace) generation else currentGeneration
        val denied = replacingWorkspace || currentGeneration == null || !closedDirectory.isDirectory || id in closed || hasClosedMarker(id)
        val flow = sessions.getOrPut(id) {
            val file = File(dir, "draft.json")
            MutableStateFlow(if (denied || (!file.exists() && !File(file.path + ".bak").exists())) null else
                read(file).takeIf { it.workspaceGeneration == currentGeneration })
        }
        if (denied || flow.value?.workspaceGeneration != currentGeneration) flow.value = null
        return flow
    }
    private fun hasClosedMarker(id: String): Boolean = listOf(id, "$id.bak", "$id.new").any { File(closedDirectory, it).exists() }
    private fun isActive(session: MediaSession): Boolean = !replacingWorkspace && closedDirectory.isDirectory &&
        session.request.id !in closed && !hasClosedMarker(session.request.id) && session.workspaceGeneration == readGeneration()
    private fun requireAvailableGeneration(): String {
        if (replacingWorkspace || !closedDirectory.isDirectory) throw IOException("旧图片流程正在关闭，请稍后重新选择")
        return readGeneration()?.also { generation = it } ?: throw IOException("图片流程状态无法读取，请重试关闭旧流程")
    }
    private fun readGeneration(): String? = try {
        // An interrupted/blocked atomic write cannot authorize old drafts on a fresh instance.
        if (File(generationFile.path + ".new").exists()) null
        else if (!generationFile.exists() && !File(generationFile.path + ".bak").exists()) "initial"
        else AtomicFile(generationFile).openRead().bufferedReader().use { it.readText() }.also { require(UUID.fromString(it).toString() == it) }
    } catch (_: IOException) { null }
      catch (_: IllegalArgumentException) { null }
    private fun sessionDirectory(id: String): File {
        require(UUID.fromString(id).toString() == id) { "图片流程已失效" }
        return File(directory, id)
    }
    private fun previewFile(id: String) = File(sessionDirectory(id), "preview.png")

    private fun json(session: MediaSession): JSONObject {
        val target = when (val target = session.request.target) {
            is MediaTarget.TripCover -> obj("kind" to "trip", "id" to target.tripId)
            is MediaTarget.DraftCover -> obj("kind" to "draft", "id" to target.draftId)
            is MediaTarget.Attachment -> obj("kind" to "attachment", "id" to target.attachmentId)
            is MediaTarget.Avatar -> obj("kind" to "avatar", "role" to target.role.name, "nameForNew" to target.nameForNewProfile)
        }
        return obj("formatVersion" to 1, "id" to session.request.id, "target" to target,
            "sourceRoute" to session.request.sourceRoute, "owner" to session.request.owner?.let { obj("conversationId" to it.conversationId, "runId" to it.runId) },
            "phase" to session.phase.name, "pickerLaunched" to session.pickerLaunched,
            "sourceAssetId" to session.sourceAssetId, "sourceWidth" to session.sourceWidth, "sourceHeight" to session.sourceHeight,
            "transform" to transformJson(session.transform), "previewTransform" to session.previewTransform?.let(::transformJson),
            "resultAssetId" to session.resultAssetId, "message" to session.message)
            .put("workspaceGeneration", session.workspaceGeneration)
    }

    private fun read(file: File): MediaSession {
        try {
            val root = AtomicFile(file).openRead().bufferedReader().use { JSONObject(it.readText()) }
            require(root.getInt("formatVersion") == 1)
            require(root.getString("id") == file.parentFile!!.name)
            val target = root.getJSONObject("target").let { target -> when (target.getString("kind")) {
                "trip" -> MediaTarget.TripCover(target.getString("id"))
                "draft" -> MediaTarget.DraftCover(target.getString("id"))
                "attachment" -> MediaTarget.Attachment(target.getString("id"))
                "avatar" -> MediaTarget.Avatar(ProfileRole.valueOf(target.getString("role")), target.opt("nameForNew") as? String)
                else -> throw IllegalArgumentException("图片用途无法识别")
            } }
            val owner = root.optJSONObject("owner")?.let { MediaOwner(it.getString("conversationId"), it.getString("runId")) }
            val request = MediaRequest(root.getString("id"), target, root.getString("sourceRoute"), owner)
            var session = MediaSession(request, MediaPhase.valueOf(root.getString("phase")), root.getBoolean("pickerLaunched"),
                root.opt("sourceAssetId") as? String, root.getInt("sourceWidth"), root.getInt("sourceHeight"),
                readTransform(root.getJSONObject("transform")), root.optJSONObject("previewTransform")?.let(::readTransform),
                root.opt("resultAssetId") as? String, root.optString("message"), root.optString("workspaceGeneration", "initial"))
            if (session.sourceAssetId != null) {
                assets.file(session.sourceAssetId)
                require(session.sourceWidth > 0 && session.sourceHeight > 0)
            }
            if (session.phase in setOf(MediaPhase.Importing, MediaPhase.PreparingPreview)) session = session.copy(
                phase = if (session.sourceAssetId == null) MediaPhase.AwaitingPhoto else MediaPhase.Editing,
                pickerLaunched = false, message = "上次照片处理已中断，可以继续调整或重新选择。")
            if (session.phase == MediaPhase.Applying) {
                val asset = session.resultAssetId
                val applied = when (target) {
                    is MediaTarget.TripCover -> workspace.store.withSnapshot { core ->
                        asset != null && core?.getJSONArray("trips")?.let(::objects)?.any { it.getString("id") == target.tripId } == true &&
                            presentation.cover(target.tripId) == asset
                    }
                    is MediaTarget.Avatar -> asset != null && profiles.profile(target.role)?.optString("avatarAssetId") == asset
                    else -> false
                }
                session = session.copy(phase = if (applied) MediaPhase.Applied else MediaPhase.Review,
                    message = if (applied) "图片已应用" else "上次应用结果待核实，请检查目标图片；不会自动再次应用。")
            }
            return session
        } catch (error: JSONException) { throw IOException("照片草稿无法读取，请返回后重新选择", error) }
          catch (error: IllegalArgumentException) { throw IOException("照片草稿已失效，请返回后重新选择", error) }
    }

    private fun transformJson(transform: CropTransform) = obj("quarterTurns" to transform.quarterTurns, "fineDegrees" to transform.fineDegrees,
        "zoom" to transform.zoom, "focusX" to transform.focusX, "focusY" to transform.focusY)
    private fun readTransform(root: JSONObject) = CropTransform(root.getInt("quarterTurns"), root.getDouble("fineDegrees"), root.getDouble("zoom"),
        root.getDouble("focusX"), root.getDouble("focusY")).also { require(it.valid()) }
    private fun invalid(message: String) = MutationResult(MutationStatus.invalid_input, message)
    private fun missing() = MutationResult(MutationStatus.missing_entity, "原图片流程已结束，结果未应用")
}

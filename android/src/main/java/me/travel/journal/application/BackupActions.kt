package me.travel.journal.application

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.*
import me.travel.journal.data.*
import org.json.JSONException
import org.json.JSONObject

enum class BackupPhase { idle, restoring, recoveryRequired }

data class RestorePreview(
    val id: String,
    val displayName: String,
    val tripTitles: List<String>,
    val assetCount: Int,
    val detailCount: Int,
    val missingAssets: List<String>,
) {
    val canConfirm get() = missingAssets.isEmpty()
}

data class RestoreResult(val restored: Boolean, val message: String, val recoveryRequired: Boolean = false)
data class BackupRecovery(val ready: Boolean, val recovered: Boolean = false, val message: String = "")

/** Local file operations. Call on IO; UI cancels related tasks before confirm, outside storage locks. */
class BackupActions(
    private val directory: File,
    private val workspace: WorkspaceStore,
    private val presentation: PresentationStore,
) {
    private val operationLock = Any()
    private val phaseValue = MutableStateFlow(if (hasPendingRecovery(directory)) BackupPhase.recoveryRequired else BackupPhase.idle)
    val phase = phaseValue.asStateFlow()
    private val resultValue = MutableStateFlow<RestoreResult?>(null)
    val result = resultValue.asStateFlow()
    fun dismissResult() { resultValue.value = null }
    init {
        if (phaseValue.value == BackupPhase.recoveryRequired) workspace.withRestoreLock { presentation.withRestoreLock {
            workspace.requireFullRecovery(); presentation.requireFullRecovery()
        } }
    }

    // The required native interruption test pauses after an actual core write, before the extension write.
    internal var afterCoreWriteForCheck: (() -> Unit)? = null

    fun exportCore(output: OutputStream) = synchronized(operationLock) {
        requireIdle()
        val text = workspace.withSnapshot { core -> export(core ?: throw IOException("请先恢复工作区")) }
        output.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }

    fun exportFullBackup(output: OutputStream) = synchronized(operationLock) {
        requireIdle()
        val snapshot = workspace.withSnapshot { core -> presentation.withSnapshot { extension -> localDocuments(core, extension) } }
        // AssetStore only creates fresh immutable files; no restore deletes or overwrites these references.
        // SAF output can be a cloud provider, so external writes must happen after both store locks are released.
        ZipOutputStream(output).use { writePackage(it, snapshot, presentation.assets::file) }
    }

    fun previewFullRestore(input: InputStream, displayName: String): RestorePreview = synchronized(operationLock) {
        requireIdle()
        val id = uid()
        val stage = staging(directory, id).apply { if (!mkdirs()) throw IOException("无法准备恢复文件") }
        try {
            extract(input, stage)
            File(stage, "source-name.txt").writeText(displayName, Charsets.UTF_8)
            preview(id, stage, readPackage(stage))
        } catch (error: IOException) {
            stage.deleteRecursively()
            throw error
        }
    }

    fun restorePreview(id: String): RestorePreview = synchronized(operationLock) {
        val stage = staging(directory, id)
        preview(id, stage, readPackage(stage))
    }

    fun previewRecoveryPoint(): RestorePreview? = synchronized(operationLock) {
        requireIdle()
        val point = recoveryPoint(directory)
        if (!atomicExists(point)) null else previewFullRestore(AtomicFile(point).openRead(), "上次恢复前的数据")
    }

    fun cancelPreview(id: String) = synchronized(operationLock) {
        // This directory contains only this app's extracted files, never user-selected filesystem paths.
        staging(directory, id).deleteRecursively()
        Unit
    }

    fun confirmFullRestore(id: String): RestoreResult = synchronized(operationLock) {
        requireIdle()
        val stage = staging(directory, id)
        val incoming = readPackage(stage)
        if (incoming.missing.isNotEmpty()) return@synchronized RestoreResult(false, "备份缺少引用图片，请重新选择完整文件")
        phaseValue.value = BackupPhase.restoring
        workspace.withRestoreLock { presentation.withRestoreLock { synchronized(restoreLock) {
            var markerWritten = false
            var committed = false
            try {
                val original = localDocuments(workspace.snapshot(), presentation.snapshot())
                // Only this completed point is referenced by the pending marker; normal edits never use it.
                writeRecoveryPoint(directory, original, presentation.assets::file)
                markerWritten = true
                writeMarker(directory, "pending")
                val installed = installIncomingAssets(incoming, stage)
                workspace.writeFullRestore(installed.coreText)
                afterCoreWriteForCheck?.invoke()
                presentation.writeFullRestore(installed.presentationText)
                verifyInstalled(directory)
                writeMarker(directory, "committed")
                committed = true
                presentation.publishFullRestore(installed.presentationText)
                workspace.publishFullRestore(installed.coreText)
                clearMarker(directory)
                phaseValue.value = BackupPhase.idle
                cancelPreview(id)
                RestoreResult(true, "${installed.core.getJSONArray("trips").length()} 条行程已恢复，封面与详情可读取")
            } catch (error: IOException) {
                if (committed) {
                    // The commit point is durable. Marker cleanup must never reverse a successful restore.
                    phaseValue.value = BackupPhase.idle
                    RestoreResult(true, "数据已恢复，恢复标记将在下次启动时收尾")
                } else if (markerWritten && atomicExists(marker(directory))) rollbackLive()
                else {
                    phaseValue.value = BackupPhase.idle
                    RestoreResult(false, "恢复点暂时无法写入，原数据未替换，请重试。")
                }
            }
        } } }.also { resultValue.value = it }
    }

    /** Retry after failed rollback. UI remains gated until both stores have been reloaded. */
    fun retryRecovery(): BackupRecovery = synchronized(operationLock) {
        phaseValue.value = BackupPhase.restoring
        workspace.withRestoreLock { presentation.withRestoreLock { synchronized(restoreLock) {
            val result = recoverIfInterrupted(directory)
            if (result.ready) try {
                reloadStores()
                return@synchronized result
            } catch (_: IOException) { /* Keep the recovery gate when files cannot be reloaded. */ }
            blockStores()
            if (result.ready) BackupRecovery(false, message = "恢复后的数据暂时无法读取，现有文件已保留，请重试。") else result
        } } }
    }

    private fun rollbackLive(): RestoreResult {
        val result = recoverIfInterrupted(directory)
        if (result.ready) try {
            reloadStores()
            return RestoreResult(false, "恢复未完成，已恢复原来的全部行程、封面与详情")
        } catch (_: IOException) { /* A failed reload must not expose editable partial data. */ }
        blockStores()
        return RestoreResult(false, result.message.ifEmpty { "恢复后的数据暂时无法读取，现有文件已保留，请重试。" }, true)
    }

    private fun reloadStores() {
        val core = readAtomic(File(directory, "workspace.json"))
        val extension = readAtomic(File(directory, "presentation.json"))
        presentation.publishFullRestore(extension)
        workspace.publishFullRestore(core)
        phaseValue.value = BackupPhase.idle
    }

    private fun blockStores() {
        workspace.requireFullRecovery()
        presentation.requireFullRecovery()
        phaseValue.value = BackupPhase.recoveryRequired
    }

    private fun requireIdle() {
        if (phaseValue.value != BackupPhase.idle) throw IOException("请先完成旧数据恢复")
        if (atomicExists(marker(directory))) {
            val recovery = recoverIfInterrupted(directory)
            if (!recovery.ready || atomicExists(marker(directory))) throw IOException("恢复标记尚未处理，请重试恢复旧数据")
        }
    }

    private fun installIncomingAssets(incoming: Documents, stage: File): Documents {
        val extension = JSONObject(incoming.presentationText)
        val ids = incoming.assetIds.associateWith { id ->
            File(stage, "assets/$id").inputStream().use(presentation.assets::prepare)
        }
        val trips = extension.getJSONObject("trips")
        trips.keys().forEach { tripId ->
            val trip = trips.getJSONObject(tripId)
            if (trip.has("coverAssetId")) trip.put("coverAssetId", ids.getValue(trip.getString("coverAssetId")))
        }
        return documents(incoming.core, extension)
    }

    companion object {
        // One application workspace; also serializes startup/manual retry across recreated UI instances.
        // Store-owned restores take workspace -> presentation -> this lock. Startup takes only this lock.
        private val restoreLock = Any()
        private const val FORMAT = "travel-with-me.full-backup"
        // This format carries at most three trip covers plus three JSON documents; ordinary v6 is unchanged.
        private const val MAX_FILES = 6
        private const val MAX_JSON_BYTES = 4L * 1024 * 1024
        private const val MAX_ASSET_BYTES = 64L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 256L * 1024 * 1024
        private fun backupDir(directory: File) = File(directory, "full-backup").apply { mkdirs() }
        private fun marker(directory: File) = File(backupDir(directory), "restore-marker.json")
        private fun recoveryPoint(directory: File) = File(backupDir(directory), "restore-point.zip")
        private fun staging(directory: File, id: String): File {
            if (!validId(id)) throw IOException("恢复预览已失效，请重新选择文件")
            return File(backupDir(directory), "staging/$id")
        }
        private fun validId(id: String) = try { UUID.fromString(id).toString() == id } catch (_: IllegalArgumentException) { false }
        private fun atomicExists(file: File) = file.exists() || File(file.path + ".bak").exists()
        private fun readAtomic(file: File) = AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }

        private data class Documents(
            val core: JSONObject,
            val presentation: JSONObject,
            val assetIds: Set<String>,
            val detailCount: Int,
            val missing: List<String> = emptyList(),
        ) {
            val coreText = export(core)
            val presentationText = presentation.toString()
        }

        private fun localDocuments(core: JSONObject?, extension: JSONObject?): Documents {
            if (core == null || extension == null) throw IOException("工作区或详情无法读取，请先恢复旧数据")
            try {
                val snapshot = JSONObject(extension.toString())
                val valid = objects(core.getJSONArray("trips")).associateBy { it.getString("id") }
                val trips = snapshot.getJSONObject("trips")
                trips.keys().asSequence().toList().forEach { tripId ->
                    val trip = valid[tripId]
                    if (trip == null) trips.remove(tripId) else {
                        val events = (objects(trip.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } +
                            objects(trip.getJSONArray("unscheduled"))).map { it.getString("id") }.toSet()
                        trips.getJSONObject(tripId).optJSONObject("events")?.let { detail ->
                            detail.keys().asSequence().toList().filter { it !in events }.forEach(detail::remove)
                        }
                    }
                }
                return documents(core, snapshot)
            } catch (error: JSONException) { throw IOException("本机详情结构无法读取，原数据未替换", error) }
        }

        private fun documents(core: JSONObject?, extension: JSONObject?): Documents {
            if (core == null || extension == null) throw IOException("工作区或详情无法读取，请先恢复旧数据")
            try {
                val parsed = parse(core.toString())
                require(extension.getInt("formatVersion") == 1) { "详情格式版本不支持" }
                require(extension.keys().asSequence().all { it in setOf("formatVersion", "trips") }) { "详情包含不支持的字段" }
                val coreTrips = objects(parsed.getJSONArray("trips")).associateBy { it.getString("id") }
                val trips = extension.getJSONObject("trips")
                val assets = linkedSetOf<String>()
                var details = 0
                trips.keys().forEach { tripId ->
                    val coreTrip = coreTrips[tripId] ?: throw IOException("详情引用了不存在的行程")
                    val trip = trips.getJSONObject(tripId)
                    require(trip.keys().asSequence().all { it in setOf("coverAssetId", "events") }) { "行程详情字段不支持" }
                    if (trip.has("coverAssetId")) {
                        val id = trip.getString("coverAssetId")
                        require(validId(id)) { "封面图片引用无效" }
                        assets.add(id)
                    }
                    val eventIds = (objects(coreTrip.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } +
                        objects(coreTrip.getJSONArray("unscheduled"))).map { it.getString("id") }.toSet()
                    trip.optJSONObject("events")?.let { events -> events.keys().forEach { eventId ->
                        require(eventId in eventIds) { "详情引用了不存在的活动" }
                        val event = events.getJSONObject(eventId)
                        require(event.keys().asSequence().all { it == "customInfo" }) { "活动详情字段不支持" }
                        val infos = objects(event.getJSONArray("customInfo"))
                        require(infos.map { it.getString("id") }.distinct().size == infos.size) { "自定义详情ID重复" }
                        infos.forEach { info ->
                            require(info.keys().asSequence().toSet() == setOf("id", "iconId", "name", "value")) { "自定义详情字段无效" }
                            for (key in listOf("id", "iconId", "name", "value")) require(info.get(key) is String) { "自定义详情必须为文字" }
                            require(info.getString("id").isNotEmpty() && info.getString("name").isNotBlank()) { "自定义详情名称无效" }
                        }
                        details += infos.size
                    } }
                    require(!trip.has("events") || trip.get("events") is JSONObject) { "详情活动结构无效" }
                }
                return Documents(parsed, JSONObject(extension.toString()), assets, details)
            } catch (error: JSONException) { throw IOException("备份JSON结构无效", error) }
              catch (error: IllegalArgumentException) { throw IOException(error.message ?: "备份内容无效", error) }
        }

        private fun writePackage(zip: ZipOutputStream, snapshot: Documents, asset: (String) -> File) {
            val manifest = obj("format" to FORMAT, "formatVersion" to 1,
                "assets" to org.json.JSONArray(snapshot.assetIds.toList())).toString()
            val texts = linkedMapOf("backup.json" to manifest, "workspace.json" to snapshot.coreText,
                "presentation.json" to snapshot.presentationText).mapValues { it.value.toByteArray(Charsets.UTF_8) }
            if (texts.values.any { it.size > MAX_JSON_BYTES }) throw IOException("完整备份的单份JSON不能超过4MiB")
            val sizes = snapshot.assetIds.map { asset(it).length() }
            if (sizes.any { it > MAX_ASSET_BYTES }) throw IOException("完整备份的单张图片不能超过64MiB")
            if (sizes.sum() + texts.values.sumOf { it.size.toLong() } > MAX_TOTAL_BYTES) throw IOException("完整备份展开后不能超过256MiB")
            texts.forEach { (name, bytes) -> zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() }
            snapshot.assetIds.forEach { id ->
                zip.putNextEntry(ZipEntry("assets/$id"))
                asset(id).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }

        private fun writeRecoveryPoint(directory: File, snapshot: Documents, asset: (String) -> File) {
            val point = AtomicFile(recoveryPoint(directory))
            val stream = point.startWrite()
            try {
                ZipOutputStream(stream).use { zip ->
                    writePackage(zip, snapshot, asset)
                    zip.finish(); zip.flush()
                    point.finishWrite(stream)
                }
            } catch (error: IOException) { point.failWrite(stream); throw error }
        }

        private fun extract(input: InputStream, stage: File) {
            val seen = mutableSetOf<String>()
            var totalBytes = 0L
            var entries = 0
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++entries > MAX_FILES + 1) throw IOException("备份文件数量超出三行程格式范围")
                    val name = entry.name
                    if (entry.isDirectory && name == "assets/") { zip.closeEntry(); continue }
                    val assetName = name.removePrefix("assets/")
                    if (entry.isDirectory || !seen.add(name) || !(name in setOf("backup.json", "workspace.json", "presentation.json") ||
                        (name.startsWith("assets/") && validId(assetName)))) throw IOException("备份包含非法或重复路径")
                    val file = File(stage, name)
                    if (!file.canonicalPath.startsWith(stage.canonicalPath + File.separator)) throw IOException("备份路径越界")
                    file.parentFile!!.mkdirs()
                    val limit = if (name.startsWith("assets/")) MAX_ASSET_BYTES else MAX_JSON_BYTES
                    if (entry.size > limit) throw IOException("备份条目超出支持大小")
                    var fileBytes = 0L
                    file.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count == -1) break
                            fileBytes += count; totalBytes += count
                            if (fileBytes > limit || totalBytes > MAX_TOTAL_BYTES) throw IOException("备份条目或展开体积超出支持大小")
                            output.write(buffer, 0, count)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }

        private fun readPackage(stage: File): Documents {
            try {
                val manifest = JSONObject(File(stage, "backup.json").readText(Charsets.UTF_8))
                require(manifest.getString("format") == FORMAT && manifest.getInt("formatVersion") == 1) { "完整备份格式或版本不支持" }
                require(manifest.keys().asSequence().toSet() == setOf("format", "formatVersion", "assets")) { "完整备份目录结构无效" }
                val core = JSONObject(File(stage, "workspace.json").readText(Charsets.UTF_8))
                require(core.getString("format") == "travel-with-me.workspace" && core.getInt("formatVersion") == 1 && core.getInt("schemaVersion") == 6) { "核心工作区须为v6格式" }
                val snapshot = documents(parse(core.toString()), JSONObject(File(stage, "presentation.json").readText(Charsets.UTF_8)))
                val declared = manifest.getJSONArray("assets")
                val ids = (0 until declared.length()).map { declared.getString(it) }
                require(ids.all(::validId) && ids.distinct().size == ids.size && ids.toSet() == snapshot.assetIds) { "图片目录与详情引用不一致" }
                val present = File(stage, "assets").listFiles().orEmpty().map { it.name }.toSet()
                require(present.all { it in snapshot.assetIds }) { "备份包含未引用图片" }
                return snapshot.copy(missing = ids.filter { !File(stage, "assets/$it").isFile || !File(stage, "assets/$it").canRead() })
            } catch (error: JSONException) { throw IOException("备份JSON结构无效", error) }
              catch (error: IllegalArgumentException) { throw IOException(error.message ?: "备份内容无效", error) }
        }

        private fun preview(id: String, stage: File, data: Documents) = RestorePreview(
            id, File(stage, "source-name.txt").takeIf { it.isFile }?.readText(Charsets.UTF_8) ?: "完整恢复点",
            objects(data.core.getJSONArray("trips")).map { it.title() }, data.assetIds.size, data.detailCount, data.missing,
        )

        private fun writeMarker(directory: File, state: String) =
            writeAtomic(marker(directory), obj("state" to state, "restorePoint" to "restore-point.zip").toString())

        private fun clearMarker(directory: File) { AtomicFile(marker(directory)).delete() }

        private fun verifyInstalled(directory: File) {
            try {
                val installed = documents(parse(readAtomic(File(directory, "workspace.json"))), JSONObject(readAtomic(File(directory, "presentation.json"))))
                val assets = AssetStore(directory)
                installed.assetIds.forEach { id -> assets.file(id).inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (input.read(buffer) != -1) { /* Read each referenced file before publication. */ }
                } }
            } catch (error: JSONException) { throw IOException("恢复数据尚未完整写入", error) }
              catch (error: IllegalArgumentException) { throw IOException("恢复数据无效", error) }
        }

        private fun hasPendingRecovery(directory: File): Boolean = try {
            atomicExists(marker(directory)) && JSONObject(readAtomic(marker(directory))).getString("state") != "committed"
        } catch (_: IOException) { true } catch (_: JSONException) { true }

        /** Invoke before constructing either store. No partially restored state may enter normal UI. */
        @JvmStatic fun recoverIfInterrupted(directory: File): BackupRecovery = synchronized(restoreLock) {
            recoverInterruptedLocked(directory)
        }

        private fun recoverInterruptedLocked(directory: File): BackupRecovery {
            if (!atomicExists(marker(directory))) return BackupRecovery(true)
            var stage: File? = null
            try {
                val pending = JSONObject(readAtomic(marker(directory)))
                require(pending.getString("restorePoint") == "restore-point.zip") { "恢复点位置无效" }
                when (pending.getString("state")) {
                    "pending" -> {
                        stage = staging(directory, uid()).apply { if (!mkdirs()) throw IOException("无法打开完整恢复点") }
                        extract(AtomicFile(recoveryPoint(directory)).openRead(), stage)
                        val original = readPackage(stage)
                        if (original.missing.isNotEmpty()) throw IOException("完整恢复点缺少图片，原文件已保留")
                        val assets = AssetStore(directory)
                        original.assetIds.forEach { id ->
                            // Incoming assets always use fresh IDs, so existing original/profile files are untouched.
                            if (!assets.file(id).isFile) {
                                val file = AtomicFile(assets.file(id))
                                val stream = file.startWrite()
                                try {
                                    File(stage, "assets/$id").inputStream().use { it.copyTo(stream) }
                                    file.finishWrite(stream)
                                } catch (error: IOException) { file.failWrite(stream); throw error }
                            }
                        }
                        writeAtomic(File(directory, "workspace.json"), original.coreText)
                        writeAtomic(File(directory, "presentation.json"), original.presentationText)
                        verifyInstalled(directory)
                        writeMarker(directory, "committed")
                    }
                    "committed" -> {
                        verifyInstalled(directory)
                    }
                    else -> throw IOException("完整恢复状态无法识别，原文件已保留")
                }
                clearMarker(directory)
                return BackupRecovery(true, true, "完整数据已恢复")
            } catch (_: IOException) { return BackupRecovery(false, message = "恢复点暂时无法读取或写入，现有数据已保留，请重试。") }
              catch (_: JSONException) { return BackupRecovery(false, message = "恢复点内容无法读取，现有数据已保留，请重试。") }
              catch (_: IllegalArgumentException) { return BackupRecovery(false, message = "恢复点内容无效，现有数据已保留，请重试。") }
            finally { stage?.deleteRecursively() }
        }
    }
}

package me.travel.journal.repairs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import org.json.JSONArray
import org.json.JSONObject

object WarmBackupChecks {
    private data class Fixture(val dir: File, val core: WorkspaceStore, val presentation: PresentationStore) {
        val backup = BackupActions(dir, core, presentation)
    }

    private fun png(color: Int): ByteArray = ByteArrayOutputStream().also { output ->
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        bitmap.recycle()
    }.toByteArray()

    private fun fixture(dir: File, prefix: String, count: Int): Fixture {
        dir.mkdirs()
        val trips = JSONArray()
        repeat(count) { index ->
            val trip = trip("$prefix${index + 1}", "北京")
            trip.getJSONArray("days").getJSONObject(0).getJSONArray("events")
                .put(obj("id" to "event-$index", "title" to "活动${index + 1}", "note" to "协议合成数据"))
            trips.put(trip)
        }
        val initial = obj("trips" to trips, "activeTripId" to if (count == 0) JSONObject.NULL else trips.getJSONObject(0).getString("id"))
        val file = File(dir, "workspace.json")
        writeAtomic(file, export(initial))
        val core = WorkspaceStore(file, File(dir, "restore.json")) { error("must load current workspace") }
        val assets = AssetStore(dir)
        val presentation = PresentationStore(dir, assets)
        repeat(count) { index ->
            val tripId = trips.getJSONObject(index).getString("id")
            val asset = assets.prepare(png(if (index % 2 == 0) Color.RED else Color.BLUE).inputStream())
            check(presentation.setCover(tripId, asset).accepted)
            check(presentation.upsertCustomInfo(tripId, "event-$index", CustomInfo("detail-$index", "ticket", "门票", "合成预约$index")).accepted)
        }
        return Fixture(dir, core, presentation)
    }

    private fun archive(fixture: Fixture) = ByteArrayOutputStream().also { fixture.backup.exportFullBackup(it) }.toByteArray()
    private fun entries(bytes: ByteArray): LinkedHashMap<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes(); zip.closeEntry()
            }
        }
        return entries
    }
    private fun packageBytes(entries: Map<String, ByteArray>) = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip -> entries.forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name)); zip.write(content); zip.closeEntry()
        } }
    }.toByteArray()

    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: Any = "isolated native backup data") {
            results.put(obj("id" to "M03-$id", "passed" to passed, "observed" to observed))
        }
        val root = File(context.filesDir, "qa-backup-${uid()}").apply { mkdirs() }
        val source = fixture(File(root, "source"), "源行程", 2)
        val ids = source.presentation.referencedAssets().toList()
        val sourceProfiles = ProfileStore(source.dir, source.presentation.assets)
        check(sourceProfiles.update(ProfileRole.user, "不进包的个人资料", ids.first()).accepted)
        File(source.dir, "credentials-synthetic.txt").writeText("不进包的合成凭据")
        File(source.dir, "conversation-synthetic.txt").writeText("不进包的合成会话")
        val bytes = archive(source)
        val packageEntries = entries(bytes)
        record("snapshot-known-files-only", packageEntries.keys == setOf("backup.json", "workspace.json", "presentation.json") + ids.map { "assets/$it" } &&
            !packageEntries.values.take(3).any { it.toString(Charsets.UTF_8).contains("不进包") })
        val exportedCore = JSONObject(packageEntries.getValue("workspace.json").toString(Charsets.UTF_8))
        val exportedPresentation = JSONObject(packageEntries.getValue("presentation.json").toString(Charsets.UTF_8))
        record("snapshot-two-trips-details-assets", exportedCore.getInt("schemaVersion") == 6 && parse(exportedCore.toString()).getJSONArray("trips").length() == 2 &&
            exportedPresentation.getJSONObject("trips").length() == 2 && ids.all { packageEntries.getValue("assets/$it").isNotEmpty() })
        val coreBytes = ByteArrayOutputStream().also { source.backup.exportCore(it) }.toByteArray()
        record("ordinary-v6-format", JSONObject(coreBytes.toString(Charsets.UTF_8)).getInt("schemaVersion") == 6 &&
            !coreBytes.toString(Charsets.UTF_8).contains("coverAssetId") && parse(coreBytes.toString(Charsets.UTF_8)).getJSONArray("trips").length() == 2)

        val target = fixture(File(root, "clean-target"), "空", 0)
        // Deliberately collide a package asset ID with a destination profile asset, using different pixels.
        val avatar = AtomicFile(target.presentation.assets.file(ids.first()))
        val avatarBytes = png(Color.GREEN)
        avatar.startWrite().let { stream -> stream.write(avatarBytes); avatar.finishWrite(stream) }
        val profiles = ProfileStore(target.dir, target.presentation.assets)
        profiles.update(ProfileRole.user, "目标用户", ids.first())
        val oldProfile = File(target.dir, "profiles.json").readText()
        val oldCore = target.core.raw.value
        val oldPresentation = target.presentation.raw.value
        val preview = target.backup.previewFullRestore(bytes.inputStream(), "双行程完整备份.zip")
        record("preview-no-official-write", preview.canConfirm && preview.tripTitles == listOf("源行程1", "源行程2") && preview.assetCount == 2 && preview.detailCount == 2 &&
            target.core.raw.value == oldCore && target.presentation.raw.value == oldPresentation)
        target.backup.cancelPreview(preview.id)
        val cancelledRejected = try { target.backup.confirmFullRestore(preview.id); false } catch (_: IOException) { true }
        record("cancel-no-replace", cancelledRejected && target.core.raw.value == oldCore && target.presentation.raw.value == oldPresentation &&
            !File(target.dir, "full-backup/staging/${preview.id}").exists())

        val missingEntries = LinkedHashMap(packageEntries).apply { remove("assets/${ids.first()}") }
        val missing = target.backup.previewFullRestore(packageBytes(missingEntries).inputStream(), "缺少图片.zip")
        record("missing-asset-blocks-confirm", !missing.canConfirm && missing.missingAssets == listOf(ids.first()) &&
            !target.backup.confirmFullRestore(missing.id).restored && target.core.raw.value == oldCore)
        target.backup.cancelPreview(missing.id)
        fun rejects(entries: Map<String, ByteArray>): Boolean = try {
            target.backup.previewFullRestore(packageBytes(entries).inputStream(), "非法文件.zip"); false
        } catch (_: IOException) { true }
        record("unsafe-path-rejected", rejects(LinkedHashMap(packageEntries).apply { put("../outside.txt", byteArrayOf(1)) }) &&
            rejects(LinkedHashMap(packageEntries).apply { put("assets/../../outside.txt", byteArrayOf(1)) }) && !File(target.dir, "outside.txt").exists())
        record("foreign-file-rejected", rejects(LinkedHashMap(packageEntries).apply { put("profiles.json", "{}".toByteArray()) }))
        record("unsupported-version-rejected", rejects(LinkedHashMap(packageEntries).apply {
            put("backup.json", JSONObject(packageEntries.getValue("backup.json").toString(Charsets.UTF_8)).put("formatVersion", 2).toString().toByteArray())
        }))
        val invalidReference = JSONObject(exportedPresentation.toString())
        invalidReference.getJSONObject("trips").put("absent-trip", JSONObject())
        record("extension-entity-rejected", rejects(LinkedHashMap(packageEntries).apply { put("presentation.json", invalidReference.toString().toByteArray()) }) &&
            target.core.raw.value == oldCore && target.presentation.raw.value == oldPresentation)
        val tooLarge = LinkedHashMap(packageEntries).apply { put("workspace.json", ByteArray(4 * 1024 * 1024 + 1) { 32 }) }
        val bounded = try { target.backup.previewFullRestore(packageBytes(tooLarge).inputStream(), "超大JSON.zip"); false }
            catch (error: IOException) { error.message.orEmpty().contains("超出") }
        record("compressed-json-expansion-bounded", bounded && target.core.raw.value == oldCore)

        val orphan = fixture(File(root, "orphan"), "仍在使用", 1)
        val orphanTrip = orphan.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id")
        orphan.presentation.setCover("deleted-trip", orphan.presentation.referencedAssets().single())
        orphan.core.mutate { it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).put("events", JSONArray()); MutationStatus.applied }
        val orphanRaw = orphan.presentation.raw.value
        val orphanArchive = archive(orphan)
        val orphanUnchanged = orphan.presentation.raw.value == orphanRaw
        val pruned = JSONObject(entries(orphanArchive).getValue("presentation.json").toString(Charsets.UTF_8)).getJSONObject("trips")
        val orphanImport = orphan.backup.previewFullRestore(bytes.inputStream(), "完整包.zip")
        val orphanRestored = orphan.backup.confirmFullRestore(orphanImport.id)
        record("local-orphans-do-not-block-backup-or-old-point", !pruned.has("deleted-trip") &&
            pruned.getJSONObject(orphanTrip).getJSONObject("events").length() == 0 && orphanUnchanged && orphanRaw!!.contains("deleted-trip") && orphanRestored.restored &&
            orphan.backup.previewRecoveryPoint()?.tripTitles == listOf("仍在使用1"))

        val slow = fixture(File(root, "slow-output"), "快照", 1)
        val slowTripId = slow.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id")
        val outputBytes = ByteArrayOutputStream()
        val editFinished = CountDownLatch(1)
        var editedDuringWrite = false
        var firstWrite = true
        val externalOutput = object : OutputStream() {
            private fun editOnFirstWrite() {
                if (!firstWrite) return
                firstWrite = false
                thread {
                    try {
                        slow.core.mutate { it.getJSONArray("trips").getJSONObject(0).put("title", "写出期间已修改"); MutationStatus.applied }
                        slow.presentation.upsertCustomInfo(slowTripId, "event-0", CustomInfo("detail-0", "ticket", "门票", "写出期间新详情"))
                    } finally { editFinished.countDown() }
                }
                editedDuringWrite = editFinished.await(5, TimeUnit.SECONDS)
            }
            override fun write(value: Int) { editOnFirstWrite(); outputBytes.write(value) }
            override fun write(buffer: ByteArray, offset: Int, length: Int) { editOnFirstWrite(); outputBytes.write(buffer, offset, length) }
        }
        slow.backup.exportFullBackup(externalOutput)
        val frozen = entries(outputBytes.toByteArray())
        val frozenCore = parse(frozen.getValue("workspace.json").toString(Charsets.UTF_8))
        val frozenExtension = JSONObject(frozen.getValue("presentation.json").toString(Charsets.UTF_8))
        record("external-output-unlocked-with-consistent-snapshot", editedDuringWrite &&
            frozenCore.getJSONArray("trips").getJSONObject(0).title() == "快照1" &&
            frozenExtension.getJSONObject("trips").getJSONObject(slowTripId).getJSONObject("events").getJSONObject("event-0")
                .getJSONArray("customInfo").getJSONObject(0).getString("value") == "合成预约0" &&
            slow.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).title() == "写出期间已修改")

        val ready = target.backup.previewFullRestore(bytes.inputStream(), "完整包.zip")
        val imported = target.backup.confirmFullRestore(ready.id)
        val importedIds = target.presentation.referencedAssets()
        record("clean-storage-full-restore", imported.restored && target.core.snapshot()!!.getJSONArray("trips").length() == 2 && importedIds.size == 2 &&
            importedIds.all { id -> BitmapFactory.decodeFile(target.presentation.assets.file(id).path)?.let { it.recycle(); true } == true } &&
            objects(target.core.snapshot()!!.getJSONArray("trips")).mapIndexed { index, trip -> target.presentation.customInfo(trip.getString("id"), "event-$index").single().getString("value") }.toSet() == setOf("合成预约0", "合成预约1"))
        record("profile-collision-preserved", importedIds.none { it in ids } && File(target.dir, "profiles.json").readText() == oldProfile &&
            target.presentation.assets.file(ids.first()).readBytes().contentEquals(avatarBytes))
        val reopened = Fixture(target.dir,
            WorkspaceStore(target.core.file, target.core.restoreFile) { error("must reopen restored data") }, PresentationStore(target.dir, AssetStore(target.dir)))
        record("reopen-consistent", BackupActions.recoverIfInterrupted(target.dir).ready && reopened.core.snapshot()!!.getJSONArray("trips").length() == 2 && reopened.presentation.referencedAssets() == importedIds)
        val point = target.backup.previewRecoveryPoint()!!
        record("complete-old-point-available", point.canConfirm && point.tripTitles.isEmpty())
        val restoredOld = target.backup.confirmFullRestore(point.id)
        record("point-confirm-only", restoredOld.restored && target.core.snapshot()!!.getJSONArray("trips").length() == 0 &&
            File(target.dir, "profiles.json").readText() == oldProfile && target.presentation.assets.file(ids.first()).readBytes().contentEquals(avatarBytes))

        val failing = fixture(File(root, "io-failure"), "旧行程", 1)
        val beforeFailureCore = failing.core.raw.value
        val beforeFailurePresentation = failing.presentation.raw.value
        val originalIds = failing.presentation.referencedAssets()
        val failPreview = failing.backup.previewFullRestore(bytes.inputStream(), "待恢复包.zip")
        val blocker = File(failing.presentation.file.path + ".new")
        failing.backup.afterCoreWriteForCheck = { check(blocker.mkdirs()) }
        val failed = failing.backup.confirmFullRestore(failPreview.id)
        record("actual-io-failure-no-half-publication", !failed.restored && failed.recoveryRequired &&
            failed.message.isNotBlank() && !failed.message.contains(context.filesDir.absolutePath) &&
            failing.core.raw.value == beforeFailureCore && failing.presentation.raw.value == beforeFailurePresentation &&
            failing.backup.phase.value == BackupPhase.recoveryRequired &&
            !failing.core.mutate { it.put("activeTripId", "must-not-write"); MutationStatus.applied }.accepted,
            "presentation.json.new is an actual directory blocking AtomicFile; core already written")
        check(blocker.renameTo(File(failing.dir, "io-failure-blocker")))
        failing.backup.afterCoreWriteForCheck = null
        val rollback = failing.backup.retryRecovery()
        record("actual-io-retry-restores-complete-old-data", rollback.ready && failing.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).title() == "旧行程1" &&
            failing.presentation.referencedAssets() == originalIds && failing.presentation.customInfo(
                failing.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id"), "event-0").single().getString("value") == "合成预约0" &&
            !File(failing.dir, "full-backup/restore-marker.json").exists())

        val serial = fixture(File(root, "serial-recovery"), "串行旧数据", 1)
        val serialPreview = serial.backup.previewFullRestore(bytes.inputStream(), "串行恢复包.zip")
        val retryStarted = CountDownLatch(1)
        val retryFinished = CountDownLatch(1)
        var concurrentRetry: BackupRecovery? = null
        var enteredDuringCommit = false
        serial.backup.afterCoreWriteForCheck = {
            thread {
                retryStarted.countDown()
                try { concurrentRetry = BackupActions.recoverIfInterrupted(serial.dir) }
                finally { retryFinished.countDown() }
            }
            check(retryStarted.await(5, TimeUnit.SECONDS))
            enteredDuringCommit = retryFinished.await(100, TimeUnit.MILLISECONDS)
        }
        val serialResult = serial.backup.confirmFullRestore(serialPreview.id)
        val retryCompleted = retryFinished.await(5, TimeUnit.SECONDS)
        record("startup-manual-retry-serialized-with-commit", !enteredDuringCommit && retryCompleted &&
            concurrentRetry?.ready == true && concurrentRetry?.recovered == false && serialResult.restored &&
            serial.core.snapshot()!!.getJSONArray("trips").length() == 2 && serial.presentation.referencedAssets().size == 2,
            "concurrent static recovery waits while the core-to-presentation commit holds its process lock")

        // A retained package for the integration window's second-install/UI check, using only synthetic data.
        val handoff = File(context.filesDir, "qa-backup-handoff").apply { mkdirs() }
        File(handoff, "complete.zip").writeBytes(bytes)
        writeAtomic(File(handoff, "summary.json"), obj("trips" to 2, "assets" to 2, "details" to 2, "source" to "WarmBackupChecks").toString())
        return results
    }

    /** Run separately; integration waits for the signal, then force-stops the process. It intentionally does not return. */
    @JvmStatic fun pauseAfterCoreWrite(context: Context) {
        val root = File(context.filesDir, "qa-backup-crash-${uid()}").apply { mkdirs() }
        val original = fixture(File(root, "target"), "中断前", 1)
        val incoming = fixture(File(root, "source"), "新包", 2)
        val preview = original.backup.previewFullRestore(archive(incoming).inputStream(), "杀进程验收包.zip")
        val handoff = File(context.filesDir, "qa-backup-handoff").apply { mkdirs() }
        writeAtomic(File(handoff, "crash.json"), obj("directory" to original.dir.name, "root" to root.name,
            "oldTripId" to original.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id"),
            "oldCover" to original.presentation.referencedAssets().single()).toString())
        original.backup.afterCoreWriteForCheck = {
            writeAtomic(File(handoff, "paused.json"), obj("root" to root.name, "phase" to "after-core-before-presentation").toString())
            CountDownLatch(1).await()
        }
        original.backup.confirmFullRestore(preview.id)
        error("process-death fixture must be stopped by integration")
    }

    /** Must run in a newly opened process, before constructing the fixture stores. */
    @JvmStatic fun reopenAfterProcessDeath(context: Context): JSONArray {
        val handoff = File(context.filesDir, "qa-backup-handoff")
        val expected = JSONObject(File(handoff, "crash.json").readText())
        val root = File(context.filesDir, expected.getString("root"))
        val directory = File(root, expected.getString("directory"))
        val marker = File(directory, "full-backup/restore-marker.json")
        val wasPending = JSONObject(marker.readText()).getString("state") == "pending"
        val result = BackupActions.recoverIfInterrupted(directory)
        val core = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { error("must restore old data first") }
        val presentation = PresentationStore(directory, AssetStore(directory))
        val trip = core.snapshot()?.getJSONArray("trips")?.optJSONObject(0)
        return JSONArray().put(obj("id" to "M03-process-death-pending-observed", "passed" to wasPending))
            .put(obj("id" to "M03-process-death-old-consistency", "passed" to (result.ready && result.recovered &&
                core.snapshot()?.getJSONArray("trips")?.length() == 1 && trip?.getString("id") == expected.getString("oldTripId") &&
                trip?.title() == "中断前1" && presentation.cover(expected.getString("oldTripId")) == expected.getString("oldCover") &&
                BitmapFactory.decodeFile(presentation.assets.file(expected.getString("oldCover")).path)?.let { it.recycle(); true } == true &&
                presentation.customInfo(expected.getString("oldTripId"), "event-0").single().getString("value") == "合成预约0" && !marker.exists())))
    }
}

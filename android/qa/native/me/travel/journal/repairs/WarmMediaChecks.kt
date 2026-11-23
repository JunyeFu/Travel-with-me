package me.travel.journal.repairs

import android.app.Instrumentation
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.system.Os
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.ViewModelProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.ui.media.MediaPage
import me.travel.journal.ui.media.MediaPreviewLabels
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import me.travel.journal.ui.theme.WarmTheme
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.cos
import kotlin.math.sin

/** Runs without Android; the native entry added below also runs these exact geometry checks. */
object CropGeometryChecks {
    @JvmStatic fun run(): Map<String, Boolean> {
        val result = linkedMapOf<String, Boolean>()
        var covered = true
        var inverse = true
        var uniform = true
        var size = true
        for ((width, height) in listOf(1200 to 800, 800 to 1200, 2000 to 300, 300 to 2000)) {
            for (ratio in CropRatio.entries) for (quarter in 0..3) for (fine in listOf(-45.0, 0.0, 27.5, 45.0)) {
                for (zoom in listOf(1.0, 1.7, 8.0)) for (focus in listOf(-2.0, .5, 3.0)) {
                    val crop = CropGeometry(width, height, ratio, CropTransform(quarter, fine, zoom, focus, 1 - focus))
                    for ((x, y) in listOf(0.0 to 0.0, ratio.value to 0.0, 0.0 to 1.0, ratio.value to 1.0)) {
                        val point = crop.frameToSource(x, y)
                        covered = covered && point.x >= -1e-7 && point.y >= -1e-7 && point.x <= width + 1e-7 && point.y <= height + 1e-7
                        val roundTrip = crop.sourceToFrame(point.x, point.y)
                        inverse = inverse && abs(roundTrip.x - x) < 1e-7 && abs(roundTrip.y - y) < 1e-7
                    }
                    val m = crop.matrix(360.0, 360.0 / ratio.value)
                    uniform = uniform && abs(m[0] * m[1] + m[3] * m[4]) < 1e-5 &&
                        abs(m[0] * m[0] + m[3] * m[3] - m[1] * m[1] - m[4] * m[4]) < 1e-5
                    val (outW, outH) = crop.outputSize()
                    size = size && outW * ratio.height == outH * ratio.width && outW <= (if (ratio == CropRatio.Cover) 1440 else 512) &&
                        crop.scale * outH <= 1.0 + 1e-7
                }
            }
        }
        result["M01-inverse-corners-covered"] = covered
        result["M01-source-frame-round-trip"] = inverse
        result["M01-uniform-scale-no-stretch"] = uniform
        result["M01-exact-aspect-no-upscale"] = size
        val original = CropGeometry(1200, 900, CropRatio.Cover, CropTransform(0, 20.0, 2.0, .5, .5))
        val panned = original.pan(.08, -.03)
        val centerBefore = original.frameToSource(CropRatio.Cover.value / 2, .5)
        val centerAfter = CropGeometry(1200, 900, CropRatio.Cover, panned).frameToSource(CropRatio.Cover.value / 2, .5)
        result["M01-pan-uses-source-axes"] = centerAfter != centerBefore
        val anchor = original.frameToSource(.6 * CropRatio.Cover.value, .45)
        val zoomed = CropGeometry(1200, 900, CropRatio.Cover, original.zoom(1.2, .6, .45))
        val anchored = zoomed.frameToSource(.6 * CropRatio.Cover.value, .45)
        result["M01-pinch-anchor-retained"] = abs(anchor.x - anchored.x) < 1e-7 && abs(anchor.y - anchored.y) < 1e-7
        val combined = CropGeometry(1200, 900, CropRatio.Cover, original.gesture(.02, -.01, 1.1, 11.0, .6, .45))
        val gestureAnchor = combined.frameToSource(.62 * CropRatio.Cover.value, .44)
        result["M01-combined-gesture-anchor"] = abs(anchor.x - gestureAnchor.x) < 1e-7 && abs(anchor.y - gestureAnchor.y) < 1e-7
        val expected = listOf(listOf(0, 1, 2, 3), listOf(1, 0, 3, 2), listOf(3, 2, 1, 0), listOf(2, 3, 0, 1),
            listOf(0, 2, 1, 3), listOf(2, 0, 3, 1), listOf(3, 1, 2, 0), listOf(1, 3, 0, 2))
        var orientations = true
        for (orientation in 1..8) {
            val matrix = exifMatrix(orientation, 100, 60)
            val output = MutableList(4) { -1 }
            for ((index, point) in listOf(25.0 to 15.0, 75.0 to 15.0, 25.0 to 45.0, 75.0 to 45.0).withIndex()) {
                val x = matrix[0] * point.first + matrix[1] * point.second + matrix[2]
                val y = matrix[3] * point.first + matrix[4] * point.second + matrix[5]
                val w = if (orientation >= 5) 60 else 100
                val h = if (orientation >= 5) 100 else 60
                output[(if (y >= h / 2.0) 2 else 0) + if (x >= w / 2.0) 1 else 0] = index
            }
            orientations = orientations && output == expected[orientation - 1]
        }
        result["M01-eight-exif-directions"] = orientations
        return result
    }

    @JvmStatic fun main(args: Array<String>) {
        val results = run()
        results.forEach { (id, passed) -> println("$id: $passed") }
        check(results.values.all { it }) { "Crop geometry checks failed" }
        println("${results.size}/${results.size} pure geometry checks passed; no device or picker operated")
    }
}

object WarmMediaChecks {
    private val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
    private val expectedCorners = listOf(listOf(0, 1, 2, 3), listOf(1, 0, 3, 2), listOf(3, 2, 1, 0), listOf(2, 3, 0, 1),
        listOf(0, 2, 1, 3), listOf(2, 0, 3, 1), listOf(3, 1, 2, 0), listOf(1, 3, 0, 2))

    private fun pattern(width: Int = 360, height: Int = 280) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { image ->
        val canvas = Canvas(image)
        for (index in 0..3) {
            val left = if (index % 2 == 0) 0f else width / 2f
            val top = if (index < 2) 0f else height / 2f
            canvas.drawRect(left, top, left + width / 2f, top + height / 2f, Paint().apply { color = colors[index] })
        }
    }
    private fun bytes(bitmap: Bitmap, format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG) = ByteArrayOutputStream().also {
        check(bitmap.compress(format, 100, it))
    }.toByteArray()
    private fun near(a: Int, b: Int) = abs(Color.red(a) - Color.red(b)) < 24 && abs(Color.green(a) - Color.green(b)) < 24 && abs(Color.blue(a) - Color.blue(b)) < 24
    private fun exifFile(dir: File, orientation: Int): File {
        val bitmap = pattern()
        val file = File(dir, "orientation-$orientation.jpg")
        try { file.writeBytes(bytes(bitmap, Bitmap.CompressFormat.JPEG)) } finally { bitmap.recycle() }
        ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString()); saveAttributes() }
        return file
    }

    private data class Fixture(val dir: File, val assets: AssetStore, val core: WorkspaceStore, val presentation: PresentationStore,
        val profiles: ProfileStore, val workspace: WorkspaceActions) {
        val media = MediaActions(dir, assets, workspace, presentation, profiles)
    }
    private fun fixture(dir: File): Fixture {
        dir.mkdirs()
        val a = trip("媒体行程A", "北京")
        val b = trip("媒体行程B", "杭州")
        val file = File(dir, "workspace.json")
        writeAtomic(file, export(obj("trips" to JSONArray().put(a).put(b), "activeTripId" to a.getString("id"))))
        val core = WorkspaceStore(file, File(dir, "restore.json")) { error("must load fixture") }
        val assets = AssetStore(dir)
        val presentation = PresentationStore(dir, assets)
        val image = pattern()
        val old = try { assets.prepare(bytes(image).inputStream()) } finally { image.recycle() }
        presentation.setCover(a.getString("id"), old)
        presentation.setCover(b.getString("id"), old)
        val profiles = ProfileStore(dir, assets)
        profiles.update(ProfileRole.user, "原用户", old)
        profiles.update(ProfileRole.assistant, "原助手", old)
        return Fixture(dir, assets, core, presentation, profiles, WorkspaceActions(core, presentation))
    }

    /** Keep seed and real Root/picker handoff in one Instrumentation; never replace the Root content. */
    @JvmStatic fun draftCoverUi(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val results = JSONArray()
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        try {
            val seed = WarmExploreChecks.prepareLibraryUi(instrumentation)
            check(seed.length() == 4 && (0 until seed.length()).all { seed.getJSONObject(it).getBoolean("passed") })
            for (index in 0 until seed.length()) results.put(seed.getJSONObject(index))
            val activity = checkNotNull(monitor.lastActivity) as ComponentActivity
            fun <T> main(action: () -> T): T = AtomicReference<T>().also { value ->
                instrumentation.runOnMainSync { value.set(action()) }
            }.get()
            val library = main { ViewModelProvider(activity)[ImportViewModel::class.java] }
            val shared = (context.applicationContext as JournalApplication).journalModel
            val evidence = File(seed.getJSONObject(3).getString("evidenceDirectory"))
            val beforeCore = shared.workspace.raw.value
            val coreFile = File(context.filesDir, "workspace.json")
            val beforeCoreBytes = coreFile.readBytes()
            check(library.flushDraft())
            val before = JSONObject(checkNotNull(shared.imports.readDraft()))
            val draftJson = before.getString("draftJson")
            val draftId = JSONObject(draftJson).getString("id")
            val entryId = before.getString("entryId")
            val oldCover = if (before.isNull("draftCoverAssetId")) null else before.getString("draftCoverAssetId")
            val mediaDirectory = File(context.filesDir, "media-drafts")
            File(evidence, "media-draft-before.json").writeText(before.toString(2), Charsets.UTF_8)
            fun record(id: String, passed: Boolean, observed: Any) {
                results.put(obj("id" to "M01-draft-$id", "passed" to passed, "observed" to observed))
            }
            fun nodes(): List<AccessibilityNodeInfo> {
                val found = mutableListOf<AccessibilityNodeInfo>()
                fun visit(node: AccessibilityNodeInfo) {
                    if (!node.refresh()) return
                    found.add(node)
                    for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
                }
                automation.rootInActiveWindow?.let(::visit)
                return found
            }
            fun named(label: String) = nodes().firstOrNull {
                it.text?.toString() == label || it.contentDescription?.toString() == label
            }
            fun clickable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                var current = node
                while (current != null) {
                    if (current.refresh() && current.isVisibleToUser && current.isClickable && current.isEnabled) return current
                    current = current.parent
                }
                return null
            }
            fun await(label: String, condition: () -> Boolean) {
                val deadline = SystemClock.uptimeMillis() + 10_000
                while (!condition()) {
                    check(SystemClock.uptimeMillis() < deadline) { "Draft cover UI did not reach $label" }
                    SystemClock.sleep(30)
                }
            }
            fun click(label: String) {
                await(label) { named(label) != null }
                named(label)?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                await("clickable $label") { clickable(named(label)) != null }
                check(checkNotNull(clickable(named(label))).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                instrumentation.waitForIdleSync()
            }
            fun inOriginalDraft(): Boolean = main {
                library.isEntry(entryId) && library.state.stage == LibraryStage.adjust && !library.state.handoffPending &&
                    library.draft()?.getString("id") == draftId
            } && clickable(named("更换草稿封面")) != null && named("裁剪封面") == null && named("封面预览") == null && named("选择照片") == null
            fun sessionDirectories(): Set<String> = checkNotNull(mediaDirectory.listFiles()).filter {
                it.isDirectory && File(it, "draft.json").isFile
            }.map { it.name }.toSet()
            fun openPicker(): String {
                val previous = sessionDirectories()
                click("更换草稿封面")
                await("new bound media request") { (sessionDirectories() - previous).size == 1 && clickable(named("从系统选择照片")) != null }
                val id = (sessionDirectories() - previous).single()
                val live = checkNotNull(shared.media.current(id))
                check(live.request.target == MediaTarget.DraftCover(draftId) && live.request.sourceRoute == "A_ADJUST")
                click("从系统选择照片")
                await("real system picker") {
                    automation.rootInActiveWindow?.packageName?.toString() != context.packageName &&
                        nodes().any { it.isVisibleToUser && it.contentDescription?.toString()?.startsWith("Photo taken") == true }
                }
                return id
            }
            await("seeded Root adjustment page") { inOriginalDraft() }
            val cancelledId = openPicker()
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            await("picker cancellation back to original draft") { inOriginalDraft() && shared.media.current(cancelledId) == null }
            check(library.flushDraft())
            val afterCancel = JSONObject(checkNotNull(shared.imports.readDraft()))
            val cancelledCover = if (afterCancel.isNull("draftCoverAssetId")) null else afterCancel.getString("draftCoverAssetId")
            record("picker-cancel-returns-original", afterCancel.getString("entryId") == entryId && afterCancel.getString("draftJson") == draftJson &&
                cancelledCover == oldCover && shared.workspace.raw.value == beforeCore && coreFile.readBytes().contentEquals(beforeCoreBytes),
                "real system picker Back; same draft, old cover and Core retained")
            File(evidence, "media-draft-after-cancel.json").writeText(afterCancel.toString(2), Charsets.UTF_8)

            val id = openPicker()
            val thumbnail = nodes().filter { it.isVisibleToUser && it.contentDescription?.toString()?.startsWith("Photo taken") == true }
                .mapNotNull(::clickable).first()
            check(thumbnail.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            await("real draft cover crop") { clickable(named("预览封面")) != null && shared.media.current(id)?.phase == MediaPhase.Editing }
            val selected = checkNotNull(shared.media.current(id))
            val sourceId = checkNotNull(selected.sourceAssetId)
            val sourceBytes = shared.assets.file(sourceId).readBytes()
            record("system-photo-keeps-bound-target", selected.request.target == MediaTarget.DraftCover(draftId) && selected.request.sourceRoute == "A_ADJUST" &&
                selected.request.owner == null && selected.sourceWidth > 0 && selected.sourceHeight > 0,
                obj("sessionId" to id, "draftId" to draftId, "sourceWidth" to selected.sourceWidth, "sourceHeight" to selected.sourceHeight))
            click("预览封面")
            await("real crop preview") { clickable(named("使用图片")) != null && shared.media.current(id)?.phase == MediaPhase.Preview }
            val preview = checkNotNull(shared.media.current(id))
            val previewBytes = File(mediaDirectory, "$id/preview.png").readBytes()
            val bitmap = checkNotNull(BitmapFactory.decodeByteArray(previewBytes, 0, previewBytes.size))
            try {
                record("preview-is-real-18x7", bitmap.width * 7 == bitmap.height * 18 && preview.request == selected.request && preview.previewTransform == selected.transform,
                    obj("width" to bitmap.width, "height" to bitmap.height, "bytes" to previewBytes.size))
            } finally { bitmap.recycle() }
            File(evidence, "media-draft-preview.png").writeBytes(previewBytes)
            click("使用图片")
            await("applied cover returns to Root adjustment") { inOriginalDraft() && shared.media.current(id) == null && named("草稿封面")?.isVisibleToUser == true }
            check(library.flushDraft())
            val after = JSONObject(checkNotNull(shared.imports.readDraft()))
            val asset = after.getString("draftCoverAssetId")
            record("apply-returns-same-draft", after.getString("entryId") == entryId && after.getString("draftJson") == draftJson &&
                after.isNull("createdTripId") && asset != oldCover,
                obj("entryId" to entryId, "draftId" to draftId, "assetId" to asset))
            record("asset-equals-preview-source-retained", shared.assets.file(asset).readBytes().contentEquals(previewBytes) &&
                shared.assets.file(sourceId).readBytes().contentEquals(sourceBytes), "actual Root consumer saved exact preview; original source asset retained")
            record("formal-core-and-input-unchanged", shared.workspace.raw.value == beforeCore && coreFile.readBytes().contentEquals(beforeCoreBytes) &&
                after.getString("guide") == before.getString("guide") && after.getJSONArray("adoptedDurations").toString() == before.getJSONArray("adoptedDurations").toString(),
                "cover belongs only to this unadopted draft; no formal trip created")
            File(evidence, "media-draft-after-apply.json").writeText(after.toString(2), Charsets.UTF_8)
            val shot = checkNotNull(automation.takeScreenshot())
            try { File(evidence, "media-draft-return.png").outputStream().use { check(shot.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            finally { shot.recycle() }
            File(evidence, "media-draft-ui-results.json").writeText(results.toString(2), Charsets.UTF_8)
        } finally { instrumentation.removeMonitor(monitor) }
        results
    }

    @JvmStatic fun figmaUi(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        check(context.packageName.endsWith(".visualqa"))
        val fixture = File(context.filesDir, "qa-media-figma-source.png").readBytes()
        val resolver = context.contentResolver
        val staged = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "W-M01-QA-${uid()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Travel Warm QA")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }))
        try {
            checkNotNull(resolver.openOutputStream(staged, "w")).use { it.write(fixture) }
            check(resolver.update(staged, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) == 1)
            return runFigmaUi(instrumentation, fixture)
        } finally {
            check(resolver.update(staged, ContentValues().apply { put(MediaStore.Images.Media.IS_TRASHED, 1) }, null, null) == 1)
        }
    }

    private fun runFigmaUi(instrumentation: Instrumentation, fixture: ByteArray): JSONArray {
        val context = instrumentation.targetContext
        val app = context.applicationContext as JournalApplication
        val shared = app.journalModel
        val automation = instrumentation.uiAutomation
        val density = context.resources.displayMetrics.density
        val large = context.resources.configuration.fontScale > 1.3f
        val evidence = File(context.filesDir, if (large) "qa-media-figma-large" else "qa-media-figma").apply { mkdirs() }
        val sessions = File(context.filesDir, "media-drafts")
        val result = JSONArray()
        fun record(id: String, observed: Any) {
            result.put(obj("id" to "M01-figma-$id", "passed" to true, "observed" to observed))
            File(evidence, "results.json").writeText(result.toString(2), Charsets.UTF_8)
        }
        fun nodes(): List<AccessibilityNodeInfo> = buildList {
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh() || !node.isVisibleToUser) return
                add(node)
                for (i in 0 until node.childCount) node.getChild(i)?.let(::visit)
            }
            automation.rootInActiveWindow?.let(::visit)
        }
        fun nodeLabel(node: AccessibilityNodeInfo) = node.text?.toString() ?: node.contentDescription?.toString()
        fun named(label: String) = nodes().firstOrNull { nodeLabel(it) == label }
        fun clickable(node: AccessibilityNodeInfo?) =
            generateSequence(node) { it.parent }.firstOrNull { it.isEnabled && it.isClickable && it.isVisibleToUser }
        fun await(stage: String, ready: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 10_000
            while (!ready()) {
                check(SystemClock.uptimeMillis() < deadline) { "Cover UI did not reach $stage. Visible: ${nodes().mapNotNull(::nodeLabel)}" }
                SystemClock.sleep(40)
            }
        }
        fun tap(label: String) {
            await(label) { clickable(named(label)) != null }
            check(checkNotNull(clickable(named(label))).performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Cannot tap $label" }
            instrumentation.waitForIdleSync()
        }
        fun screenBounds(node: AccessibilityNodeInfo) = Rect().also(node::getBoundsInScreen)
        fun bounds(label: String) = screenBounds(checkNotNull(named(label)) { label })
        fun setProgress(label: String, value: Float) {
            await(label) { named(label) != null }
            check(checkNotNull(named(label)).performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
                Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value) })) { "Cannot set $label" }
            instrumentation.waitForIdleSync()
        }
        fun touch(label: String) {
            val target = bounds(label)
            val started = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(started, SystemClock.uptimeMillis(), action,
                    target.left + target.width() * .63f, target.top + target.height() * .25f, 0)
                try {
                    event.source = InputDevice.SOURCE_TOUCHSCREEN
                    check(automation.injectInputEvent(event, true))
                } finally { event.recycle() }
            }
        }
        fun shot(state: String) {
            instrumentation.waitForIdleSync()
            SystemClock.sleep(150)
            instrumentation.waitForIdleSync()
            val image = checkNotNull(automation.takeScreenshot())
            try { File(evidence, "$state.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            finally { image.recycle() }
        }
        fun changedShot(state: String, previous: String) {
            shot(state)
            check(!File(evidence, "$state.png").readBytes().contentEquals(File(evidence, "$previous.png").readBytes())) {
                "$state screenshot still shows $previous"
            }
        }
        fun angleReading() = named("微调角度")?.stateDescription?.toString()
        fun directories() = sessions.listFiles().orEmpty().filter { File(it, "draft.json").isFile }.map(File::getName).toSet()
        fun pickerPhoto() = nodes().firstNotNullOfOrNull { node ->
            if (node.contentDescription?.toString()?.startsWith("Photo taken") == true) clickable(node) else null
        }
        fun openPicker(): String {
            val old = directories()
            tap("五一北京行程，更多")
            tap("更换封面")
            await("in-app photo entry") { named("选择封面") != null && named("从系统选择照片") != null && (directories() - old).size == 1 }
            val id = (directories() - old).single()
            check(shared.media.current(id)?.phase == MediaPhase.AwaitingPhoto)
            shot("A_PHOTO")
            tap("从系统选择照片")
            await("Android Photo Picker") { automation.rootInActiveWindow?.packageName?.toString() != context.packageName && pickerPhoto() != null }
            return id
        }

        await("seeded workspace") { app.startupRecovery.value?.ready == true }
        val original = checkNotNull(shared.workspace.raw.value)
        val trip = objects(checkNotNull(shared.workspace.snapshot()).getJSONArray("trips")).single {
            it.getString("title") == "五一北京行程"
        }
        val tripId = trip.getString("id")
        val originalCover = shared.presentation.cover(tripId)
        val subtitle = "${trip.getString("city")} · ${trip.getJSONArray("days").length()}天 · ${ImportActions.allEvents(trip).size}个地点"
        instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        tap("行程库")
        val cancelled = openPicker()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        await("return to source after cancelling picker") { named("五一北京行程，更多") != null && shared.media.current(cancelled) == null }
        check(shared.workspace.raw.value == original && shared.presentation.cover(tripId) == originalCover)
        record("picker-cancel", "Android picker Back returns to the same trip library and keeps the original cover")

        val id = openPicker()
        check(checkNotNull(pickerPhoto()).performAction(AccessibilityNodeInfo.ACTION_CLICK))
        await("real crop") { named("裁剪取景区域") != null && shared.media.current(id)?.phase == MediaPhase.Editing }
        val before = checkNotNull(shared.media.current(id))
        check(before.request.target == MediaTarget.TripCover(tripId) && before.request.ratio == CropRatio.Cover && before.sourceAssetId != null)
        check(shared.assets.file(checkNotNull(before.sourceAssetId)).readBytes().contentEquals(fixture)) { "Photo Picker chose a different image" }
        val frame = bounds("裁剪取景区域")
        await("crop actions") { named("微调角度") != null && named("旋转90°") != null && named("缩放") != null && clickable(named("预览封面")) != null }
        shot("X11")
        val rotateBounds = screenBounds(checkNotNull(clickable(named("旋转90°"))))
        val previewBounds = screenBounds(checkNotNull(clickable(named("预览封面"))))
        for ((label, control) in listOf("微调角度" to bounds("微调角度"), "缩放" to bounds("缩放"),
            "旋转90°" to rotateBounds, "预览封面" to previewBounds)) {
            check(control.height() >= (density * 48).toInt()) { "$label target ${control.height() / density}dp at $control" }
        }
        check(previewBounds.top - rotateBounds.bottom >= (4 * density).toInt()) {
            "Rotation control ends at ${rotateBounds.bottom}, too close to preview at ${previewBounds.top}"
        }
        record("selected", obj("tripId" to tripId, "width" to before.sourceWidth, "height" to before.sourceHeight,
            "fontScale" to context.resources.configuration.fontScale, "density" to density, "viewport" to frame.flattenToString()))
        tap("旋转90°")
        await("counterclockwise quarter turn") { shared.media.current(id)?.transform?.quarterTurns == 3 }
        val rotated = checkNotNull(shared.media.current(id))
        val origin = rotated.geometry.sourceToFrame(rotated.sourceWidth / 2.0, rotated.sourceHeight / 2.0)
        val right = rotated.geometry.sourceToFrame(rotated.sourceWidth * .75, rotated.sourceHeight / 2.0)
        check(right.y < origin.y && abs(right.x - origin.x) < 1e-6)
        check(bounds("裁剪取景区域") == frame)
        if (!large) changedShot("A_ROTATED", "X11")
        record("counterclockwise", obj("turns" to rotated.transform.quarterTurns, "sourceRightMapsUp" to true))

        tap("重置")
        await("reset") { shared.media.current(id)?.transform == CropTransform() }
        touch("微调角度")
        await("angle changes through touch") { (shared.media.current(id)?.transform?.fineDegrees ?: 0.0) > 0.0 }
        touch("缩放")
        await("zoom changes through touch") { (shared.media.current(id)?.transform?.zoom ?: 1.0) > 1.0 }
        tap("重置")
        await("reset after touch") { shared.media.current(id)?.transform == CropTransform() }
        setProgress("微调角度", -8f)
        setProgress("缩放", 1.35f)
        await("fine adjustment") { angleReading() == "−8°" && abs((shared.media.current(id)?.transform?.zoom ?: 0.0) - 1.35) < .01 }
        val adjusted = checkNotNull(shared.media.current(id))
        val center = adjusted.geometry.sourceToFrame(adjusted.sourceWidth / 2.0, adjusted.sourceHeight / 2.0)
        val east = adjusted.geometry.sourceToFrame(adjusted.sourceWidth * .75, adjusted.sourceHeight / 2.0)
        check(adjusted.transform.fineDegrees == -8.0 && east.x > center.x && east.y < center.y)
        check(bounds("裁剪取景区域") == frame)
        if (!large) changedShot("A_ADJUSTED", "A_ROTATED")
        record("fixed-crop", obj("angle" to -8, "zoom" to adjusted.transform.zoom, "viewportUnchangedAcrossPoses" to true))

        tap("预览封面")
        await("actual cover preview and trip metadata") { clickable(named("应用封面")) != null && named("时间评估") != null && named(subtitle) != null }
        val preview = File(sessions, "$id/preview.png").readBytes()
        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(preview, 0, preview.size))
        try {
            check(bitmap.width * 7 == bitmap.height * 18)
            for (x in listOf(0, bitmap.width - 1)) for (y in listOf(0, bitmap.height - 1)) {
                check(Color.alpha(bitmap.getPixel(x, y)) == 255)
            }
            record("preview", obj("width" to bitmap.width, "height" to bitmap.height, "title" to trip.getString("title"), "subtitle" to subtitle))
        } finally { bitmap.recycle() }
        check(named(trip.getString("title")) != null)
        check(shared.presentation.cover(tripId) == originalCover)
        val photo = screenBounds(checkNotNull(nodes().firstOrNull { it.contentDescription == "封面预览" }))
        if (large) check(bounds(trip.getString("title")).top >= photo.bottom)
        shot("Y12")
        tap("重新调整")
        await("same crop after revisit") { shared.media.current(id)?.phase == MediaPhase.Editing && angleReading() == "−8°" }
        check(shared.media.current(id)?.transform == adjusted.transform)
        tap("预览封面")
        await("same rendered cover") { clickable(named("应用封面")) != null && shared.media.current(id)?.phase == MediaPhase.Preview }
        check(File(sessions, "$id/preview.png").readBytes().contentEquals(preview))
        tap("应用封面")
        await("return to source after applying") { named("五一北京行程，更多") != null && shared.media.current(id) == null }
        val cover = checkNotNull(shared.presentation.cover(tripId))
        check(cover != originalCover && shared.assets.file(cover).readBytes().contentEquals(preview))
        check(shared.workspace.raw.value == original)
        record("same-crop-saved", obj("tripId" to tripId, "asset" to cover, "previewBytes" to preview.size))
        return result
    }

    /** Real pointer input on the real page; the integration runner owns the device and Probe phase. */
    @JvmStatic fun pinch(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val root = File(context.filesDir, "qa-media-pinch-${uid()}").apply { mkdirs() }
        val f = fixture(File(root, "data"))
        val tripId = objects(f.core.snapshot()!!.getJSONArray("trips")).first().getString("id")
        val oldCover = f.presentation.cover(tripId)
        val originalCore = f.core.raw.value
        val preferences = DisplayPreferences()
        val density = AtomicReference(0f)
        val mountedId = AtomicReference<String?>()
        val cancelled = AtomicReference<MediaRequest?>()
        val finished = AtomicReference<MediaApplyResult?>()
        val results = JSONArray()
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        fun record(id: String, passed: Boolean, observed: Any) {
            results.put(obj("id" to "M01-pinch-$id", "passed" to passed, "observed" to observed))
        }
        fun find(text: String): AccessibilityNodeInfo? {
            fun visit(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (!node.refresh()) return null
                if (node.isVisibleToUser && (node.text?.toString() == text || node.contentDescription?.toString() == text)) return node
                for (index in 0 until node.childCount) node.getChild(index)?.let { visit(it)?.let { match -> return match } }
                return null
            }
            return automation.rootInActiveWindow?.takeIf { it.packageName?.toString() == context.packageName }?.let(::visit)
        }
        fun control(text: String): AccessibilityNodeInfo? {
            var node = find(text)
            while (node != null) {
                if (node.isClickable && node.isEnabled) return node
                node = node.parent
            }
            return null
        }
        fun await(label: String, condition: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (!condition()) {
                check(SystemClock.uptimeMillis() < deadline) { "Media pinch UI did not reach $label" }
                SystemClock.sleep(30)
            }
        }
        fun click(text: String) {
            await(text) { control(text) != null }
            check(checkNotNull(control(text)).performAction(AccessibilityNodeInfo.ACTION_CLICK))
            instrumentation.waitForIdleSync()
        }
        try {
            for (orientation in listOf(1, 6)) {
                val photo = exifFile(root, orientation)
                val photoBytes = photo.readBytes()
                val session = f.media.beginPhotoSelection(MediaTarget.TripCover(tripId), "A_SETTINGS")
                val id = session.request.id
                check(f.media.markPickerLaunched(id).accepted)
                check(f.media.acceptPickedPhoto(id, context.contentResolver, Uri.fromFile(photo)).accepted)
                check(f.media.previewCrop(id).accepted)
                val baseline = f.media.previewBitmap(id).let { try { bytes(it) } finally { it.recycle() } }
                check(f.media.adjustAgain(id).accepted)
                val before = checkNotNull(f.media.current(id))
                cancelled.set(null)
                finished.set(null)
                mountedId.set(null)
                density.set(0f)
                instrumentation.runOnMainSync {
                    activity.setContent {
                        WarmTheme(preferences, reduceMotion = true) {
                            val actualDensity = LocalDensity.current.density
                            SideEffect { density.set(actualDensity); mountedId.set(id) }
                            MediaPage(activity, f.media, id, { MediaPreviewLabels("双指取景检查") },
                                { cancelled.set(it) }, { finished.set(it) })
                        }
                    }
                }
                await("editable crop canvas") { mountedId.get() == id && find("裁剪取景区域") != null && control("预览封面") != null && density.get() > 0 }
                val crop = android.graphics.Rect().also { checkNotNull(find("裁剪取景区域")).getBoundsInScreen(it) }
                val dp = density.get()
                val canvasWidth = crop.width().toFloat()
                val canvasHeight = crop.height().toFloat()
                val frameWidth = minOf(canvasWidth - 24 * dp, (canvasHeight - 24 * dp) * CropRatio.Cover.value.toFloat())
                val frameHeight = frameWidth / CropRatio.Cover.value.toFloat()
                val centerX = crop.exactCenterX()
                val centerY = crop.top + canvasHeight * .49f
                val radius = minOf(frameWidth * .16f, frameHeight * .25f)
                val downTime = SystemClock.uptimeMillis()
                val properties = Array(2) { index -> MotionEvent.PointerProperties().apply { this.id = index; toolType = MotionEvent.TOOL_TYPE_FINGER } }
                var lastInjected: Array<MotionEvent.PointerCoords>? = null
                fun inject(action: Int, points: Array<MotionEvent.PointerCoords>) {
                    val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, points.size, properties, points,
                        0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
                    try {
                        check(automation.injectInputEvent(event, true))
                        lastInjected = points
                    } finally { event.recycle() }
                    instrumentation.waitForIdleSync()
                }
                fun send(action: Int, count: Int, progress: Float) {
                    val angle = Math.toRadians(12.0 * progress)
                    val distance = radius * (1 + .45f * progress)
                    val x = centerX + frameWidth * .04f * progress
                    val y = centerY + frameHeight * .06f * progress
                    val points = Array(count) { index -> MotionEvent.PointerCoords().apply {
                        val sign = if (index == 0) -1 else 1
                        this.x = x + sign * distance * cos(angle).toFloat()
                        this.y = y + sign * distance * sin(angle).toFloat()
                        pressure = 1f; size = 1f
                        check(crop.contains(this.x.toInt(), this.y.toInt()) && abs(this.x - centerX) < frameWidth / 2 && abs(this.y - centerY) < frameHeight / 2) {
                            "Media crop frame is not sufficiently visible for the two-finger path"
                        }
                    } }
                    inject(action, points)
                }
                var released = false
                val held: MediaSession
                try {
                    send(MotionEvent.ACTION_DOWN, 1, 0f)
                    send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, 0f)
                    for (step in 1..18) {
                        SystemClock.sleep(16)
                        send(MotionEvent.ACTION_MOVE, 2, step / 18f)
                    }
                    held = checkNotNull(f.media.current(id))
                    send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, 1f)
                    send(MotionEvent.ACTION_UP, 1, 1f)
                    released = true
                } finally {
                    if (!released) lastInjected?.let { inject(MotionEvent.ACTION_CANCEL, it) }
                }
                val after = checkNotNull(f.media.current(id))
                record("exif$orientation-touch-changes-framing", after.transform.zoom > before.transform.zoom * 1.2 &&
                    abs(after.transform.fineDegrees - before.transform.fineDegrees) > 5 &&
                    (abs(after.transform.focusX - before.transform.focusX) > .001 || abs(after.transform.focusY - before.transform.focusY) > .001) &&
                    after.request == before.request && after.sourceAssetId == before.sourceAssetId,
                    obj("zoom" to after.transform.zoom, "fineDegrees" to after.transform.fineDegrees, "focusX" to after.transform.focusX, "focusY" to after.transform.focusY))
                record("exif$orientation-pointer-up-stable", after.transform == held.transform, "full two-pointer release does not move framing")
                // Verify gesture-end persistence before Preview can save anything itself.
                await("gesture-end draft write") {
                    MediaActions(f.dir, f.assets, f.workspace, f.presentation, f.profiles).current(id)?.transform == after.transform
                }
                val disk = checkNotNull(MediaActions(f.dir, f.assets, f.workspace, f.presentation, f.profiles).current(id))
                record("exif$orientation-gesture-end-durable", disk.transform == after.transform && disk.request == before.request && disk.phase == MediaPhase.Editing,
                    "fresh MediaActions read before preview")
                click("预览封面")
                await("rendered crop preview") { f.media.current(id)?.phase == MediaPhase.Preview && control("应用封面") != null }
                val preview = f.media.previewBitmap(id)
                try {
                    record("exif$orientation-real-preview", preview.width * 7 == preview.height * 18 && !bytes(preview).contentEquals(baseline) &&
                        f.media.current(id)?.previewTransform == after.transform,
                        obj("width" to preview.width, "height" to preview.height, "normalizedSourceWidth" to after.sourceWidth, "normalizedSourceHeight" to after.sourceHeight))
                } finally { preview.recycle() }
                click("重新调整")
                await("same framing after adjust") { f.media.current(id)?.phase == MediaPhase.Editing && control("预览封面") != null }
                val adjusted = f.media.current(id)?.transform
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                await("original request cancellation") { cancelled.get() != null }
                record("exif$orientation-adjust-cancel-keeps-original", adjusted == after.transform && cancelled.get() == before.request && finished.get() == null &&
                    f.presentation.cover(tripId) == oldCover && f.core.raw.value == originalCore && photo.readBytes().contentEquals(photoBytes),
                    "isolated A_SETTINGS request; real Root/picker source return remains separate")
            }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
        return results
    }

    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: Any = "isolated native image data") {
            results.put(obj("id" to "M01-$id", "passed" to passed, "observed" to observed))
        }
        CropGeometryChecks.run().forEach { (id, passed) -> results.put(obj("id" to id, "passed" to passed, "observed" to "pure geometry executed on Android")) }
        val root = File(context.filesDir, "qa-media-${uid()}").apply { mkdirs() }
        val originals = File(root, "originals").apply { mkdirs() }
        val photographs = (1..8).associateWith { exifFile(originals, it) }
        for ((orientation, file) in photographs) {
            val before = file.readBytes()
            val decoded = PhotoRaster.decode(file)
            try {
                val cornerPixels = listOf(decoded.getPixel(decoded.width / 4, decoded.height / 4), decoded.getPixel(decoded.width * 3 / 4, decoded.height / 4),
                    decoded.getPixel(decoded.width / 4, decoded.height * 3 / 4), decoded.getPixel(decoded.width * 3 / 4, decoded.height * 3 / 4))
                record("jpeg-exif-$orientation", decoded.width == (if (orientation >= 5) 280 else 360) &&
                    decoded.height == (if (orientation >= 5) 360 else 280) && cornerPixels.indices.all { near(cornerPixels[it], colors[expectedCorners[orientation - 1][it]]) } && file.readBytes().contentEquals(before))
            } finally { decoded.recycle() }
        }

        val image = pattern()
        var pixelsMatch = true
        var opaque = true
        var exactSize = true
        for (ratio in CropRatio.entries) for (transform in listOf(CropTransform(), CropTransform(0, 45.0, 1.0, -3.0, 3.0),
            CropTransform(1, -45.0, 2.0, .1, .9), CropTransform(3, 27.5, 1.7, .4, .6), CropTransform(2, 0.0, 8.0, .5, .5))) {
            val geometry = CropGeometry(image.width, image.height, ratio, transform)
            val output = PhotoRaster.crop(image, geometry)
            try {
                exactSize = exactSize && output.width * ratio.height == output.height * ratio.width
                val pixels = IntArray(output.width * output.height)
                output.getPixels(pixels, 0, output.width, 0, 0, output.width, output.height)
                opaque = opaque && pixels.all { Color.alpha(it) == 255 }
                for (fx in listOf(.2, .5, .8)) for (fy in listOf(.2, .5, .8)) {
                    val x = (output.width * fx).toInt().coerceAtMost(output.width - 1)
                    val y = (output.height * fy).toInt().coerceAtMost(output.height - 1)
                    val source = geometry.frameToSource((x + .5) / output.height, (y + .5) / output.height)
                    if (abs(source.x - image.width / 2.0) > 2 && abs(source.y - image.height / 2.0) > 2) {
                        val expected = image.getPixel(floor(source.x).toInt().coerceIn(0, image.width - 1), floor(source.y).toInt().coerceIn(0, image.height - 1))
                        pixelsMatch = pixelsMatch && near(output.getPixel(x, y), expected)
                    }
                }
            } finally { output.recycle() }
        }
        record("native-crop-exact-ratios", exactSize)
        record("native-crop-no-empty-pixels", opaque)
        record("native-raster-matches-inverse-geometry", pixelsMatch)
        image.recycle()

        val large = pattern(4096, 256)
        val largeFile = File(originals, "large.png")
        try { largeFile.writeBytes(bytes(large)) } finally { large.recycle() }
        val bounded = PhotoRaster.decode(largeFile)
        record("working-decode-bounded", bounded.width <= 2048 && bounded.height <= 2048)
        bounded.recycle()

        val f = fixture(File(root, "data"))
        val trips = objects(f.core.snapshot()!!.getJSONArray("trips"))
        val a = trips[0].getString("id")
        val b = trips[1].getString("id")
        val oldA = f.presentation.cover(a)
        val oldB = f.presentation.cover(b)
        val originalFile = photographs.getValue(6)
        val originalBytes = originalFile.readBytes()
        val uri = Uri.fromFile(originalFile)
        val selection = f.media.beginPhotoSelection(MediaTarget.TripCover(a), "A_SETTINGS")
        record("unrequested-photo-rejected", !f.media.acceptPickedPhoto(selection.request.id, context.contentResolver, uri).accepted && f.presentation.cover(a) == oldA)
        check(f.media.markPickerLaunched(selection.request.id).accepted)
        check(f.media.acceptPickedPhoto(selection.request.id, context.contentResolver, uri).accepted)
        val selected = f.media.current(selection.request.id)!!
        record("selected-source-private-and-old-cover-kept", selected.sourceWidth == 280 && selected.sourceHeight == 360 &&
            f.assets.file(selected.sourceAssetId!!).readBytes().contentEquals(originalBytes) && f.presentation.cover(a) == oldA)
        f.media.updateCrop(selection.request.id, CropTransform(1, 27.5, 1.7, .4, .6))
        f.media.saveDraft(selection.request.id)
        val adjusted = f.media.current(selection.request.id)!!.transform
        check(f.media.previewCrop(selection.request.id).accepted)
        val preview = f.media.previewBitmap(selection.request.id)
        check(f.media.adjustAgain(selection.request.id).accepted)
        record("preview-adjust-keeps-framing", f.media.current(selection.request.id)!!.transform == adjusted && f.presentation.cover(a) == oldA)
        val reopenedActions = MediaActions(f.dir, f.assets, f.workspace, f.presentation, f.profiles)
        val reopened = reopenedActions.current(selection.request.id)!!
        record("draft-reopen-keeps-target-and-transform", reopened.request == selection.request && reopened.transform == adjusted && reopened.sourceAssetId == selected.sourceAssetId && reopened.phase == MediaPhase.Editing)
        check(reopenedActions.previewCrop(selection.request.id).accepted)
        val applied = reopenedActions.applyCrop(selection.request.id)
        val appliedAsset = (applied as MediaApplyResult.Applied).assetId
        val official = BitmapFactory.decodeFile(f.assets.file(appliedAsset).path)
        record("preview-applied-pixels-identical", official != null && official.sameAs(preview) && f.presentation.cover(a) == appliedAsset && f.presentation.cover(b) == oldB &&
            originalFile.readBytes().contentEquals(originalBytes))
        official?.recycle(); preview.recycle()
        record("applied-not-replayed", reopenedActions.applyCrop(selection.request.id) is MediaApplyResult.Rejected && f.presentation.cover(a) == appliedAsset)

        val cancelled = f.media.beginPhotoSelection(MediaTarget.TripCover(a), "A_SETTINGS")
        f.media.markPickerLaunched(cancelled.request.id)
        f.media.cancel(cancelled.request.id)
        val other = f.media.beginPhotoSelection(MediaTarget.TripCover(b), "A_SETTINGS")
        record("late-result-cannot-change-another-target", !f.media.acceptPickedPhoto(cancelled.request.id, context.contentResolver, uri).accepted &&
            f.media.current(other.request.id)!!.request.target == MediaTarget.TripCover(b) && f.presentation.cover(b) == oldB && f.presentation.cover(a) == appliedAsset)
        f.media.cancel(other.request.id)

        fun selectedFor(target: MediaTarget, route: String, owner: MediaOwner? = null): MediaSession {
            val request = f.media.beginPhotoSelection(target, route, owner)
            check(f.media.markPickerLaunched(request.request.id).accepted)
            check(f.media.acceptPickedPhoto(request.request.id, context.contentResolver, uri).accepted)
            return f.media.current(request.request.id)!!
        }
        val avatar = selectedFor(MediaTarget.Avatar(ProfileRole.user, "开工旧名字"), "P09")
        f.profiles.update(ProfileRole.user, "后来修改的新名字", f.profiles.profile(ProfileRole.user)!!.getString("avatarAssetId"))
        val assistantBefore = f.profiles.profile(ProfileRole.assistant)!!.toString()
        check(f.media.previewCrop(avatar.request.id).accepted)
        val avatarResult = f.media.applyCrop(avatar.request.id) as MediaApplyResult.Applied
        val avatarBitmap = BitmapFactory.decodeFile(f.assets.file(avatarResult.assetId).path)
        record("avatar-square-role-and-current-name", avatarBitmap != null && avatarBitmap.width == avatarBitmap.height &&
            f.profiles.profile(ProfileRole.user)!!.getString("name") == "后来修改的新名字" &&
            f.profiles.profile(ProfileRole.user)!!.getString("avatarAssetId") == avatarResult.assetId && f.profiles.profile(ProfileRole.assistant)!!.toString() == assistantBefore)
        avatarBitmap?.recycle()

        val formalBeforePrepared = f.presentation.raw.value
        val draft = selectedFor(MediaTarget.DraftCover("specific-draft"), "A_ADJUST")
        check(f.media.previewCrop(draft.request.id).accepted)
        val draftResult = f.media.applyCrop(draft.request.id)
        val attachment = selectedFor(MediaTarget.Attachment("specific-attachment"), "A_ATTACH", MediaOwner("conversation", "run"))
        check(f.media.previewCrop(attachment.request.id).accepted)
        val attachmentResult = f.media.applyCrop(attachment.request.id)
        record("draft-attachment-return-prepared-only", draftResult is MediaApplyResult.Prepared && attachmentResult is MediaApplyResult.Prepared &&
            draftResult.request.target == MediaTarget.DraftCover("specific-draft") && attachmentResult.request.owner == MediaOwner("conversation", "run") && f.presentation.raw.value == formalBeforePrepared)

        val failing = selectedFor(MediaTarget.TripCover(b), "A_SETTINGS")
        check(f.media.previewCrop(failing.request.id).accepted)
        val beforeFailure = f.presentation.raw.value
        val blocker = File(f.presentation.file.path + ".new").apply { check(mkdirs()) }
        val failed = f.media.applyCrop(failing.request.id)
        record("actual-reference-save-failure-keeps-old-image", failed is MediaApplyResult.Rejected && failed.result.status == MutationStatus.save_failed &&
            f.presentation.raw.value == beforeFailure && f.presentation.cover(b) == oldB && f.media.current(failing.request.id)!!.phase == MediaPhase.Preview)
        check(blocker.renameTo(File(f.dir, "presentation-write-blocker")))
        record("reference-save-retry-applies", f.media.applyCrop(failing.request.id) is MediaApplyResult.Applied)

        val failedPreview = selectedFor(MediaTarget.TripCover(b), "A_SETTINGS")
        val previewBlocker = File(f.dir, "media-drafts/${failedPreview.request.id}/preview.png.new").apply { check(mkdirs()) }
        val beforePreviewFailure = f.presentation.raw.value
        record("actual-preview-save-failure-keeps-editable-draft", !f.media.previewCrop(failedPreview.request.id).accepted &&
            f.media.current(failedPreview.request.id)!!.phase == MediaPhase.Editing && f.presentation.raw.value == beforePreviewFailure)
        check(previewBlocker.renameTo(File(previewBlocker.parentFile, "preview-write-blocker")))
        val draftBlocker = File(f.dir, "media-drafts/${failedPreview.request.id}/draft.json.new").apply { check(mkdirs()) }
        record("actual-draft-save-failure-stays-editable", !f.media.saveDraft(failedPreview.request.id).accepted &&
            f.media.current(failedPreview.request.id)!!.phase == MediaPhase.Editing && f.presentation.raw.value == beforePreviewFailure)
        check(draftBlocker.renameTo(File(draftBlocker.parentFile, "draft-write-blocker")))
        check(f.media.previewCrop(failedPreview.request.id).accepted)
        val framingBeforeBack = f.media.current(failedPreview.request.id)!!.transform
        check(draftBlocker.mkdirs())
        record("adjust-failure-remains-editable-and-cancellable", !f.media.adjustAgain(failedPreview.request.id).accepted &&
            f.media.current(failedPreview.request.id)!!.phase == MediaPhase.Editing && f.media.current(failedPreview.request.id)!!.transform == framingBeforeBack &&
            f.media.cancel(failedPreview.request.id).accepted && f.presentation.raw.value == beforePreviewFailure)

        val deleted = selectedFor(MediaTarget.TripCover(a), "A_SETTINGS")
        check(f.media.previewCrop(deleted.request.id).accepted)
        val preservedB = f.presentation.cover(b)
        check(f.workspace.deleteTrip(a).accepted)
        val missing = f.media.applyCrop(deleted.request.id)
        record("deleted-target-never-falls-back-to-other-trip", missing is MediaApplyResult.Rejected && missing.result.status == MutationStatus.missing_entity && f.presentation.cover(b) == preservedB)
        check(f.media.removeTripCover(b).accepted)
        record("remove-cover-keeps-shared-assets", f.presentation.cover(b) == null && f.assets.file(oldB!!).isFile && f.profiles.profile(ProfileRole.assistant)!!.getString("avatarAssetId") == oldB)

        val handoff = File(context.filesDir, "qa-media-handoff").apply { mkdirs() }
        File(handoff, "landscape.jpg").writeBytes(photographs.getValue(1).readBytes())
        File(handoff, "portrait-exif-6.jpg").writeBytes(originalBytes)
        val resume = selectedFor(MediaTarget.TripCover(b), "A_SETTINGS")
        f.media.updateCrop(resume.request.id, CropTransform(2, -27.5, 1.6, .4, .6))
        check(f.media.saveDraft(resume.request.id).accepted)
        val saved = f.media.current(resume.request.id)!!
        writeAtomic(File(handoff, "resume.json"), obj("root" to root.name, "sessionId" to saved.request.id, "tripId" to b,
            "sourceAssetId" to saved.sourceAssetId, "quarterTurns" to saved.transform.quarterTurns, "fineDegrees" to saved.transform.fineDegrees,
            "zoom" to saved.transform.zoom, "focusX" to saved.transform.focusX, "focusY" to saved.transform.focusY).toString())
        return results
    }

    @JvmStatic fun reopen(context: Context): JSONArray {
        val expected = JSONObject(File(context.filesDir, "qa-media-handoff/resume.json").readText())
        val dir = File(File(context.filesDir, expected.getString("root")), "data")
        val assets = AssetStore(dir)
        val core = WorkspaceStore(File(dir, "workspace.json"), File(dir, "restore.json")) { error("must read native saved fixture") }
        val presentation = PresentationStore(dir, assets)
        val profiles = ProfileStore(dir, assets)
        val media = MediaActions(dir, assets, WorkspaceActions(core, presentation), presentation, profiles)
        val id = expected.getString("sessionId")
        val current = media.current(id)!!
        val retained = current.request.target == MediaTarget.TripCover(expected.getString("tripId")) && current.phase == MediaPhase.Editing &&
            current.sourceAssetId == expected.getString("sourceAssetId") && current.transform == CropTransform(expected.getInt("quarterTurns"), expected.getDouble("fineDegrees"),
                expected.getDouble("zoom"), expected.getDouble("focusX"), expected.getDouble("focusY"))
        val previewed = media.previewCrop(id).accepted
        val applied = media.applyCrop(id)
        val asset = (applied as? MediaApplyResult.Applied)?.assetId
        val reopened = PresentationStore(dir, assets).cover(expected.getString("tripId"))
        val bitmap = asset?.let { BitmapFactory.decodeFile(assets.file(it).path) }
        val readable = bitmap != null && bitmap.width * 7 == bitmap.height * 18
        bitmap?.recycle()
        return JSONArray().put(obj("id" to "M01-process-reopen-source-target-transform", "passed" to retained))
            .put(obj("id" to "M01-process-reopen-preview-apply", "passed" to (previewed && asset != null && reopened == asset && readable)))
    }

    /** New invalidation regression phase; no system picker or formal user workspace is touched. */
    @JvmStatic fun invalidation(context: Context): JSONArray {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: String = "isolated native invalidation boundary") {
            results.put(obj("id" to "M01-$id", "passed" to passed, "observed" to observed))
        }
        val root = File(context.filesDir, "qa-media-invalidation-${uid()}").apply { mkdirs() }
        val photo = File(root, "source.png")
        val image = pattern()
        try { photo.writeBytes(bytes(image)) } finally { image.recycle() }
        val source = Uri.fromFile(photo)
        fun picked(f: Fixture, target: MediaTarget): MediaSession {
            val request = f.media.beginPhotoSelection(target, "A_SETTINGS")
            check(f.media.markPickerLaunched(request.request.id).accepted)
            check(f.media.acceptPickedPhoto(request.request.id, context.contentResolver, source).accepted)
            return f.media.current(request.request.id)!!
        }
        fun reload(f: Fixture) = MediaActions(f.dir, f.assets, f.workspace, f.presentation, f.profiles)
        fun firstTrip(f: Fixture) = f.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id")

        val cleanup = fixture(File(root, "cleanup"))
        val cleanupTrip = firstTrip(cleanup)
        val oldCover = cleanup.presentation.cover(cleanupTrip)
        val pending = cleanup.media.beginPhotoSelection(MediaTarget.TripCover(cleanupTrip), "A_SETTINGS")
        check(cleanup.media.markPickerLaunched(pending.request.id).accepted)
        val pendingFlow = cleanup.media.state(pending.request.id)
        val pendingDir = File(cleanup.dir, "media-drafts/${pending.request.id}")
        // Owner can read/list but cannot unlink draft.json: this exercises a real cleanup failure.
        Os.chmod(pendingDir.path, 320) // 0500
        try {
            val closed = cleanup.media.invalidateSession(pending.request.id)
            record("cleanup-failure-reports-durable-close", closed.durable && closed.result.status == MutationStatus.save_failed && pendingDir.exists(),
                "actual private-directory chmod 0500; deletion must fail")
            record("cleanup-failure-live-flow-and-reload-closed", pendingFlow.value == null && cleanup.media.current(pending.request.id) == null && reload(cleanup).current(pending.request.id) == null)
            record("cleanup-failure-old-picker-and-apply-rejected", !cleanup.media.acceptPickedPhoto(pending.request.id, context.contentResolver, source).accepted &&
                cleanup.media.applyCrop(pending.request.id) is MediaApplyResult.Rejected && cleanup.presentation.cover(cleanupTrip) == oldCover)
        } finally { Os.chmod(pendingDir.path, 448) } // 0700; restore the isolated fixture's permission.
        record("cleanup-retry-cannot-revive-session", cleanup.media.invalidateSession(pending.request.id).result.accepted && reload(cleanup).current(pending.request.id) == null)

        val replacement = fixture(File(root, "replacement"))
        val replacementTrip = firstTrip(replacement)
        val preview = picked(replacement, MediaTarget.TripCover(replacementTrip))
        check(replacement.media.previewCrop(preview.request.id).accepted)
        val picker = replacement.media.beginPhotoSelection(MediaTarget.TripCover(replacementTrip), "A_SETTINGS")
        check(replacement.media.markPickerLaunched(picker.request.id).accepted)
        val avatar = picked(replacement, MediaTarget.Avatar(ProfileRole.user))
        check(replacement.media.previewCrop(avatar.request.id).accepted)
        val avatarResult = replacement.media.applyCrop(avatar.request.id) as MediaApplyResult.Applied
        val attachment = picked(replacement, MediaTarget.Attachment("specific-old-attachment"))
        check(replacement.media.previewCrop(attachment.request.id).accepted)
        val prepared = replacement.media.applyCrop(attachment.request.id) as MediaApplyResult.Prepared
        val profileBefore = replacement.profiles.raw.value
        val appliedClosed = replacement.media.invalidateSession(avatar.request.id)
        record("close-applied-avatar-does-not-rollback", appliedClosed.durable && replacement.profiles.raw.value == profileBefore && replacement.assets.file(avatarResult.assetId).isFile)
        val barrier = replacement.media.beginWorkspaceReplacement()
        var beginBlocked = false
        try { replacement.media.beginPhotoSelection(MediaTarget.TripCover(replacementTrip), "A_SETTINGS") }
        catch (_: IOException) { beginBlocked = true }
        record("replacement-barrier-pauses-new-begin", barrier.durable && barrier.result.accepted && beginBlocked)
        val nextCore = replacement.core.snapshot()!!
        nextCore.getJSONArray("trips").getJSONObject(0).put("title", "相同UUID的新整库")
        check(replacement.core.replace(nextCore, false).accepted)
        check(replacement.presentation.setCover(replacementTrip, null).accepted)
        check(replacement.media.endWorkspaceReplacement().accepted)
        record("same-uuid-replacement-rejects-old-preview-and-picker", replacement.media.applyCrop(preview.request.id) is MediaApplyResult.Rejected &&
            !replacement.media.acceptPickedPhoto(picker.request.id, context.contentResolver, source).accepted && replacement.presentation.cover(replacementTrip) == null &&
            firstTrip(replacement) == replacementTrip && replacement.core.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("title") == "相同UUID的新整库")
        record("generation-reload-rejects-unloaded-old-drafts", reload(replacement).current(preview.request.id) == null && reload(replacement).current(picker.request.id) == null)
        record("prepared-consumer-liveness-lost-on-barrier", replacement.media.current(prepared.request.id) == null && reload(replacement).current(prepared.request.id) == null &&
            replacement.assets.file(prepared.assetId).isFile && replacement.profiles.raw.value == profileBefore)
        val fresh = picked(replacement, MediaTarget.TripCover(replacementTrip))
        check(replacement.media.previewCrop(fresh.request.id).accepted)
        val freshResult = replacement.media.applyCrop(fresh.request.id)
        record("replacement-end-allows-only-fresh-requests", fresh.workspaceGeneration != preview.workspaceGeneration && freshResult is MediaApplyResult.Applied &&
            replacement.presentation.cover(replacementTrip) == freshResult.assetId && replacement.profiles.raw.value == profileBefore && replacement.assets.file(avatarResult.assetId).isFile)

        val failure = fixture(File(root, "generation-failure"))
        val failureTrip = firstTrip(failure)
        val old = failure.media.beginPhotoSelection(MediaTarget.TripCover(failureTrip), "A_SETTINGS")
        val before = failure.core.raw.value
        val generationBlocker = File(failure.dir, "media-drafts/workspace-generation.new").apply { check(mkdirs()) }
        val failed = failure.media.beginWorkspaceReplacement()
        record("generation-write-failure-cannot-authorize-replacement", !failed.durable && failed.result.status == MutationStatus.save_failed &&
            !failure.media.endWorkspaceReplacement().accepted && failure.media.current(old.request.id) == null && failure.core.raw.value == before)
        record("blocked-generation-fresh-instance-fails-closed", reload(failure).current(old.request.id) == null)
        check(generationBlocker.renameTo(File(generationBlocker.parentFile, "generation-write-blocker")))
        check(failure.media.beginWorkspaceReplacement().durable)
        record("generation-retry-does-not-revive-old-session", failure.media.endWorkspaceReplacement().accepted && reload(failure).current(old.request.id) == null)

        val markerFailure = fixture(File(root, "marker-failure"))
        val markerTrip = firstTrip(markerFailure)
        val markerSession = markerFailure.media.beginPhotoSelection(MediaTarget.TripCover(markerTrip), "A_SETTINGS")
        val closedDirectory = File(markerFailure.dir, "media-drafts/closed")
        val savedDirectory = File(closedDirectory.parentFile, "closed-original")
        check(closedDirectory.renameTo(savedDirectory))
        closedDirectory.writeText("actual marker parent is not a directory")
        try {
            val markerResult = markerFailure.media.invalidateSession(markerSession.request.id)
            record("closed-marker-save-failure-visible-and-fails-closed", !markerResult.durable && markerResult.result.status == MutationStatus.save_failed &&
                markerFailure.media.current(markerSession.request.id) == null && reload(markerFailure).current(markerSession.request.id) == null &&
                markerFailure.media.applyCrop(markerSession.request.id) is MediaApplyResult.Rejected)
        } finally {
            check(closedDirectory.renameTo(File(closedDirectory.parentFile, "closed-write-blocker")))
            check(savedDirectory.renameTo(closedDirectory))
        }
        record("closed-marker-retry-is-durable", markerFailure.media.invalidateSession(markerSession.request.id).durable && reload(markerFailure).current(markerSession.request.id) == null)

        val handoff = File(context.filesDir, "qa-media-invalidation-handoff").apply { mkdirs() }
        writeAtomic(File(handoff, "resume.json"), obj("root" to root.name, "closedId" to pending.request.id,
            "previewId" to preview.request.id, "pickerId" to picker.request.id, "preparedId" to prepared.request.id, "tripId" to replacementTrip,
            "coverAssetId" to (freshResult as MediaApplyResult.Applied).assetId, "avatarAssetId" to avatarResult.assetId).toString())
        return results
    }

    @JvmStatic fun invalidationReopen(context: Context): JSONArray {
        val saved = JSONObject(File(context.filesDir, "qa-media-invalidation-handoff/resume.json").readText())
        val root = File(context.filesDir, saved.getString("root"))
        fun reopenAt(name: String): Fixture {
            val dir = File(root, name)
            val assets = AssetStore(dir)
            val core = WorkspaceStore(File(dir, "workspace.json"), File(dir, "restore.json")) { error("must read previous process fixture") }
            val presentation = PresentationStore(dir, assets)
            return Fixture(dir, assets, core, presentation, ProfileStore(dir, assets), WorkspaceActions(core, presentation))
        }
        val cleanup = reopenAt("cleanup")
        val replacement = reopenAt("replacement")
        return JSONArray().put(obj("id" to "M01-process-reopen-closed-marker", "passed" to (cleanup.media.current(saved.getString("closedId")) == null)))
            .put(obj("id" to "M01-process-reopen-invalidated-generation", "passed" to (replacement.media.current(saved.getString("previewId")) == null && replacement.media.current(saved.getString("pickerId")) == null && replacement.media.current(saved.getString("preparedId")) == null)))
            .put(obj("id" to "M01-process-reopen-formal-images-preserved", "passed" to (replacement.presentation.cover(saved.getString("tripId")) == saved.getString("coverAssetId") &&
                replacement.profiles.profile(ProfileRole.user)!!.getString("avatarAssetId") == saved.getString("avatarAssetId") && replacement.assets.file(saved.getString("avatarAssetId")).isFile)))
    }
}

package me.travel.journal.repairs

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelStore
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.ui.export.ArtifactUiModel
import me.travel.journal.ui.export.ArtifactPageStage
import org.json.JSONArray

/** Synthetic workspace and local content URIs only. Never uses credentials or supplier APIs. */
object WarmArtifactChecks {
    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, pass: Boolean) { results.put(obj("id" to id, "passed" to pass)) }
        val directory = File(context.filesDir, "qa-artifact-${uid()}").apply { mkdirs() }
        val empty = obj("trips" to JSONArray(), "activeTripId" to org.json.JSONObject.NULL)
        val workspace = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { export(empty) }
        val assets = AssetStore(directory)
        val presentation = PresentationStore(directory, assets)
        val actions = ArtifactActions(context, workspace, presentation)
        fun read(ref: ArtifactRef): String = context.contentResolver.openInputStream(Uri.parse(ref.contentUri))!!.bufferedReader().use { it.readText() }
        val emptyFile = actions.exportWorkspace()
        check("M02-empty-v6-json", parse(read(emptyFile)).getJSONArray("trips").length() == 0 && emptyFile.mimeType == "application/json")
        val trip = trip("真实长图测试", "测试城")
        val days = trip.getJSONArray("days")
        val first = days.getJSONObject(0)
        first.getJSONArray("events").put(obj("id" to "event", "title" to "首日活动", "note" to "备注内容\n另一行",
            "routeToNext" to obj("mode" to "driving")))
        days.put(day("第二天").put("events", JSONArray().put(obj("id" to "second", "title" to "第二日活动"))))
        trip.getJSONArray("unscheduled").put(obj("id" to "unplanned", "title" to "未排期活动"))
        workspace.replace(obj("trips" to JSONArray().put(trip), "activeTripId" to trip.getString("id")), false)
        val green = Bitmap.createBitmap(200, 100, Bitmap.Config.RGB_565).apply { eraseColor(Color.GREEN) }
        val coverFile = File(directory, "cover.png")
        coverFile.outputStream().use { green.compress(Bitmap.CompressFormat.PNG, 100, it) }; green.recycle()
        val asset = coverFile.inputStream().use(assets::prepare)
        presentation.setCover(trip.getString("id"), asset)
        presentation.upsertCustomInfo(trip.getString("id"), "event", CustomInfo("info", "note", "门票", "已预约\n携带证件"))
        val core = actions.exportWorkspace()
        check("M02-json-core-only", parse(read(core)).getJSONArray("trips").getJSONObject(0).title() == trip.title() &&
            !read(core).contains("coverAssetId") && !read(core).contains("customInfo"))
        val png = actions.renderLongImage(trip.getString("id"), LongImageOptions())
        val image = context.contentResolver.openInputStream(Uri.parse(png.contentUri)).use { BitmapFactory.decodeStream(it) }!!
        check("M02-real-png-open", png.contentUri.startsWith("content://${context.packageName}.files/") && image.width == 900 && image.height > 100)
        var minX = image.width; var maxX = 0; var minY = image.height; var maxY = 0
        for (y in 0 until image.height step 2) for (x in 0 until image.width step 2) {
            val color = image.getPixel(x, y)
            if (Color.green(color) > 220 && Color.red(color) < 20 && Color.blue(color) < 20) {
                minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y)
            }
        }
        check("M02-cover-aspect-ratio", maxY > minY && kotlin.math.abs((maxX - minX).toDouble() / (maxY - minY) - 2.0) < .05)
        val baseline = renderImage(trip, false, false, false)
        val details = renderLongImage(trip, LongImageOptions(notes = false), presentation.snapshot()!!.getJSONObject("trips").getJSONObject(trip.getString("id")))
        check("M02-custom-details-rendered", details.height > baseline.height)
        val oneDay = renderLongImage(trip, LongImageOptions(dayId = first.getString("id"), notes = false))
        check("M02-day-scope", oneDay.height < baseline.height)
        val unscheduled = renderLongImage(trip, LongImageOptions(dayId = "", notes = false))
        check("M02-unscheduled-scope", unscheduled.height < baseline.height)
        unscheduled.recycle()
        val longTitle = org.json.JSONObject(trip.toString()).put("title", "长中文标题".repeat(32))
        val titleImage = renderImage(longTitle, false, false, false)
        check("M02-long-title-wraps", titleImage.height > baseline.height)
        baseline.recycle(); details.recycle(); oneDay.recycle(); titleImage.recycle(); image.recycle()
        val target = File(context.cacheDir, "shared/qa-${uid()}.json")
        val targetUri = FileProvider.getUriForFile(context, context.packageName + ".files", target)
        val saved = ArtifactFiles.saveDocument(context, core, targetUri)
        check("M02-saf-write-is-file-status", saved.status == ArtifactSystemStatus.savedToFile && parse(target.readText()).getJSONArray("trips").length() == 1)
        check("M02-saf-cancel-distinct", ArtifactFiles.saveDocument(context, core, null).status == ArtifactSystemStatus.cancelled)
        val chooser = ArtifactFiles.shareIntent(png)
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        check("M02-share-content-read-grant", send.type == "image/png" && send.clipData?.getItemAt(0)?.uri == Uri.parse(png.contentUri) &&
            send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val jsonSend = ArtifactFiles.shareIntent(core).getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        check("M02-json-share-content-uri", jsonSend.type == "application/json" && jsonSend.clipData?.getItemAt(0)?.uri == Uri.parse(core.contentUri))
        val secondTrip = org.json.JSONObject(trip.toString()).put("id", "second-trip").put("title", "第二条行程")
        workspace.replace(obj("trips" to JSONArray().put(trip).put(secondTrip), "activeTripId" to "second-trip"), false)
        val owner = ViewModelStore()
        val model = withContext(Dispatchers.Main) { ArtifactUiModel().also { owner.put("artifact", it) } }
        suspend fun idle() = withContext(Dispatchers.Main) { withTimeout(5000) { while (model.state.busy) delay(10) } }
        withContext(Dispatchers.Main) { model.open(actions, "entry-A", trip.getString("id"), null) }
        idle()
        withContext(Dispatchers.Main) {
            model.format(true); model.generate("entry-A")
            model.open(actions, "entry-B", "second-trip", null)
        }
        idle()
        withContext(Dispatchers.Main) {
            check("M02-new-entry-rebinds-real-trip", model.state.entryId == "entry-B" && model.state.choices.tripTitle == "第二条行程" &&
                model.state.artifact == null && !model.state.json && model.state.message.isEmpty())
            model.generate("entry-B")
        }
        idle()
        val generated = model.state.artifact!!
        val callbackTarget = File(context.cacheDir, "shared/old-callback-${uid()}.png")
        val callbackUri = FileProvider.getUriForFile(context, context.packageName + ".files", callbackTarget)
        var cancelledTicket: String? = null
        withContext(Dispatchers.Main) {
            model.beginSystem("entry-B")
            cancelledTicket = model.systemRequest("entry-B")?.ticket
            model.open(actions, "entry-B", trip.getString("id"), "ignored-on-rotation")
            check("M02-same-entry-keeps-file-and-pending", model.state.artifact == generated && model.state.waitingSystem && model.state.choices.tripTitle == "第二条行程")
            model.documentResult(context, "entry-A", callbackUri, cancelledTicket)
            model.permissionResult(context, "entry-A", true, cancelledTicket)
            model.shareLaunched("entry-A"); model.systemLaunchFailed("entry-A")
            check("M02-old-callback-cannot-take-new-pending", model.state.waitingSystem && model.state.result == null && !callbackTarget.exists())
            model.documentResult(context, "entry-B", null, cancelledTicket)
        }
        idle()
        check("M02-current-entry-cancel-delivered", model.state.result?.status == ArtifactSystemStatus.cancelled && !model.state.waitingSystem)
        val renamed = File(context.cacheDir, "shared/renamed-${uid()}.png")
        val renamedUri = FileProvider.getUriForFile(context, context.packageName + ".files", renamed)
        var savedTicket: String? = null
        withContext(Dispatchers.Main) {
            model.beginSystem("entry-B")
            savedTicket = model.systemRequest("entry-B")?.ticket
            model.documentResult(context, "entry-B", callbackUri, cancelledTicket)
            check("M02-duplicate-cancelled-ticket-cannot-consume-next-attempt", cancelledTicket != null &&
                savedTicket != cancelledTicket && model.state.waitingSystem && !callbackTarget.exists())
            model.documentResult(context, "entry-B", renamedUri, savedTicket)
        }
        idle()
        withContext(Dispatchers.Main) {
            val savedResult = model.savedResult
            model.documentResult(context, "entry-B", callbackUri, savedTicket)
            check("M02-saved-ticket-is-consumed-once", model.savedResult == savedResult && !callbackTarget.exists())
            check("M02-saved-sheet-uses-written-file-name", savedResult?.status == ArtifactSystemStatus.savedToFile &&
                model.state.stage == ArtifactPageStage.saved && model.state.savedDisplayName == renamed.name)
            model.showShare()
            model.shareLaunched("entry-B")
            val keepSavedBehindShare = model.state.stage == ArtifactPageStage.share && model.savedResult == savedResult
            model.back("entry-B")
            check("M02-share-returns-to-actual-saved-sheet", keepSavedBehindShare && model.state.stage == ArtifactPageStage.saved &&
                model.savedResult == savedResult && model.state.artifact == generated)
            model.back("entry-B")
        }
        withContext(Dispatchers.Main) {
            model.invalidate("entry-A")
            check("M02-removing-old-entry-preserves-new", model.state.entryId == "entry-B" && model.state.artifact == generated)
            model.invalidate("entry-B")
            model.documentResult(context, "entry-B", callbackUri, savedTicket)
            check("M02-invalid-entry-ends-session", model.state.entryId == null && model.state.artifact == null && !model.state.busy && !callbackTarget.exists())
            model.openPreview("conversation-artifact", generated)
            val openedExisting = model.state.stage == ArtifactPageStage.preview && model.state.artifact == generated && !model.state.busy
            check("M02-existing-artifact-returns-to-caller", openedExisting && model.back("conversation-artifact") && model.state.entryId == null)
            owner.clear()
        }
        results
    }

    /** Separate real-media phase: creates one synthetic image; leaves it for human review/removal. */
    @JvmStatic fun album(context: Context): JSONArray = runBlocking {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "qa-album-${uid()}.png")
        val bitmap = Bitmap.createBitmap(30, 20, Bitmap.Config.RGB_565).apply { eraseColor(Color.GREEN) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
        val ref = ArtifactRef(uid(), FileProvider.getUriForFile(context, context.packageName + ".files", file).toString(), "image/png", "测试长图.png")
        val result = ArtifactFiles.saveAlbum(context, ref)
        val denied = ArtifactFiles.needsAlbumPermission(context)
        val readable = if (result.status == ArtifactSystemStatus.savedToAlbum) context.contentResolver.openInputStream(Uri.parse(result.uri)).use {
            val image = BitmapFactory.decodeStream(it)
            (image?.width == 30 && image.height == 20).also { image?.recycle() }
        } else false
        JSONArray().put(obj("id" to if (denied) "M02-album-permission-denied" else "M02-album-real-write",
            "passed" to if (denied) result.status == ArtifactSystemStatus.permissionDenied else readable,
            "status" to result.status.name, "uri" to result.uri))
    }
}

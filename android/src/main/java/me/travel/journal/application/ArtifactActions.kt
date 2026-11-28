package me.travel.journal.application

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.data.PresentationStore
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.platform.ExportBasemap
import org.json.JSONObject

data class ArtifactRef(val localId: String, val contentUri: String, val mimeType: String, val displayName: String)
data class ArtifactChoices(val tripTitle: String, val days: List<Pair<String, String>>)

/** Same real file-producing operations for manual and Agent callers. No activity launches or API calls. */
class ArtifactActions(context: Context, private val workspace: WorkspaceStore, private val presentation: PresentationStore) {
    private val app = context.applicationContext
    private val directory = File(app.cacheDir, "shared").apply { mkdirs() }
    private val basemap = ExportBasemap(app.assets)

    fun choices(tripId: String?): ArtifactChoices = workspace.withSnapshot { core ->
        val trip = core?.getJSONArray("trips")?.let(::objects)?.firstOrNull { it.getString("id") == tripId }
        ArtifactChoices(trip?.title().orEmpty(), trip?.getJSONArray("days")?.let(::objects)?.mapIndexed { i, day ->
            day.getString("id") to "Day ${i + 1} · ${day.title()}"
        }.orEmpty())
    }

    suspend fun exportWorkspace(): ArtifactRef = withContext(Dispatchers.IO) {
        val text = workspace.withSnapshot { export(it ?: throw IOException("请先恢复工作区")) }
        ensureActive()
        create("application/json", "行程工作区.json") { it.writeText(text, Charsets.UTF_8) }
    }

    suspend fun renderLongImage(tripId: String, options: LongImageOptions): ArtifactRef = withContext(Dispatchers.IO) {
        // Same lock order as full backup/restore. Assets are immutable and remain readable after release.
        val snapshot = workspace.withSnapshot { core -> presentation.withSnapshot { extension ->
            val trip = core?.getJSONArray("trips")?.let(::objects)?.firstOrNull { it.getString("id") == tripId }
                ?: throw IllegalArgumentException("行程已不存在")
            val details = (extension ?: throw IOException("详情扩展无法读取")).getJSONObject("trips").optJSONObject(tripId)
            trip to details
        } }
        ensureActive()
        val (trip, details) = snapshot
        val coverId = details?.optString("coverAssetId")?.takeIf(String::isNotEmpty)
        val cover = coverId?.let { id ->
            val file = presentation.assets.file(id)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("封面图片无法读取")
            val decode = BitmapFactory.Options().apply {
                inSampleSize = 1
                inPreferredConfig = Bitmap.Config.RGB_565
                while (bounds.outWidth / (inSampleSize * 2) >= 900 || bounds.outHeight / (inSampleSize * 2) >= 540) inSampleSize *= 2
            }
            BitmapFactory.decodeFile(file.path, decode) ?: throw IOException("封面图片无法读取")
        }
        try {
            val image = me.travel.journal.renderLongImage(trip, options, details, cover, basemap)
            try {
                ensureActive()
                val title = trip.title().replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(64).ifBlank { "行程" }
                create("image/png", "$title.png") { file -> file.outputStream().use {
                    if (!image.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("图片无法生成")
                } }
            } finally { image.recycle() }
        } finally { cover?.recycle() }
    }

    /** Only generated files are exposed. The URI authority follows the actual installed applicationId. */
    private fun create(mime: String, displayName: String, write: (File) -> Unit): ArtifactRef {
        val id = uid()
        val extension = if (mime == "image/png") "png" else "json"
        val file = File(directory, "$id.$extension")
        write(file)
        file.inputStream().use { if (it.read() == -1) throw IOException("文件为空") }
        val uri = FileProvider.getUriForFile(app, app.packageName + ".files", file, displayName)
        return ArtifactRef(id, uri.toString(), mime, displayName)
    }
}

package me.travel.journal.platform

import android.Manifest
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.application.ArtifactRef
import me.travel.journal.uid

enum class ArtifactSystemStatus { savedToFile, savedToAlbum, launched, cancelled, permissionDenied, failed }
data class ArtifactSystemResult(val status: ArtifactSystemStatus, val message: String, val uri: String? = null)

object ArtifactFiles {
    fun needsAlbumPermission(context: Context): Boolean = Build.VERSION.SDK_INT <= 28 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    suspend fun saveDocument(context: Context, artifact: ArtifactRef, target: Uri?): ArtifactSystemResult = withContext(Dispatchers.IO) {
        if (target == null) return@withContext ArtifactSystemResult(ArtifactSystemStatus.cancelled, "已取消选择文件位置")
        context.contentResolver.openInputStream(Uri.parse(artifact.contentUri)).use { input ->
            if (input == null) throw IOException("生成文件无法打开")
            val output = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("所选位置无法写入")
            output.use { input.copyTo(it) }
        }
        ArtifactSystemResult(ArtifactSystemStatus.savedToFile, "已保存到文件位置", target.toString())
    }

    suspend fun saveAlbum(context: Context, artifact: ArtifactRef): ArtifactSystemResult = withContext(Dispatchers.IO) {
        require(artifact.mimeType == "image/png")
        if (needsAlbumPermission(context)) return@withContext ArtifactSystemResult(ArtifactSystemStatus.permissionDenied, "未获相册写入权限，可改存到文件位置")
        val resolver = context.contentResolver
        // Open the actual generated PNG before allocating a new media item.
        val input = resolver.openInputStream(Uri.parse(artifact.contentUri)) ?: throw IOException("生成图片无法打开")
        input.use { source ->
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, artifact.displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/随行手账")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                } else {
                    val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "随行手账")
                    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("相册目录无法写入")
                    put(MediaStore.Images.Media.DATA, File(folder, uid() + ".png").path)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IOException("无法创建相册图片")
            var completed = false
            try {
                val output = resolver.openOutputStream(uri, "w") ?: throw IOException("相册图片无法写入")
                output.use { source.copyTo(it) }
                if (Build.VERSION.SDK_INT >= 29 && resolver.update(uri, ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }, null, null) != 1) throw IOException("相册图片尚未完成")
                completed = true
                ArtifactSystemResult(ArtifactSystemStatus.savedToAlbum, "已保存到相册", uri.toString())
            } finally {
                // Product transaction rollback: exclusively the media row allocated by this insert.
                if (!completed) resolver.delete(uri, null, null)
            }
        }
    }

    fun shareIntent(artifact: ArtifactRef): Intent {
        val uri = Uri.parse(artifact.contentUri)
        val send = Intent(Intent.ACTION_SEND).setType(artifact.mimeType).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(artifact.displayName, uri) }
        return Intent.createChooser(send, "分享行程").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

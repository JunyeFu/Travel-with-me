package me.travel.journal.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import java.io.File
import java.io.IOException
import kotlin.math.ceil

object PhotoRaster {
    // A 2048px working image bounds decoding memory while supporting the 1440x560 cover output.
    private const val MAX_EDGE = 2048

    fun decode(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("照片无法解码，请重新选择")
        val orientation = ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            .let { if (it == ExifInterface.ORIENTATION_UNDEFINED) ExifInterface.ORIENTATION_NORMAL else it }
        if (orientation !in 1..8) throw IOException("照片方向无效，请重新选择")
        var sample = 1
        while (ceil(bounds.outWidth.toDouble() / sample) > MAX_EDGE || ceil(bounds.outHeight.toDouble() / sample) > MAX_EDGE) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inSampleSize = sample; inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: throw IOException("照片无法解码，请重新选择")
        if (orientation == 1) return bitmap
        val corrected = orient(bitmap, orientation)
        bitmap.recycle()
        return corrected
    }

    fun orient(source: Bitmap, orientation: Int): Bitmap {
        val swapped = orientation in 5..8
        val output = Bitmap.createBitmap(if (swapped) source.height else source.width,
            if (swapped) source.width else source.height, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(source, Matrix().apply { setValues(exifMatrix(orientation, source.width, source.height)) }, Paint())
        return output
    }

    fun crop(source: Bitmap, geometry: CropGeometry): Bitmap {
        val (width, height) = geometry.outputSize()
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(source, Matrix().apply { setValues(geometry.matrix(width.toDouble(), height.toDouble())) },
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return output
    }
}

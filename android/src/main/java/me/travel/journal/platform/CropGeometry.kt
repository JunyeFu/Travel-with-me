package me.travel.journal.platform

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class CropRatio(val width: Int, val height: Int) {
    Cover(18, 7), Avatar(1, 1);
    val value get() = width.toDouble() / height
}

/** Focus is in EXIF-corrected source coordinates; zoom is relative to the minimum covering scale. */
data class CropTransform(
    val quarterTurns: Int = 0,
    val fineDegrees: Double = 0.0,
    val zoom: Double = 1.0,
    val focusX: Double = .5,
    val focusY: Double = .5,
) {
    val degrees get() = quarterTurns * 90.0 + fineDegrees
    fun valid() = quarterTurns in 0..3 && fineDegrees.isFinite() && fineDegrees in -45.0..45.0 &&
        zoom.isFinite() && zoom in 1.0..8.0 && focusX.isFinite() && focusY.isFinite()
}

data class CropPoint(val x: Double, val y: Double)

/** Frame width=ratio, height=1. The same placement drives the editor and raster output. */
class CropGeometry(val width: Int, val height: Int, val ratio: CropRatio, requested: CropTransform) {
    private val radians = Math.toRadians(requested.degrees)
    private val c = cos(radians)
    private val s = sin(radians)
    private val minimumScale = max((ratio.value * abs(c) + abs(s)) / width,
        (ratio.value * abs(s) + abs(c)) / height)
    val scale = minimumScale * requested.zoom
    private val halfX = (ratio.value * abs(c) + abs(s)) / (2 * scale * width)
    private val halfY = (ratio.value * abs(s) + abs(c)) / (2 * scale * height)
    val transform = requested.copy(
        focusX = requested.focusX.coerceIn(halfX.coerceAtMost(.5), (1 - halfX).coerceAtLeast(.5)),
        focusY = requested.focusY.coerceIn(halfY.coerceAtMost(.5), (1 - halfY).coerceAtLeast(.5)),
    )

    fun frameToSource(x: Double, y: Double): CropPoint {
        val dx = x - ratio.value / 2
        val dy = y - .5
        return CropPoint(transform.focusX * width + (c * dx + s * dy) / scale,
            transform.focusY * height + (-s * dx + c * dy) / scale)
    }

    fun sourceToFrame(x: Double, y: Double): CropPoint {
        val dx = x - transform.focusX * width
        val dy = y - transform.focusY * height
        return CropPoint(ratio.value / 2 + scale * (c * dx - s * dy), .5 + scale * (s * dx + c * dy))
    }

    /** Pan fractions refer to the fixed frame, not the surrounding dark editor area. */
    fun pan(xFraction: Double, yFraction: Double): CropTransform {
        val dx = xFraction * ratio.value
        val dy = yFraction
        return CropGeometry(width, height, ratio, transform.copy(
            focusX = transform.focusX - (c * dx + s * dy) / (scale * width),
            focusY = transform.focusY - (-s * dx + c * dy) / (scale * height),
        )).transform
    }

    fun zoom(factor: Double, anchorX: Double = .5, anchorY: Double = .5): CropTransform {
        val anchor = frameToSource(anchorX * ratio.value, anchorY)
        val next = transform.copy(zoom = (transform.zoom * factor).coerceIn(1.0, 8.0))
        val nextScale = minimumScale * next.zoom
        val dx = anchorX * ratio.value - ratio.value / 2
        val dy = anchorY - .5
        return CropGeometry(width, height, ratio, next.copy(
            focusX = (anchor.x - (c * dx + s * dy) / nextScale) / width,
            focusY = (anchor.y - (-s * dx + c * dy) / nextScale) / height,
        )).transform
    }

    fun rotate(quarterDelta: Int = 0, fineDegrees: Double = transform.fineDegrees): CropTransform =
        CropGeometry(width, height, ratio, transform.copy(
            quarterTurns = Math.floorMod(transform.quarterTurns + quarterDelta, 4), fineDegrees = fineDegrees,
        )).transform

    fun gesture(panX: Double, panY: Double, zoomFactor: Double, rotation: Double, anchorX: Double, anchorY: Double): CropTransform {
        val anchor = frameToSource(anchorX * ratio.value, anchorY)
        var fine = transform.fineDegrees + rotation
        var quarters = transform.quarterTurns
        while (fine > 45) { fine -= 90; quarters++ }
        while (fine < -45) { fine += 90; quarters-- }
        val next = CropGeometry(width, height, ratio, transform.copy(quarterTurns = Math.floorMod(quarters, 4),
            fineDegrees = fine, zoom = (transform.zoom * zoomFactor).coerceIn(1.0, 8.0)))
        val after = next.frameToSource(anchorX * ratio.value, anchorY)
        val focused = CropGeometry(width, height, ratio, next.transform.copy(
            focusX = next.transform.focusX + (anchor.x - after.x) / width,
            focusY = next.transform.focusY + (anchor.y - after.y) / height))
        return focused.pan(panX, panY)
    }

    /** Android Matrix values, using a uniform scale. Frame aspect is controlled by the caller. */
    fun matrix(frameWidth: Double, frameHeight: Double): FloatArray {
        val k = scale * frameHeight
        return floatArrayOf((k * c).toFloat(), (-k * s).toFloat(),
            (frameWidth / 2 - k * c * transform.focusX * width + k * s * transform.focusY * height).toFloat(),
            (k * s).toFloat(), (k * c).toFloat(),
            (frameHeight / 2 - k * s * transform.focusX * width - k * c * transform.focusY * height).toFloat(),
            0f, 0f, 1f)
    }

    /** Exact integer aspect ratio and no upscaling of the decoded source. */
    fun outputSize(): Pair<Int, Int> {
        val cap = if (ratio == CropRatio.Cover) 1440 else 512
        val units = floor(min(cap.toDouble() / ratio.width, min(cap.toDouble() / ratio.height, 1 / (scale * ratio.height)))).toInt()
        require(units >= 1) { "当前取景分辨率过低，请缩小照片或重新选择" }
        return ratio.width * units to ratio.height * units
    }
}

/** Pixel-boundary transforms for all eight EXIF orientations, including both diagonal mirrors. */
fun exifMatrix(orientation: Int, width: Int, height: Int): FloatArray = when (orientation) {
    1 -> floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    2 -> floatArrayOf(-1f, 0f, width.toFloat(), 0f, 1f, 0f, 0f, 0f, 1f)
    3 -> floatArrayOf(-1f, 0f, width.toFloat(), 0f, -1f, height.toFloat(), 0f, 0f, 1f)
    4 -> floatArrayOf(1f, 0f, 0f, 0f, -1f, height.toFloat(), 0f, 0f, 1f)
    5 -> floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
    6 -> floatArrayOf(0f, -1f, height.toFloat(), 1f, 0f, 0f, 0f, 0f, 1f)
    7 -> floatArrayOf(0f, -1f, height.toFloat(), -1f, 0f, width.toFloat(), 0f, 0f, 1f)
    8 -> floatArrayOf(0f, 1f, 0f, -1f, 0f, width.toFloat(), 0f, 0f, 1f)
    else -> throw IllegalArgumentException("照片方向无效，请重新选择")
}

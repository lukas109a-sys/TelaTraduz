package com.telatraduz.app.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.telatraduz.app.data.BoxRect
import kotlin.math.roundToInt

/**
 * Improves OCR accuracy for small game subtitles and comic speech bubbles,
 * and samples the surrounding background color of each detected text box
 * so translated overlays blend naturally into manga bubbles and dark games.
 */
object ImagePreprocessor {

    /**
     * Upscales small captures slightly and gently boosts contrast for sharper OCR glyphs.
     * Avoids over-scaling huge screenshots to prevent OOM and latency spikes.
     */
    fun prepareForOcr(source: Bitmap, upscaleSmallText: Boolean): Pair<Bitmap, Float> {
        if (!upscaleSmallText) return source to 1f

        val maxSide = maxOf(source.width, source.height)
        val scale = when {
            maxSide < 900 -> 1.75f
            maxSide < 1400 -> 1.35f
            else -> 1f
        }

        if (scale <= 1.01f) {
            return source to 1f
        }

        val targetW = (source.width * scale).roundToInt().coerceAtMost(2400)
        val targetH = (source.height * scale).roundToInt().coerceAtMost(3200)
        val actualScale = targetW.toFloat() / source.width.toFloat()

        val scaled = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Subtle contrast & clarity boost (1.12x) without destroying thin CJK strokes
        val contrast = 1.12f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, null, android.graphics.Rect(0, 0, targetW, targetH), paint)
        return scaled to actualScale
    }

    /**
     * Samples the border ring around a detected text box to estimate the bubble/panel background color
     * and perceived luminance (0f = pure black, 1f = pure white).
     */
    fun sampleBackground(bitmap: Bitmap, box: BoxRect): Pair<Int, Float> {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 4 || h <= 4) return 0xEE181B24.toInt() to 0.1f

        val pad = 4
        val left = (box.left.toInt() - pad).coerceIn(0, w - 1)
        val right = (box.right.toInt() + pad).coerceIn(0, w - 1)
        val top = (box.top.toInt() - pad).coerceIn(0, h - 1)
        val bottom = (box.bottom.toInt() + pad).coerceIn(0, h - 1)

        val samples = ArrayList<Int>(36)
        val steps = 8
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val sx = (left + (right - left) * frac).toInt().coerceIn(0, w - 1)
            val sy = (top + (bottom - top) * frac).toInt().coerceIn(0, h - 1)
            samples.add(bitmap.getPixel(sx, top))
            samples.add(bitmap.getPixel(sx, bottom))
            samples.add(bitmap.getPixel(left, sy))
            samples.add(bitmap.getPixel(right, sy))
        }

        if (samples.isEmpty()) return 0xEE181B24.toInt() to 0.1f
        val analysis = InpaintingMath.analyzeSamples(samples)
        val argb = Color.argb(
            245,
            Color.red(analysis.medianArgb),
            Color.green(analysis.medianArgb),
            Color.blue(analysis.medianArgb)
        )
        return argb to analysis.luma
    }
}

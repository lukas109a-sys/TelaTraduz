package com.telatraduz.app.ocr

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure Kotlin color statistics for smart text erasure (inpainting) — testable on the JVM.
 * Uses median RGB instead of mean so thin dark comic borders or stray glyphs around
 * a text box do not tint the reconstructed background.
 */
object InpaintingMath {

    data class BorderAnalysis(
        val medianArgb: Int,
        val variance: Float,
        val isUniform: Boolean,
        val luma: Float
    )

    fun analyzeSamples(argbSamples: List<Int>, uniformThreshold: Float = 24f): BorderAnalysis {
        if (argbSamples.isEmpty()) {
            return BorderAnalysis(0xFFFFFFFF.toInt(), 0f, true, 1f)
        }
        val rs = IntArray(argbSamples.size)
        val gs = IntArray(argbSamples.size)
        val bs = IntArray(argbSamples.size)
        for (i in argbSamples.indices) {
            val c = argbSamples[i]
            rs[i] = (c ushr 16) and 0xFF
            gs[i] = (c ushr 8) and 0xFF
            bs[i] = c and 0xFF
        }
        rs.sort()
        gs.sort()
        bs.sort()
        val mid = argbSamples.size / 2
        val mr = rs[mid]
        val mg = gs[mid]
        val mb = bs[mid]

        // Compute RMS deviation from the median RGB to detect uniform bubbles vs gradients/photos
        var sqSum = 0.0
        for (i in argbSamples.indices) {
            val dr = ((argbSamples[i] ushr 16) and 0xFF) - mr
            val dg = ((argbSamples[i] ushr 8) and 0xFF) - mg
            val db = (argbSamples[i] and 0xFF) - mb
            sqSum += (dr * dr + dg * dg + db * db).toDouble() / 3.0
        }
        val stdDev = sqrt(sqSum / argbSamples.size).toFloat()
        val luma = (0.299f * mr + 0.587f * mg + 0.114f * mb) / 255f
        val medianArgb = (0xFF shl 24) or (mr shl 16) or (mg shl 8) or mb

        return BorderAnalysis(
            medianArgb = medianArgb,
            variance = stdDev,
            isUniform = stdDev <= uniformThreshold,
            luma = luma
        )
    }

    /**
     * Bilinearly blends four edge colors (left, right, top, bottom) at normalized coordinates (u, v) in [0, 1].
     * Produces smooth gradient reconstruction over sky, UI banners, and shaded game bars.
     */
    fun bilinearEdgeColor(
        leftArgb: Int,
        rightArgb: Int,
        topArgb: Int,
        bottomArgb: Int,
        u: Float,
        v: Float
    ): Int {
        val uc = u.coerceIn(0f, 1f)
        val vc = v.coerceIn(0f, 1f)
        val rH = lerp((leftArgb ushr 16) and 0xFF, (rightArgb ushr 16) and 0xFF, uc)
        val gH = lerp((leftArgb ushr 8) and 0xFF, (rightArgb ushr 8) and 0xFF, uc)
        val bH = lerp(leftArgb and 0xFF, rightArgb and 0xFF, uc)

        val rV = lerp((topArgb ushr 16) and 0xFF, (bottomArgb ushr 16) and 0xFF, vc)
        val gV = lerp((topArgb ushr 8) and 0xFF, (bottomArgb ushr 8) and 0xFF, vc)
        val bV = lerp(topArgb and 0xFF, bottomArgb and 0xFF, vc)

        // Blend horizontal and vertical edge estimates equally
        val r = ((rH + rV) * 0.5f).toInt().coerceIn(0, 255)
        val g = ((gH + gV) * 0.5f).toInt().coerceIn(0, 255)
        val b = ((bH + bV) * 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Rejects outlier border pixels (like a thin black speech-bubble outline touching one side)
     * when estimating the true interior background color.
     */
    fun isNearMedian(argb: Int, medianArgb: Int, maxChannelDiff: Int = 55): Boolean {
        val dr = abs(((argb ushr 16) and 0xFF) - ((medianArgb ushr 16) and 0xFF))
        val dg = abs(((argb ushr 8) and 0xFF) - ((medianArgb ushr 8) and 0xFF))
        val db = abs((argb and 0xFF) - (medianArgb and 0xFF))
        return dr <= maxChannelDiff && dg <= maxChannelDiff && db <= maxChannelDiff
    }

    private fun lerp(a: Int, b: Int, t: Float): Float = a + (b - a) * t
}

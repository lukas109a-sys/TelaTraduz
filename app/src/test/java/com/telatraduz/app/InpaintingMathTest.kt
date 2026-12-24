package com.telatraduz.app

import com.telatraduz.app.ocr.InpaintingMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InpaintingMathTest {

    @Test
    fun `median sampling ignores thin dark comic border outliers`() {
        val white = 0xFFFFFFFF.toInt()
        val blackBorder = 0xFF101010.toInt()
        val samples = listOf(white, white, white, white, white, white, blackBorder)

        val result = InpaintingMath.analyzeSamples(samples)

        assertEquals(white, result.medianArgb)
        assertTrue(result.luma > 0.95f)
    }

    @Test
    fun `uniform white speech bubble is detected as uniform`() {
        val samples = List(12) { 0xFFFCFCFC.toInt() }
        val result = InpaintingMath.analyzeSamples(samples)
        assertTrue(result.isUniform)
    }

    @Test
    fun `strong sunset gradient is detected as non-uniform for bilinear blending`() {
        val samples = listOf(
            0xFFFF9933.toInt(), 0xFFFF8822.toInt(), 0xFF223366.toInt(),
            0xFF112255.toInt(), 0xFFFFAA44.toInt(), 0xFF111827.toInt()
        )
        val result = InpaintingMath.analyzeSamples(samples)
        assertFalse(result.isUniform)
    }

    @Test
    fun `bilinear edge color blends smoothly at center`() {
        val blended = InpaintingMath.bilinearEdgeColor(
            leftArgb = 0xFF000000.toInt(),
            rightArgb = 0xFFFFFFFF.toInt(),
            topArgb = 0xFF000000.toInt(),
            bottomArgb = 0xFFFFFFFF.toInt(),
            u = 0.5f,
            v = 0.5f
        )
        val r = (blended ushr 16) and 0xFF
        val g = (blended ushr 8) and 0xFF
        val b = blended and 0xFF
        assertTrue("Expected mid-gray around 127, got $r", r in 125..129)
        assertTrue("Expected mid-gray around 127, got $g", g in 125..129)
        assertTrue("Expected mid-gray around 127, got $b", b in 125..129)
    }
}

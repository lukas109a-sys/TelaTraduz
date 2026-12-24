package com.telatraduz.app

import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.DetectedBlock
import com.telatraduz.app.layout.OverlayLayoutEngine
import com.telatraduz.app.layout.TextBlockMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayLayoutEngineTest {

    @Test
    fun `comic blocks stacked closely merge into single speech bubble`() {
        val b1 = DetectedBlock(1, "So I guess", BoxRect(100f, 100f, 260f, 125f), sampleLuma = 0.96f)
        val b2 = DetectedBlock(2, "this is my way", BoxRect(95f, 132f, 265f, 157f), sampleLuma = 0.95f)
        val other = DetectedBlock(3, "Meanwhile downstairs", BoxRect(100f, 450f, 300f, 475f), sampleLuma = 0.95f)

        val merged = TextBlockMerger.mergeBlocks(listOf(b1, b2, other), comicMode = true)

        assertEquals(2, merged.size)
        assertEquals("So I guess this is my way", merged[0].text)
        assertEquals("Meanwhile downstairs", merged[1].text)
    }

    @Test
    fun `anti-overlap separates colliding translated boxes`() {
        val blocks = listOf(
            DetectedBlock(1, "Buy", BoxRect(50f, 100f, 180f, 130f), sampleLuma = 0.9f),
            DetectedBlock(2, "Now", BoxRect(50f, 122f, 180f, 152f), sampleLuma = 0.9f),
            DetectedBlock(3, "Discount", BoxRect(50f, 144f, 180f, 174f), sampleLuma = 0.9f)
        )
        val translations = listOf(
            "Comprar este produto agora",
            "Aproveite oferta relâmpago",
            "Desconto especial de lançamento"
        )

        val placed = OverlayLayoutEngine.layout(
            blocks = blocks,
            translatedTexts = translations,
            viewportWidth = 400f,
            viewportHeight = 800f,
            comicMode = true,
            antiOverlap = true
        )

        assertEquals(3, placed.size)
        for (i in placed.indices) {
            for (j in i + 1 until placed.size) {
                assertFalse(
                    "Boxes $i and $j should not overlap: ${placed[i].displayBox} vs ${placed[j].displayBox}",
                    placed[i].displayBox.intersects(placed[j].displayBox)
                )
            }
        }
    }

    @Test
    fun `contrast text picks dark ink on light bubbles and white ink on dark games`() {
        assertEquals(0xFF12151C.toInt(), OverlayLayoutEngine.pickContrastTextColor(0.95f))
        assertEquals(0xFFFFFFFF.toInt(), OverlayLayoutEngine.pickContrastTextColor(0.12f))
    }

    @Test
    fun `vertical manga bubble expands horizontally for readable Portuguese`() {
        val verticalManga = DetectedBlock(
            id = 1,
            text = "君の名前は何ですか",
            box = BoxRect(260f, 100f, 300f, 300f),
            isVertical = true,
            sampleLuma = 0.97f
        )

        val placed = OverlayLayoutEngine.layout(
            blocks = listOf(verticalManga),
            translatedTexts = listOf("Qual é o seu nome?"),
            viewportWidth = 420f,
            viewportHeight = 800f,
            comicMode = true,
            antiOverlap = true
        )

        assertTrue(placed.first().displayBox.width > verticalManga.box.width * 1.5f)
        assertTrue(placed.first().displayBox.right <= 420f)
    }

    @Test
    fun `ui checklist rows stay individual left-aligned single lines without overlapping`() {
        val rows = listOf(
            DetectedBlock(1, "Add horror diorama style", BoxRect(160f, 100f, 920f, 152f), sampleLuma = 0.08f, lineCount = 1),
            DetectedBlock(2, "Build horror props and A/B", BoxRect(160f, 200f, 900f, 252f), sampleLuma = 0.08f, lineCount = 1),
            DetectedBlock(3, "Create Midnight Box JSON", BoxRect(160f, 300f, 880f, 352f), sampleLuma = 0.08f, lineCount = 1),
            DetectedBlock(4, "Run draft visual QA", BoxRect(160f, 400f, 760f, 452f), sampleLuma = 0.08f, lineCount = 1)
        )
        val pt = listOf(
            "Adicione estilo diorama de horror",
            "Construa adereços de horror e A/B",
            "Criar JSON da Midnight Box",
            "Execute rascunho de QA visual e corrija problemas"
        )

        val placed = OverlayLayoutEngine.layout(
            blocks = rows,
            translatedTexts = pt,
            viewportWidth = 1080f,
            viewportHeight = 2400f,
            comicMode = false,
            antiOverlap = true
        )

        assertEquals(4, placed.size)
        placed.forEachIndexed { idx, item ->
            assertTrue("Row $idx must be left-aligned", item.leftAligned)
            assertTrue("Row $idx must stay single-line", item.singleLine)
            assertEquals(1, item.lines.size)
            assertTrue("Row $idx must not cover left checkbox icon", item.displayBox.left >= 140f)
            if (idx > 0) {
                assertFalse(
                    "Row $idx overlaps previous row",
                    item.displayBox.intersects(placed[idx - 1].displayBox)
                )
            }
        }
    }
}

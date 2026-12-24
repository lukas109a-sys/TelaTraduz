package com.telatraduz.app.layout

import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.DetectedBlock
import com.telatraduz.app.data.PlacedTranslation
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin anti-overlap layout engine.
 * Directly solves the #1 readability issue reported in EZ Screen Translator reviews:
 * overlapping translated words in comics, manga, shopping apps, and small UI buttons.
 */
object OverlayLayoutEngine {

    private const val CHAR_WIDTH_FACTOR = 0.56f
    private const val LINE_HEIGHT_FACTOR = 1.24f

    fun layout(
        blocks: List<DetectedBlock>,
        translatedTexts: List<String>,
        viewportWidth: Float,
        viewportHeight: Float,
        fontScale: Float = 1.0f,
        comicMode: Boolean = true,
        antiOverlap: Boolean = true,
        overlayAlpha: Float = 0.92f
    ): List<PlacedTranslation> {
        if (blocks.isEmpty()) return emptyList()

        val safeW = viewportWidth.coerceAtLeast(200f)
        val safeH = viewportHeight.coerceAtLeast(200f)
        val minPadding = 6f
        val marginBetweenBoxes = if (comicMode) 6f else 4f

        val drafts = blocks.mapIndexed { idx, block ->
            val translated = translatedTexts.getOrNull(idx)?.trim().orEmpty().ifEmpty { block.text }
            val fit = fitTextInBox(
                text = translated,
                original = block.box,
                viewportWidth = safeW,
                viewportHeight = safeH,
                fontScale = fontScale,
                comicMode = comicMode,
                isVerticalSource = block.isVertical,
                padding = minPadding
            )
            val bgColor = applyAlpha(block.backgroundColor, overlayAlpha)
            val textColor = pickContrastTextColor(block.sampleLuma)

            PlacedTranslation(
                id = block.id,
                originalText = block.text,
                translatedText = translated,
                originalBox = block.box,
                displayBox = fit.box,
                fontSizePx = fit.fontSizePx,
                lines = fit.lines,
                backgroundColor = bgColor,
                textColor = textColor,
                isVerticalSource = block.isVertical
            )
        }.sortedBy { it.originalBox.top }
            .toMutableList()

        if (!antiOverlap || drafts.size <= 1) return drafts

        // Iterative collision resolution: push colliding boxes gently down/up or shrink slightly
        val maxIterations = 10
        repeat(maxIterations) {
            var hadCollision = false
            for (i in drafts.indices) {
                for (j in i + 1 until drafts.size) {
                    val a = drafts[i]
                    val b = drafts[j]
                    if (a.displayBox.intersects(b.displayBox, padding = marginBetweenBoxes)) {
                        hadCollision = true
                        val overlapX = min(a.displayBox.right, b.displayBox.right) -
                            max(a.displayBox.left, b.displayBox.left) + marginBetweenBoxes
                        val overlapY = min(a.displayBox.bottom, b.displayBox.bottom) -
                            max(a.displayBox.top, b.displayBox.top) + marginBetweenBoxes

                        if (overlapY <= overlapX * 1.4f) {
                            // Prefer pushing vertically (most natural in comics, news feeds & chats)
                            val pushDown = ceil(overlapY / 2f)
                            val shiftedA = clampToViewport(a.displayBox.shift(0f, -pushDown), safeW, safeH)
                            val shiftedB = clampToViewport(b.displayBox.shift(0f, pushDown), safeW, safeH)

                            // If viewport boundary kept them colliding, push remaining delta downward or shrink
                            if (shiftedA.intersects(shiftedB, padding = 1f)) {
                                val extra = (shiftedA.bottom - shiftedB.top) + marginBetweenBoxes
                                val retryB = clampToViewport(shiftedB.shift(0f, extra), safeW, safeH)
                                if (shiftedA.intersects(retryB, padding = 1f)) {
                                    drafts[i] = shrinkSlightly(a, shiftedA)
                                    drafts[j] = shrinkSlightly(b, retryB)
                                } else {
                                    drafts[i] = a.copy(displayBox = shiftedA)
                                    drafts[j] = b.copy(displayBox = retryB)
                                }
                            } else {
                                drafts[i] = a.copy(displayBox = shiftedA)
                                drafts[j] = b.copy(displayBox = shiftedB)
                            }
                        } else {
                            // Push horizontally for side-by-side shopping badges or game buttons
                            val push = ceil(overlapX / 2f)
                            val (leftIdx, rightIdx) = if (a.displayBox.centerX <= b.displayBox.centerX) {
                                i to j
                            } else {
                                j to i
                            }
                            val leftBox = clampToViewport(drafts[leftIdx].displayBox.shift(-push, 0f), safeW, safeH)
                            val rightBox = clampToViewport(drafts[rightIdx].displayBox.shift(push, 0f), safeW, safeH)
                            if (leftBox.intersects(rightBox, padding = 1f)) {
                                drafts[leftIdx] = shrinkSlightly(drafts[leftIdx], leftBox)
                                drafts[rightIdx] = shrinkSlightly(drafts[rightIdx], rightBox)
                            } else {
                                drafts[leftIdx] = drafts[leftIdx].copy(displayBox = leftBox)
                                drafts[rightIdx] = drafts[rightIdx].copy(displayBox = rightBox)
                            }
                        }
                    }
                }
            }
            if (!hadCollision) return@repeat
        }

        return drafts
    }

    private data class FitResult(
        val box: BoxRect,
        val fontSizePx: Float,
        val lines: List<String>
    )

    private fun fitTextInBox(
        text: String,
        original: BoxRect,
        viewportWidth: Float,
        viewportHeight: Float,
        fontScale: Float,
        comicMode: Boolean,
        isVerticalSource: Boolean,
        padding: Float
    ): FitResult {
        // For vertical manga speech bubbles, horizontal Portuguese text reads much better in a wider pill
        val desiredWidth = when {
            isVerticalSource -> max(original.width * 2.2f, min(viewportWidth * 0.42f, 260f))
            comicMode -> max(original.width * 1.12f, min(viewportWidth * 0.6f, max(original.width, 110f)))
            else -> max(original.width, 64f)
        }.coerceAtMost(viewportWidth - 16f)

        val desiredHeight = max(original.height, 26f)
        val cx = original.centerX
        val cy = original.centerY

        var baseBox = clampToViewport(
            BoxRect(
                left = cx - desiredWidth / 2f,
                top = cy - desiredHeight / 2f,
                right = cx + desiredWidth / 2f,
                bottom = cy + desiredHeight / 2f
            ),
            viewportWidth,
            viewportHeight
        )

        val minFont = (10f * fontScale).coerceAtLeast(8.5f)
        val maxFont = ((original.height * 0.68f).coerceIn(13f, 28f) * fontScale).coerceAtLeast(minFont)

        // Binary-like search from largest readable font down to minimum font
        var bestFont = minFont
        var bestLines = wrapText(text, (baseBox.width - padding * 2f).coerceAtLeast(24f), minFont)

        var candidate = maxFont
        while (candidate >= minFont) {
            val innerW = (baseBox.width - padding * 2f).coerceAtLeast(24f)
            val lines = wrapText(text, innerW, candidate)
            val neededH = lines.size * candidate * LINE_HEIGHT_FACTOR + padding * 2f
            if (neededH <= baseBox.height * (if (comicMode) 1.18f else 1.08f)) {
                bestFont = candidate
                bestLines = lines
                break
            }
            bestFont = candidate
            bestLines = lines
            candidate -= 1.25f
        }

        // Expand box vertically just enough to contain wrapped text comfortably (no clipping!)
        val finalH = max(
            baseBox.height,
            bestLines.size * bestFont * LINE_HEIGHT_FACTOR + padding * 2f
        ).coerceAtMost(viewportHeight - 16f)

        baseBox = clampToViewport(
            BoxRect(
                left = baseBox.left,
                top = cy - finalH / 2f,
                right = baseBox.right,
                bottom = cy + finalH / 2f
            ),
            viewportWidth,
            viewportHeight
        )

        return FitResult(
            box = baseBox,
            fontSizePx = bestFont,
            lines = bestLines
        )
    }

    private fun shrinkSlightly(item: PlacedTranslation, box: BoxRect): PlacedTranslation {
        val nextFont = (item.fontSizePx * 0.9f).coerceAtLeast(8.5f)
        val pad = 4f
        val lines = wrapText(item.translatedText, (box.width - pad * 2f).coerceAtLeast(20f), nextFont)
        val maxH = max(22f, lines.size * nextFont * LINE_HEIGHT_FACTOR + pad * 2f)
        val cy = box.centerY
        val newBox = BoxRect(box.left, cy - maxH / 2f, box.right, cy + maxH / 2f)
        return item.copy(
            displayBox = newBox,
            fontSizePx = nextFont,
            lines = lines
        )
    }

    fun wrapText(text: String, maxWidthPx: Float, fontSizePx: Float): List<String> {
        val avgCharW = (fontSizePx * CHAR_WIDTH_FACTOR).coerceAtLeast(3f)
        val maxCharsPerLine = max(1, (maxWidthPx / avgCharW).toInt())
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf(text)

        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    fun pickContrastTextColor(backgroundLuma: Float): Int {
        // Light speech bubbles/news pages get crisp dark ink; dark game UIs get bright white text
        return if (backgroundLuma >= 0.56f) 0xFF12151C.toInt() else 0xFFFFFFFF.toInt()
    }

    private fun applyAlpha(argb: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0.35f, 1f) * 255f).roundToInt()
        return (a shl 24) or (argb and 0x00FFFFFF)
    }

    private fun clampToViewport(box: BoxRect, viewportW: Float, viewportH: Float): BoxRect {
        val pad = 4f
        val w = min(box.width, viewportW - pad * 2f)
        val h = min(box.height, viewportH - pad * 2f)
        var l = box.left
        var t = box.top
        if (l < pad) l = pad
        if (t < pad) t = pad
        if (l + w > viewportW - pad) l = viewportW - pad - w
        if (t + h > viewportH - pad) t = viewportH - pad - h
        return BoxRect(l, t, l + w, t + h)
    }
}

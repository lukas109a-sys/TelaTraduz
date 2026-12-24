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
 * - In UI / Screen mode (comicMode = false): keeps each line anchored at its exact original
 *   left edge and vertical row height, fitting Portuguese cleanly on 1 line so icons, checkboxes,
 *   and adjacent rows stay untouched and crystal clear.
 * - In Comic mode (comicMode = true): centers translated text inside speech bubbles, resolves
 *   collisions vertically/horizontally, and expands vertical manga columns horizontally.
 */
object OverlayLayoutEngine {

    private const val CHAR_WIDTH_FACTOR = 0.54f
    private const val LINE_HEIGHT_FACTOR = 1.22f

    fun layout(
        blocks: List<DetectedBlock>,
        translatedTexts: List<String>,
        viewportWidth: Float,
        viewportHeight: Float,
        fontScale: Float = 1.0f,
        comicMode: Boolean = false,
        antiOverlap: Boolean = true,
        overlayAlpha: Float = 0.96f
    ): List<PlacedTranslation> {
        if (blocks.isEmpty()) return emptyList()

        val safeW = viewportWidth.coerceAtLeast(200f)
        val safeH = viewportHeight.coerceAtLeast(200f)
        val marginBetweenBoxes = if (comicMode) 6f else 2f

        val drafts = blocks.mapIndexed { idx, block ->
            val translated = translatedTexts.getOrNull(idx)?.trim().orEmpty().ifEmpty { block.text }
            val fit = if (!comicMode && block.lineCount <= 1 && !block.isVertical) {
                fitSingleUiLine(
                    text = translated,
                    original = block.box,
                    viewportWidth = safeW,
                    viewportHeight = safeH,
                    fontScale = fontScale
                )
            } else {
                fitComicOrMultiLine(
                    text = translated,
                    original = block.box,
                    viewportWidth = safeW,
                    viewportHeight = safeH,
                    fontScale = fontScale,
                    comicMode = comicMode,
                    isVerticalSource = block.isVertical
                )
            }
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
                isVerticalSource = block.isVertical,
                leftAligned = !comicMode && !block.isVertical,
                singleLine = !comicMode && block.lineCount <= 1 && !block.isVertical
            )
        }.sortedBy { it.originalBox.top }
            .toMutableList()

        if (!antiOverlap || drafts.size <= 1) return drafts

        // Gentle collision resolution so boxes never pile over one another
        val maxIterations = 8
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
                            val pushDown = ceil(overlapY / 2f)
                            val shiftedA = clampToViewport(a.displayBox.shift(0f, -pushDown), safeW, safeH)
                            val shiftedB = clampToViewport(b.displayBox.shift(0f, pushDown), safeW, safeH)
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

    /**
     * Exact native UI line replacement:
     * - Left edge anchored at original.left (never covers checkboxes, avatars, or icons!)
     * - Vertical bounds snugly match the original line height
     * - Automatically scales font down smoothly if the Portuguese translation is longer than English
     */
    private fun fitSingleUiLine(
        text: String,
        original: BoxRect,
        viewportWidth: Float,
        viewportHeight: Float,
        fontScale: Float
    ): FitResult {
        val padX = max(4f, original.height * 0.14f)
        val padY = max(3f, original.height * 0.10f)

        val minFont = (12f * fontScale).coerceAtLeast(10f)
        // DPI-aware target font matching the captured glyph height (~78% of line bbox height)
        val idealFont = ((original.height * 0.78f) * fontScale).coerceIn(minFont, 58f)

        // Compute ideal width for 1-line rendering, allowing gentle rightward expansion up to screen margin
        val maxAllowedRight = viewportWidth - 20f
        val left = (original.left - padX).coerceIn(4f, viewportWidth - 40f)
        val availWidth = (maxAllowedRight - left).coerceAtLeast(original.width + padX * 2f)

        var chosenFont = idealFont
        val estWidth = text.length * idealFont * CHAR_WIDTH_FACTOR + padX * 2f
        if (estWidth > availWidth) {
            chosenFont = ((availWidth - padX * 2f) / (text.length.coerceAtLeast(1) * CHAR_WIDTH_FACTOR))
                .coerceIn(minFont, idealFont)
        }

        val fittedW = (text.length * chosenFont * CHAR_WIDTH_FACTOR + padX * 2f)
            .coerceIn(original.width + padX * 2f, availWidth)

        val box = clampToViewport(
            BoxRect(
                left = left,
                top = original.top - padY,
                right = min(left + fittedW, maxAllowedRight),
                bottom = original.bottom + padY
            ),
            viewportWidth,
            viewportHeight
        )

        return FitResult(
            box = box,
            fontSizePx = chosenFont,
            lines = listOf(text)
        )
    }

    private fun fitComicOrMultiLine(
        text: String,
        original: BoxRect,
        viewportWidth: Float,
        viewportHeight: Float,
        fontScale: Float,
        comicMode: Boolean,
        isVerticalSource: Boolean
    ): FitResult {
        val padding = 6f
        val desiredWidth = when {
            isVerticalSource -> max(original.width * 2.2f, min(viewportWidth * 0.44f, 340f))
            comicMode -> max(original.width * 1.12f, min(viewportWidth * 0.65f, max(original.width, 130f)))
            else -> max(original.width, 72f)
        }.coerceAtMost(viewportWidth - 16f)

        val desiredHeight = max(original.height, 28f)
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

        val minFont = (11f * fontScale).coerceAtLeast(9f)
        val maxFont = ((original.height * 0.48f).coerceIn(14f, 44f) * fontScale).coerceAtLeast(minFont)

        var bestFont = minFont
        var bestLines = wrapText(text, (baseBox.width - padding * 2f).coerceAtLeast(24f), minFont)

        var candidate = maxFont
        while (candidate >= minFont) {
            val innerW = (baseBox.width - padding * 2f).coerceAtLeast(24f)
            val lines = wrapText(text, innerW, candidate)
            val neededH = lines.size * candidate * LINE_HEIGHT_FACTOR + padding * 2f
            if (neededH <= baseBox.height * (if (comicMode) 1.16f else 1.06f)) {
                bestFont = candidate
                bestLines = lines
                break
            }
            bestFont = candidate
            bestLines = lines
            candidate -= 1.5f
        }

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
        val nextFont = (item.fontSizePx * 0.9f).coerceAtLeast(9.5f)
        val pad = 4f
        val lines = if (item.singleLine) {
            listOf(item.translatedText)
        } else {
            wrapText(item.translatedText, (box.width - pad * 2f).coerceAtLeast(20f), nextFont)
        }
        val maxH = if (item.singleLine) box.height else max(24f, lines.size * nextFont * LINE_HEIGHT_FACTOR + pad * 2f)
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

package com.telatraduz.app.layout

import com.telatraduz.app.data.DetectedBlock
import kotlin.math.abs

/**
 * Groups fragmented OCR blocks inside the same comic speech bubble or subtitle panel
 * while keeping distinct UI columns, shopping badges, and separate bubbles isolated.
 */
object TextBlockMerger {

    fun mergeBlocks(
        blocks: List<DetectedBlock>,
        comicMode: Boolean
    ): List<DetectedBlock> {
        if (blocks.size <= 1) return blocks
        val remaining = blocks.sortedWith(compareBy({ it.box.top }, { it.box.left })).toMutableList()
        val merged = mutableListOf<DetectedBlock>()

        while (remaining.isNotEmpty()) {
            var current = remaining.removeAt(0)
            var didMerge = true
            while (didMerge) {
                didMerge = false
                val it = remaining.iterator()
                while (it.hasNext()) {
                    val candidate = it.next()
                    if (shouldMerge(current, candidate, comicMode)) {
                        current = combine(current, candidate)
                        it.remove()
                        didMerge = true
                    }
                }
            }
            merged.add(current)
        }
        return merged.mapIndexed { idx, block -> block.copy(id = idx + 1) }
    }

    private fun shouldMerge(a: DetectedBlock, b: DetectedBlock, comicMode: Boolean): Boolean {
        val boxA = a.box
        val boxB = b.box
        val sameTone = abs(a.sampleLuma - b.sampleLuma) < 0.22f
        if (!sameTone) return false

        val minW = minOf(boxA.width, boxB.width).coerceAtLeast(1f)
        val minH = minOf(boxA.height, boxB.height).coerceAtLeast(1f)
        val horizOverlap = (minOf(boxA.right, boxB.right) - maxOf(boxA.left, boxB.left)).coerceAtLeast(0f)
        val vertGap = maxOf(boxB.top - boxA.bottom, boxA.top - boxB.bottom, 0f)
        val horizGap = maxOf(boxB.left - boxA.right, boxA.left - boxB.right, 0f)

        // Vertical manga speech bubble columns side-by-side
        if (a.isVertical && b.isVertical) {
            val vertOverlap = (minOf(boxA.bottom, boxB.bottom) - maxOf(boxA.top, boxB.top)).coerceAtLeast(0f)
            return vertOverlap > minH * 0.45f && horizGap <= minW * (if (comicMode) 0.9f else 0.45f)
        }

        // Stacked lines inside the same horizontal speech bubble or game subtitle
        val maxVertGap = minH * if (comicMode) 0.85f else 0.35f
        val centerAlignDiff = abs(boxA.centerX - boxB.centerX)
        val alignsHorizontally = horizOverlap > minW * 0.35f ||
            (comicMode && centerAlignDiff < maxOf(boxA.width, boxB.width) * 0.45f)

        return vertGap <= maxVertGap && alignsHorizontally && horizGap <= minW * 0.25f
    }

    private fun combine(a: DetectedBlock, b: DetectedBlock): DetectedBlock {
        // Order reading flow: vertical manga reads right-to-left, horizontal reads top-to-bottom
        val (first, second) = when {
            a.isVertical && b.isVertical -> if (a.box.centerX >= b.box.centerX) a to b else b to a
            abs(a.box.centerY - b.box.centerY) < minOf(a.box.height, b.box.height) * 0.4f ->
                if (a.box.left <= b.box.left) a to b else b to a
            else -> if (a.box.top <= b.box.top) a to b else b to a
        }

        val joiner = if (first.isVertical || second.isVertical) "" else " "
        val avgLuma = (first.sampleLuma + second.sampleLuma) / 2f
        val combinedBox = first.box.union(second.box)
        return DetectedBlock(
            id = first.id,
            text = "${first.text.trim()}$joiner${second.text.trim()}".trim(),
            box = combinedBox,
            isVertical = first.isVertical && second.isVertical,
            backgroundColor = first.backgroundColor,
            sampleLuma = avgLuma,
            lineCount = first.lineCount + second.lineCount
        )
    }
}

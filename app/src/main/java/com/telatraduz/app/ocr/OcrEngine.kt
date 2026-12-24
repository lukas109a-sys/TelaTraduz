package com.telatraduz.app.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.DetectedBlock
import com.telatraduz.app.data.OcrScript
import kotlinx.coroutines.tasks.await
import java.io.Closeable

/**
 * Multi-script on-device OCR engine supporting Latin, Japanese (Manga/RPG),
 * Chinese (Manhua), and Korean (Manhwa) via ML Kit Text Recognition v2.
 */
class OcrEngine : Closeable {
    private val recognizers = mutableMapOf<OcrScript, TextRecognizer>()

    private fun getRecognizer(script: OcrScript): TextRecognizer {
        return recognizers.getOrPut(script) {
            when (script) {
                OcrScript.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                OcrScript.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                OcrScript.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                OcrScript.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            }
        }
    }

    suspend fun detectBlocks(
        originalBitmap: Bitmap,
        script: OcrScript,
        upscaleSmallText: Boolean,
        cropRect: BoxRect? = null
    ): List<DetectedBlock> {
        val workingBitmap: Bitmap
        val offsetX: Float
        val offsetY: Float
        val createdCrop: Boolean

        if (cropRect != null && cropRect.width >= 16f && cropRect.height >= 16f) {
            val l = cropRect.left.toInt().coerceIn(0, originalBitmap.width - 1)
            val t = cropRect.top.toInt().coerceIn(0, originalBitmap.height - 1)
            val r = cropRect.right.toInt().coerceIn(l + 1, originalBitmap.width)
            val b = cropRect.bottom.toInt().coerceIn(t + 1, originalBitmap.height)
            workingBitmap = Bitmap.createBitmap(originalBitmap, l, t, r - l, b - t)
            offsetX = l.toFloat()
            offsetY = t.toFloat()
            createdCrop = true
        } else {
            workingBitmap = originalBitmap
            offsetX = 0f
            offsetY = 0f
            createdCrop = false
        }

        val (prepared, scale) = ImagePreprocessor.prepareForOcr(workingBitmap, upscaleSmallText)
        val createdScaled = prepared !== workingBitmap

        return try {
            val input = InputImage.fromBitmap(prepared, 0)
            val visionText = getRecognizer(script).process(input).await()

            var nextId = 1
            val blocks = mutableListOf<DetectedBlock>()

            for (block in visionText.textBlocks) {
                val cleanText = block.text
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(if (script == OcrScript.JAPANESE || script == OcrScript.CHINESE) "" else " ")
                    .trim()

                if (cleanText.isEmpty() || cleanText.length < 2 && cleanText.none { it.isLetterOrDigit() }) {
                    continue
                }

                val rect = block.boundingBox ?: continue
                val origBox = BoxRect(
                    left = (rect.left / scale) + offsetX,
                    top = (rect.top / scale) + offsetY,
                    right = (rect.right / scale) + offsetX,
                    bottom = (rect.bottom / scale) + offsetY
                )

                val isVertical = origBox.height > origBox.width * 1.45f &&
                    (script == OcrScript.JAPANESE || script == OcrScript.CHINESE)

                val (bgColor, luma) = ImagePreprocessor.sampleBackground(originalBitmap, origBox)

                blocks.add(
                    DetectedBlock(
                        id = nextId++,
                        text = cleanText,
                        box = origBox,
                        isVertical = isVertical,
                        backgroundColor = bgColor,
                        sampleLuma = luma,
                        lineCount = block.lines.size.coerceAtLeast(1)
                    )
                )
            }
            blocks
        } finally {
            if (createdScaled && !prepared.isRecycled) prepared.recycle()
            if (createdCrop && !workingBitmap.isRecycled) workingBitmap.recycle()
        }
    }

    override fun close() {
        recognizers.values.forEach { runCatching { it.close() } }
        recognizers.clear()
    }
}

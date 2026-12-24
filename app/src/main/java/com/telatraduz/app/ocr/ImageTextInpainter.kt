package com.telatraduz.app.ocr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.PlacedTranslation
import com.telatraduz.app.layout.OverlayLayoutEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Real in-place image translator:
 * 1) Erases foreign text inside each detected bounding box using median background reconstruction
 *    (uniform speech bubbles, news pages, shopping cards) or directional bilinear edge interpolation
 *    (gradients, skies, shaded game UI).
 * 2) Redraws crisp translated Portuguese text directly onto the edited Bitmap using StaticLayout
 *    auto-sizing so nothing clips or overlaps.
 * 3) Supports saving to Gallery (MediaStore) and sharing via FileProvider.
 */
object ImageTextInpainter {

    suspend fun renderReplacedImage(
        original: Bitmap,
        placedBlocks: List<PlacedTranslation>,
        fontScale: Float = 1.0f,
        eraseOriginal: Boolean = true
    ): Bitmap = withContext(Dispatchers.Default) {
        val out = original.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width
        val h = out.height

        // Pass 1: erase original foreign glyphs directly from the image
        val analyses = placedBlocks.map { block ->
            val eraseBox = expandForErase(block.originalBox, w, h)
            val analysis = sampleBorderRing(original, eraseBox)
            if (eraseOriginal) {
                eraseRegion(out, canvas, eraseBox, analysis)
            }
            analysis
        }

        // Pass 2: redraw translated Portuguese text cleanly over the reconstructed background
        placedBlocks.forEachIndexed { idx, block ->
            val analysis = analyses[idx]
            val targetRect = if (eraseOriginal) {
                // Keep text comfortably inside displayBox (already collision-resolved by OverlayLayoutEngine)
                RectF(
                    block.displayBox.left.coerceIn(4f, w - 4f),
                    block.displayBox.top.coerceIn(4f, h - 4f),
                    block.displayBox.right.coerceIn(4f, w - 4f),
                    block.displayBox.bottom.coerceIn(4f, h - 4f)
                )
            } else {
                RectF(
                    block.displayBox.left.coerceIn(4f, w - 4f),
                    block.displayBox.top.coerceIn(4f, h - 4f),
                    block.displayBox.right.coerceIn(4f, w - 4f),
                    block.displayBox.bottom.coerceIn(4f, h - 4f)
                )
            }

            if (!eraseOriginal) {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = block.backgroundColor
                }
                val r = min(targetRect.height() * 0.25f, 20f)
                canvas.drawRoundRect(targetRect, r, r, pillPaint)
            } else if (!analysis.isUniform && targetRect.width() > 8f && targetRect.height() > 8f) {
                // Extra subtle readability veil only for very busy photos so Portuguese text pops cleanly
                val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    val base = analysis.medianArgb
                    color = Color.argb(145, Color.red(base), Color.green(base), Color.blue(base))
                }
                val r = min(targetRect.height() * 0.22f, 16f)
                canvas.drawRoundRect(targetRect, r, r, veilPaint)
            }

            val textColor = if (eraseOriginal) {
                OverlayLayoutEngine.pickContrastTextColor(analysis.luma)
            } else {
                block.textColor
            }
            val addShadow = !analysis.isUniform
            drawAutoFitText(
                canvas = canvas,
                text = block.translatedText,
                rect = targetRect,
                textColor = textColor,
                shadow = addShadow,
                fontScale = fontScale,
                leftAligned = block.leftAligned,
                singleLine = block.singleLine
            )
        }

        out
    }

    /**
     * Erases the pixels in [box] cleanly: uniform fill for comic bubbles / UI cards,
     * directional bilinear edge interpolation for gradients and textured backgrounds.
     */
    private fun eraseRegion(
        bitmap: Bitmap,
        canvas: Canvas,
        box: BoxRect,
        analysis: InpaintingMath.BorderAnalysis
    ) {
        val left = box.left.roundToInt().coerceIn(0, bitmap.width - 1)
        val top = box.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val right = box.right.roundToInt().coerceIn(left + 1, bitmap.width)
        val bottom = box.bottom.roundToInt().coerceIn(top + 1, bitmap.height)
        val rw = right - left
        val rh = bottom - top

        if (analysis.isUniform) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = analysis.medianArgb
                style = Paint.Style.FILL
            }
            val radius = min(min(rw, rh) * 0.16f, 14f)
            canvas.drawRoundRect(
                RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                radius,
                radius,
                fillPaint
            )
            return
        }

        // Non-uniform / gradient / photo background: bilinear interpolation from nearest outer edge pixels
        val topRow = IntArray(rw)
        val bottomRow = IntArray(rw)
        val leftCol = IntArray(rh)
        val rightCol = IntArray(rh)

        val ty = (top - 2).coerceIn(0, bitmap.height - 1)
        val by = (bottom + 1).coerceIn(0, bitmap.height - 1)
        val lx = (left - 2).coerceIn(0, bitmap.width - 1)
        val rx = (right + 1).coerceIn(0, bitmap.width - 1)

        for (x in 0 until rw) {
            val sx = (left + x).coerceIn(0, bitmap.width - 1)
            val ct = bitmap.getPixel(sx, ty)
            val cb = bitmap.getPixel(sx, by)
            topRow[x] = if (InpaintingMath.isNearMedian(ct, analysis.medianArgb, 85)) ct else analysis.medianArgb
            bottomRow[x] = if (InpaintingMath.isNearMedian(cb, analysis.medianArgb, 85)) cb else analysis.medianArgb
        }
        for (y in 0 until rh) {
            val sy = (top + y).coerceIn(0, bitmap.height - 1)
            val cl = bitmap.getPixel(lx, sy)
            val cr = bitmap.getPixel(rx, sy)
            leftCol[y] = if (InpaintingMath.isNearMedian(cl, analysis.medianArgb, 85)) cl else analysis.medianArgb
            rightCol[y] = if (InpaintingMath.isNearMedian(cr, analysis.medianArgb, 85)) cr else analysis.medianArgb
        }

        val patch = IntArray(rw * rh)
        val invW = if (rw > 1) 1f / (rw - 1) else 0f
        val invH = if (rh > 1) 1f / (rh - 1) else 0f
        for (y in 0 until rh) {
            val v = y * invH
            val lc = leftCol[y]
            val rc = rightCol[y]
            val rowOffset = y * rw
            for (x in 0 until rw) {
                val u = x * invW
                patch[rowOffset + x] = InpaintingMath.bilinearEdgeColor(
                    leftArgb = lc,
                    rightArgb = rc,
                    topArgb = topRow[x],
                    bottomArgb = bottomRow[x],
                    u = u,
                    v = v
                )
            }
        }
        bitmap.setPixels(patch, 0, rw, left, top, rw, rh)
    }

    private fun sampleBorderRing(bitmap: Bitmap, box: BoxRect): InpaintingMath.BorderAnalysis {
        val w = bitmap.width
        val h = bitmap.height
        val pad = 4
        val left = (box.left.toInt() - pad).coerceIn(0, w - 1)
        val right = (box.right.toInt() + pad).coerceIn(0, w - 1)
        val top = (box.top.toInt() - pad).coerceIn(0, h - 1)
        val bottom = (box.bottom.toInt() + pad).coerceIn(0, h - 1)

        val samples = ArrayList<Int>(48)
        val steps = 10
        for (i in 0..steps) {
            val f = i.toFloat() / steps
            val sx = (left + (right - left) * f).toInt().coerceIn(0, w - 1)
            val sy = (top + (bottom - top) * f).toInt().coerceIn(0, h - 1)
            samples.add(bitmap.getPixel(sx, top))
            samples.add(bitmap.getPixel(sx, bottom))
            samples.add(bitmap.getPixel(left, sy))
            samples.add(bitmap.getPixel(right, sy))
        }
        return InpaintingMath.analyzeSamples(samples)
    }

    private fun expandForErase(box: BoxRect, maxW: Int, maxH: Int): BoxRect {
        val padX = max(3f, min(box.width * 0.04f, 8f))
        val padY = max(3f, min(box.height * 0.08f, 8f))
        return BoxRect(
            left = (box.left - padX).coerceIn(0f, maxW.toFloat()),
            top = (box.top - padY).coerceIn(0f, maxH.toFloat()),
            right = (box.right + padX).coerceIn(0f, maxW.toFloat()),
            bottom = (box.bottom + padY).coerceIn(0f, maxH.toFloat())
        )
    }

    private fun drawAutoFitText(
        canvas: Canvas,
        text: String,
        rect: RectF,
        textColor: Int,
        shadow: Boolean,
        fontScale: Float,
        leftAligned: Boolean,
        singleLine: Boolean
    ) {
        val padX = max(5f, rect.height() * 0.14f)
        val padY = max(2f, rect.height() * 0.06f)
        val availW = (rect.width() - padX * 2f).roundToInt().coerceAtLeast(16)
        val availH = (rect.height() - padY * 2f).coerceAtLeast(14f)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create("sans-serif", if (leftAligned) Typeface.NORMAL else Typeface.BOLD)
            if (shadow) {
                setShadowLayer(
                    3.0f,
                    0f,
                    1.2f,
                    if (textColor == Color.WHITE) 0xAA000000.toInt() else 0x55FFFFFF
                )
            }
        }

        if (singleLine) {
            var size = (rect.height() * 0.72f * fontScale).coerceIn(12f, 58f)
            paint.textSize = size
            val measured = paint.measureText(text)
            if (measured > availW && measured > 0f) {
                size = (size * (availW / measured)).coerceAtLeast(10f)
                paint.textSize = size
            }
            paint.textAlign = if (leftAligned) Paint.Align.LEFT else Paint.Align.CENTER
            val x = if (leftAligned) rect.left + padX else rect.centerX()
            val fm = paint.fontMetrics
            val baselineY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(text, x, baselineY, paint)
            return
        }

        val minPx = (10f * fontScale).coerceAtLeast(9f)
        val maxPx = (min(rect.height() * 0.65f, max(16f, availW * 0.22f)) * fontScale)
            .coerceIn(minPx, 64f)

        var lo = minPx
        var hi = maxPx
        var bestLayout: StaticLayout? = null
        var bestSize = minPx

        val align = if (leftAligned) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER

        repeat(8) {
            val mid = (lo + hi) * 0.5f
            paint.textSize = mid
            val layout = buildStaticLayout(text, paint, availW, align)
            if (layout.height <= availH) {
                bestLayout = layout
                bestSize = mid
                lo = mid
            } else {
                hi = mid
            }
        }

        val finalLayout = bestLayout ?: run {
            paint.textSize = minPx
            buildStaticLayout(text, paint, availW, align)
        }
        paint.textSize = bestSize

        canvas.save()
        val dx = rect.left + padX
        val dy = rect.top + padY + ((availH - finalLayout.height) * 0.5f).coerceAtLeast(0f)
        canvas.translate(dx, dy)
        finalLayout.draw(canvas)
        canvas.restore()
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.08f)
            .build()
    }

    /**
     * Saves the edited translated image directly to Pictures/TelaTraduz in the Android Gallery.
     */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "TelaTraduz_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/TelaTraduz")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Não foi possível criar arquivo na galeria.")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: throw IllegalStateException("Falha ao gravar imagem.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            "Pictures/TelaTraduz/$fileName"
        }
    }

    /**
     * Exports the edited image to app cache and opens Android's native share sheet.
     */
    suspend fun shareImage(context: Context, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "shared").apply { mkdirs() }
        val file = File(dir, "telatraduz_editada.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(Intent.createChooser(intent, "Compartilhar imagem traduzida"))
        }
    }
}

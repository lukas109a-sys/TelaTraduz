package com.telatraduz.app.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.PlacedTranslation
import com.telatraduz.app.data.TranslationMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Iconic concentric floating bubble inspired by EZ Screen Translator's target ring,
 * upgraded with a warm sunset gradient, subtle shadow, busy spinner, and badge indicator.
 */
@SuppressLint("ViewConstructor")
class FloatingBubbleView(
    context: Context,
    private var sizePx: Int,
    private var bubbleAlpha: Float
) : View(context) {

    var isBusy: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) startSpin() else stopSpin()
            invalidate()
        }

    var badgeText: String = ""
        set(value) {
            field = value
            invalidate()
        }

    private var spinAngle = 0f
    private var animator: ValueAnimator? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
        strokeCap = Paint.Cap.ROUND
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111827.toInt()
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFB020.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    init {
        alpha = bubbleAlpha.coerceIn(0.35f, 1f)
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun updateStyle(newSizePx: Int, newAlpha: Float) {
        sizePx = newSizePx
        bubbleAlpha = newAlpha
        alpha = newAlpha.coerceIn(0.35f, 1f)
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(sizePx, sizePx)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val radius = min(w, h) * 0.44f

        // Sunset gradient fill
        bgPaint.setShadowLayer(radius * 0.16f, 0f, radius * 0.08f, 0x80000000.toInt())
        bgPaint.shader = LinearGradient(
            cx - radius, cy - radius, cx + radius, cy + radius,
            intArrayOf(0xFFFFB020.toInt(), 0xFFFF5F40.toInt(), 0xFFE11D74.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius, bgPaint)

        // Concentric target rings (signature screen translator icon)
        ringPaint.strokeWidth = radius * 0.10f
        ringPaint.alpha = 235
        canvas.drawCircle(cx, cy, radius * 0.62f, ringPaint)

        ringPaint.strokeWidth = radius * 0.09f
        ringPaint.alpha = 200
        canvas.drawCircle(cx, cy, radius * 0.36f, ringPaint)

        // Center dot or spinning progress arc
        if (isBusy) {
            canvas.save()
            canvas.rotate(spinAngle, cx, cy)
            ringPaint.strokeWidth = radius * 0.14f
            ringPaint.alpha = 255
            val arcRect = RectF(
                cx - radius * 0.88f, cy - radius * 0.88f,
                cx + radius * 0.88f, cy + radius * 0.88f
            )
            canvas.drawArc(arcRect, 0f, 110f, false, ringPaint)
            canvas.restore()
        } else {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(cx, cy, radius * 0.12f, dotPaint)
        }

        // Small mode/lang badge (bottom-right)
        if (badgeText.isNotBlank()) {
            val br = radius * 0.36f
            val bx = cx + radius * 0.58f
            val by = cy + radius * 0.58f
            canvas.drawCircle(bx, by, br, badgeBgPaint)
            badgeTextPaint.textSize = br * 0.92f
            val ty = by - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(badgeText.take(2).uppercase(), bx, ty, badgeTextPaint)
        }
    }

    private fun startSpin() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                spinAngle = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopSpin() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stopSpin()
        super.onDetachedFromWindow()
    }
}

/**
 * Interactive full-screen rectangle selector for Region Translation mode.
 */
@SuppressLint("ViewConstructor")
class RegionSelectorView(
    context: Context,
    private val onRegionSelected: (BoxRect) -> Unit,
    private val onCancelled: () -> Unit
) : View(context) {

    private var startX = 0f
    private var startY = 0f
    private var curX = 0f
    private var curY = 0f
    private var dragging = false

    private val dimPaint = Paint().apply { color = 0x88090B10.toInt() }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x22FFFFFF
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF7A45.toInt()
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6111827.toInt()
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        if (!dragging) {
            canvas.drawRect(0f, 0f, w, h, dimPaint)
            val pillW = min(w * 0.78f, 780f)
            val pillH = 110f
            val r = RectF((w - pillW) / 2f, h * 0.14f, (w + pillW) / 2f, h * 0.14f + pillH)
            canvas.drawRoundRect(r, 55f, 55f, labelBgPaint)
            val ty = r.centerY() - (labelTextPaint.descent() + labelTextPaint.ascent()) / 2f
            canvas.drawText("Arraste para selecionar a área  •  Toque p/ cancelar", w / 2f, ty, labelTextPaint)
            return
        }

        val left = min(startX, curX)
        val top = min(startY, curY)
        val right = max(startX, curX)
        val bottom = max(startY, curY)

        // Dim outside region
        val outer = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(0f, 0f, w, h, Path.Direction.CW)
            addRoundRect(RectF(left, top, right, bottom), 18f, 18f, Path.Direction.CW)
        }
        canvas.drawPath(outer, dimPaint)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 18f, 18f, clearPaint)
        canvas.drawRoundRect(RectF(left, top, right, bottom), 18f, 18f, borderPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                curX = event.x
                curY = event.y
                dragging = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                curX = event.x
                curY = event.y
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                dragging = false
                val w = abs(curX - startX)
                val h = abs(curY - startY)
                if (w < 36f || h < 24f) {
                    onCancelled()
                } else {
                    onRegionSelected(
                        BoxRect(
                            left = min(startX, curX),
                            top = min(startY, curY),
                            right = max(startX, curX),
                            bottom = max(startY, curY)
                        )
                    )
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                onCancelled()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

/**
 * Full-screen transparent overlay rendering anti-overlap translated text pills directly
 * over the captured screen (comics, manga, games, shopping apps, news).
 * - Tap any pill to toggle between translated & original text
 * - Long-press any pill to copy its text
 * - Top floating control bar: Toggle All / Copy All / Close
 */
@SuppressLint("ViewConstructor")
class TranslationOverlayView(
    context: Context,
    private val items: List<PlacedTranslation>,
    private val summaryText: String,
    private val navBarBottomPx: Int = 0,
    private val onSaveImage: (() -> Unit)? = null,
    private val onDismiss: () -> Unit,
    private val onReTranslate: () -> Unit
) : FrameLayout(context) {

    private var showOriginalAll = false
    private val flippedIds = mutableSetOf<Int>()
    private val winLoc = IntArray(2)

    private val canvasView = object : View(context) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        private val uiTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        private val comicTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

        override fun onDraw(canvas: Canvas) {
            // Account for exact window offset (status bar / cutout) so patches align 1:1 with screen pixels
            getLocationOnScreen(winLoc)
            val offX = winLoc[0].toFloat()
            val offY = winLoc[1].toFloat()

            for (item in items) {
                val rect = RectF(
                    item.displayBox.left - offX,
                    item.displayBox.top - offY,
                    item.displayBox.right - offX,
                    item.displayBox.bottom - offY
                )
                val isOriginal = showOriginalAll xor flippedIds.contains(item.id)
                val padX = max(6f, rect.height() * 0.14f)
                val maxTextW = (rect.width() - padX * 2f).coerceAtLeast(24f)

                val radius = if (item.singleLine) min(rect.height() * 0.22f, 12f) else min(rect.height() * 0.26f, 20f)

                // Always cover original glyphs cleanly when showing translation
                val isLightBg = Color.luminance(item.backgroundColor) > 0.55f
                bgPaint.color = if (isOriginal) 0xF01C2029.toInt() else item.backgroundColor
                canvas.drawRoundRect(rect, radius, radius, bgPaint)

                // Subtle hairline rim matching native translated text boxes (clean, never chunky)
                strokePaint.color = when {
                    isOriginal -> 0xCCFFB020.toInt()
                    isLightBg -> 0x26000000
                    else -> 0x33FFFFFF
                }
                canvas.drawRoundRect(rect, radius, radius, strokePaint)

                val paint = if (item.leftAligned) uiTextPaint else comicTextPaint
                paint.color = if (isOriginal) 0xFFFFE5B4.toInt() else item.textColor

                if (item.singleLine) {
                    val drawText = if (isOriginal) item.originalText else item.translatedText
                    // Real pixel measurement auto-fit so Portuguese stays strictly on 1 crisp line!
                    var size = item.fontSizePx
                    paint.textSize = size
                    val measured = paint.measureText(drawText)
                    if (measured > maxTextW && measured > 0f) {
                        size = (size * (maxTextW / measured)).coerceAtLeast(12f)
                        paint.textSize = size
                    }
                    paint.textAlign = if (item.leftAligned) Paint.Align.LEFT else Paint.Align.CENTER
                    val x = if (item.leftAligned) rect.left + padX else rect.centerX()
                    val fm = paint.fontMetrics
                    val baselineY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
                    canvas.drawText(drawText, x, baselineY, paint)
                } else {
                    paint.textAlign = if (item.leftAligned) Paint.Align.LEFT else Paint.Align.CENTER
                    val lines = if (isOriginal) listOf(item.originalText.take(100)) else item.lines
                    var size = item.fontSizePx
                    paint.textSize = size
                    val longest = lines.maxOfOrNull { paint.measureText(it) } ?: 0f
                    if (longest > maxTextW && longest > 0f) {
                        size = (size * (maxTextW / longest)).coerceAtLeast(11f)
                        paint.textSize = size
                    }
                    val lineHeight = size * 1.22f
                    val totalH = lines.size * lineHeight
                    val fm = paint.fontMetrics
                    var baselineY = rect.centerY() - totalH * 0.5f - fm.ascent
                    val x = if (item.leftAligned) rect.left + padX else rect.centerX()
                    for (line in lines) {
                        canvas.drawText(line, x, baselineY, paint)
                        baselineY += lineHeight
                    }
                }
            }
        }

        private var downTime = 0L

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downTime = System.currentTimeMillis()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    getLocationOnScreen(winLoc)
                    val screenX = event.x + winLoc[0]
                    val screenY = event.y + winLoc[1]
                    val elapsed = System.currentTimeMillis() - downTime
                    val hit = items.firstOrNull {
                        screenX in it.displayBox.left..it.displayBox.right &&
                            screenY in it.displayBox.top..it.displayBox.bottom
                    }
                    if (hit != null) {
                        if (elapsed >= 450L) {
                            copyText(hit.translatedText)
                            Toast.makeText(context, "Trecho copiado!", Toast.LENGTH_SHORT).show()
                        } else {
                            if (!flippedIds.add(hit.id)) flippedIds.remove(hit.id)
                            invalidate()
                        }
                        return true
                    }
                    onDismiss()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    init {
        addView(canvasView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(buildControlBar())
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildControlBar(): View {
        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }
        var expanded = false

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            alpha = 0.88f
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(0xD8111520.toInt())
                setStroke(dp(1), 0x38FFFFFF)
            }
        }

        fun pill(
            label: String,
            accent: Boolean = false,
            endMarginDp: Int = 4,
            onClick: () -> Unit
        ): TextView {
            return TextView(context).apply {
                text = label
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (accent) 0xFF111520.toInt() else Color.WHITE)
                setPadding(dp(9), dp(5), dp(9), dp(5))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(if (accent) 0xFFFF7A45.toInt() else 0x26FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(endMarginDp) }
                setOnClickListener { onClick() }
            }
        }

        val expandableGroup = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }

        val langBadge = TextView(context).apply {
            text = summaryText.substringBefore("•").trim().ifEmpty { summaryText.take(10) }
            textSize = 10f
            maxLines = 1
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFFFB020.toInt())
            setPadding(dp(6), 0, dp(6), 0)
        }
        expandableGroup.addView(langBadge)
        expandableGroup.addView(pill("Orig.") {
            showOriginalAll = !showOriginalAll
            flippedIds.clear()
            canvasView.invalidate()
        })
        if (onSaveImage != null) {
            expandableGroup.addView(pill("Salvar") { onSaveImage() })
        }
        expandableGroup.addView(pill("Copiar") {
            val allText = items.joinToString("\n") { it.translatedText }
            copyText(allText)
            Toast.makeText(context, "Tradução completa copiada!", Toast.LENGTH_SHORT).show()
        })
        expandableGroup.addView(pill("↻") { onReTranslate() })

        val toggleBtn = pill("⋯") { }
        toggleBtn.setOnClickListener {
            expanded = !expanded
            expandableGroup.visibility = if (expanded) View.VISIBLE else View.GONE
            toggleBtn.text = if (expanded) "▸" else "⋯"
            bar.alpha = if (expanded) 0.96f else 0.86f
        }

        val closeBtn = pill("✕", accent = true, endMarginDp = 0) { onDismiss() }

        val dragHandle = TextView(context).apply {
            text = "⋮"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xAAFFFFFF.toInt())
            setPadding(dp(7), dp(4), dp(5), dp(4))
        }

        bar.addView(dragHandle)
        bar.addView(expandableGroup)
        bar.addView(toggleBtn)
        bar.addView(closeBtn)

        // Allow dragging the mini pill anywhere via its handle or padding so it never covers text
        var startRawX = 0f
        var startRawY = 0f
        var startTransX = 0f
        var startTransY = 0f
        val dragListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startTransX = bar.translationX
                    startTransY = bar.translationY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    val maxLeftShift = -(width - bar.width - dp(16)).coerceAtLeast(0).toFloat()
                    val maxUpShift = -(height - bar.height - dp(48)).coerceAtLeast(0).toFloat()
                    bar.translationX = (startTransX + dx).coerceIn(maxLeftShift, dp(8).toFloat())
                    bar.translationY = (startTransY + dy).coerceIn(maxUpShift, dp(8).toFloat())
                    true
                }
                else -> true
            }
        }
        dragHandle.setOnTouchListener(dragListener)
        bar.setOnTouchListener(dragListener)

        val bottomMargin = navBarBottomPx + dp(12)
        return bar.apply {
            layoutParams = LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(dp(10), 0, dp(10), bottomMargin)
            }
        }
    }

    private fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TelaTraduz", text))
    }
}

/**
 * Compact radial/pill quick menu opened on long-press of the floating bubble.
 */
@SuppressLint("ViewConstructor")
class QuickMenuOverlayView(
    context: Context,
    activeMode: TranslationMode,
    private val onSelectMode: (TranslationMode) -> Unit,
    private val onOpenApp: () -> Unit,
    private val onStopService: () -> Unit,
    private val onCloseMenu: () -> Unit
) : FrameLayout(context) {

    init {
        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }
        setBackgroundColor(0x66000000)
        setOnClickListener { onCloseMenu() }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(0xF5151924.toInt())
                setStroke(dp(1), 0x33FF7A45)
            }
            layoutParams = LayoutParams(dp(260), LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }

        card.addView(TextView(context).apply {
            text = "TelaTraduz • Modo Rápido"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFFFB020.toInt())
            setPadding(dp(6), dp(2), dp(6), dp(10))
        })

        TranslationMode.entries.forEach { mode ->
            val selected = mode == activeMode
            val btn = TextView(context).apply {
                text = "${if (selected) "● " else "○ "}${mode.labelPt}"
                textSize = 14f
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) 0xFF111520.toInt() else Color.WHITE)
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (selected) 0xFFFF7A45.toInt() else 0x18FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener { onSelectMode(mode) }
            }
            card.addView(btn)
        }

        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        footer.addView(TextView(context).apply {
            text = "Abrir app"
            textSize = 13f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(0x28FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onOpenApp() }
        })
        footer.addView(TextView(context).apply {
            text = "Desativar"
            textSize = 13f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFFFF6B6B.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(0x28FF4D4D)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onStopService() }
        })
        card.addView(footer)
        addView(card)
    }
}

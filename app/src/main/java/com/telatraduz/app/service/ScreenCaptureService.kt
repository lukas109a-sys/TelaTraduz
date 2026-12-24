package com.telatraduz.app.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.telatraduz.app.MainActivity
import com.telatraduz.app.R
import com.telatraduz.app.TelaTraduzApp
import com.telatraduz.app.data.BoxRect
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.data.TranslationMode
import com.telatraduz.app.layout.OverlayLayoutEngine
import com.telatraduz.app.layout.TextBlockMerger
import com.telatraduz.app.ocr.ImageTextInpainter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Foreground Service powering the magnetic floating bubble, MediaProjection screen capture,
 * OCR + anti-overlap translation overlay, region selection, comic mode, and Chat Mode trigger.
 *
 * Compliant with Android 14 / 15 / 16 foregroundServiceType="mediaProjection" and
 * MediaProjection.Callback lifecycle rules.
 */
class ScreenCaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var app: TelaTraduzApp

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var bubbleView: FloatingBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var overlayView: TranslationOverlayView? = null
    private var activeOverlayBitmap: Bitmap? = null
    private var regionView: RegionSelectorView? = null
    private var quickMenuView: QuickMenuOverlayView? = null

    private var screenW = 1080
    private var screenH = 2400
    private var screenDensity = 420
    private var isTranslating = false

    override fun onCreate() {
        super.onCreate()
        app = application as TelaTraduzApp
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        updateMetrics()
        createNotificationChannel()
        observeSettings()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRANSLATE_NOW -> {
                triggerTranslation()
                return START_STICKY
            }
            ACTION_START -> {
                startForegroundCompat()
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    initMediaProjection(resultCode, resultData)
                }
                showFloatingBubble()
                _isRunning.value = true
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateMetrics() {
        val dm = DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenW = bounds.width().coerceAtLeast(320)
            screenH = bounds.height().coerceAtLeast(480)
            screenDensity = resources.displayMetrics.densityDpi
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels.coerceAtLeast(320)
            screenH = dm.heightPixels.coerceAtLeast(480)
            screenDensity = dm.densityDpi
        }
    }

    private fun initMediaProjection(resultCode: Int, data: Intent) {
        releaseProjection()
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mgr.getMediaProjection(resultCode, data) ?: return

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                mainHandler.post {
                    releaseProjection()
                    Toast.makeText(
                        this@ScreenCaptureService,
                        "Captura encerrada pelo sistema.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }, mainHandler)

        mediaProjection = projection
        updateMetrics()
        imageReader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection.createVirtualDisplay(
            "TelaTraduzCapture",
            screenW,
            screenH,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            mainHandler
        )
    }

    private fun observeSettings() {
        scope.launch {
            app.preferences.settingsFlow.collectLatest { settings ->
                val sizePx = dpToPx(settings.bubbleSizeDp)
                bubbleView?.updateStyle(sizePx, settings.bubbleOpacity)
                bubbleView?.badgeText = settings.targetLang.uppercase().take(2)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBubble() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Permita 'Sobrepor a outros apps' para usar a bolha.", Toast.LENGTH_LONG).show()
            return
        }
        if (bubbleView != null) return

        val bubble = FloatingBubbleView(this, dpToPx(58), 0.94f)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - dpToPx(64)
            y = (screenH * 0.42f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var downTime = 0L
        var moved = false
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            if (!moved) {
                longPressTriggered = true
                showQuickMenu()
            }
        }

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downTime = SystemClock.uptimeMillis()
                    moved = false
                    longPressTriggered = false
                    mainHandler.postDelayed(longPressRunnable, 480L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    params.x = (initialX + dx).coerceIn(0, screenW - bubble.width.coerceAtLeast(100))
                    params.y = (initialY + dy).coerceIn(dpToPx(28), screenH - bubble.height.coerceAtLeast(120))
                    runCatching { windowManager.updateViewLayout(bubble, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!moved && !longPressTriggered && SystemClock.uptimeMillis() - downTime < 460L) {
                        triggerTranslation()
                    } else if (moved) {
                        // Magnetic edge snap so the bubble never blocks screen content
                        val targetX = if (params.x + bubble.width / 2 < screenW / 2) {
                            dpToPx(6)
                        } else {
                            screenW - bubble.width - dpToPx(6)
                        }
                        params.x = targetX
                        runCatching { windowManager.updateViewLayout(bubble, params) }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    true
                }
                else -> false
            }
        }

        bubbleView = bubble
        bubbleParams = params
        runCatching { windowManager.addView(bubble, params) }
    }

    private fun triggerTranslation() {
        if (isTranslating) return
        if (overlayView != null) {
            removeOverlay()
            return
        }
        scope.launch {
            val settings = app.preferences.current()
            when (settings.activeMode) {
                TranslationMode.CHAT -> handleChatMode()
                TranslationMode.REGION -> showRegionSelector()
                TranslationMode.FULL_SCREEN, TranslationMode.COMIC -> captureAndTranslate(null)
            }
        }
    }

    private suspend fun handleChatMode() {
        val a11y = ChatAccessibilityService.instance
        if (a11y == null) {
            Toast.makeText(
                this,
                "Ative 'TelaTraduz • Modo Chat' em Acessibilidade para preenchimento automático.",
                Toast.LENGTH_LONG
            ).show()
            captureAndTranslate(null)
            return
        }
        val text = a11y.readActiveInputText()
        if (text.isNullOrBlank()) {
            // No input text focused: translate chat bubbles on screen instead!
            captureAndTranslate(null)
            return
        }
        val settings = app.preferences.current()
        bubbleView?.isBusy = true
        try {
            val (translated, src) = app.translationRepository.translateSingle(text, settings)
            val filled = a11y.setActiveInputText(translated)
            if (filled) {
                app.historyStore.add(
                    sourceText = text,
                    translatedText = translated,
                    sourceLang = src,
                    targetLang = settings.targetLang,
                    engine = settings.engine.labelPt,
                    origin = "chat"
                )
                Toast.makeText(this, "Mensagem traduzida!", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, e.localizedMessage ?: "Erro ao traduzir chat", Toast.LENGTH_SHORT).show()
        } finally {
            bubbleView?.isBusy = false
        }
    }

    private fun showRegionSelector() {
        removeQuickMenu()
        removeRegionSelector()
        val selector = RegionSelectorView(
            context = this,
            onRegionSelected = { rect ->
                removeRegionSelector()
                captureAndTranslate(rect)
            },
            onCancelled = { removeRegionSelector() }
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        regionView = selector
        runCatching { windowManager.addView(selector, params) }
    }

    private fun showQuickMenu() {
        if (quickMenuView != null) {
            removeQuickMenu()
            return
        }
        scope.launch {
            val currentMode = app.preferences.current().activeMode
            val menu = QuickMenuOverlayView(
                context = this@ScreenCaptureService,
                activeMode = currentMode,
                onSelectMode = { mode ->
                    scope.launch {
                        app.preferences.update { it.copy(activeMode = mode) }
                        removeQuickMenu()
                        Toast.makeText(this@ScreenCaptureService, "Modo: ${mode.labelPt}", Toast.LENGTH_SHORT).show()
                        if (mode == TranslationMode.REGION) showRegionSelector()
                    }
                },
                onOpenApp = {
                    removeQuickMenu()
                    val i = Intent(this@ScreenCaptureService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(i)
                },
                onStopService = {
                    removeQuickMenu()
                    stopSelf()
                },
                onCloseMenu = { removeQuickMenu() }
            )
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            quickMenuView = menu
            runCatching { windowManager.addView(menu, params) }
        }
    }

    private fun captureAndTranslate(cropRect: BoxRect?) {
        if (isTranslating) return
        val reader = imageReader
        if (mediaProjection == null || reader == null) {
            Toast.makeText(this, "Toque em ATIVAR no app para liberar a captura de tela.", Toast.LENGTH_LONG).show()
            val openIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(openIntent)
            return
        }

        isTranslating = true
        bubbleView?.isBusy = true
        bubbleView?.visibility = View.INVISIBLE

        scope.launch {
            var capturedBitmap: Bitmap? = null
            try {
                // Short wait so the hidden bubble frame is fully flushed before grabbing pixels
                delay(110L)
                capturedBitmap = withContext(Dispatchers.Default) { acquireLatestBitmap(reader) }
                bubbleView?.visibility = View.VISIBLE

                if (capturedBitmap == null) {
                    Toast.makeText(this@ScreenCaptureService, "Não foi possível capturar a tela.", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val startMs = SystemClock.elapsedRealtime()
                val settings = app.preferences.current()
                val comicMode = settings.activeMode == TranslationMode.COMIC
                val rawBlocks = app.ocrEngine.detectBlocks(
                    originalBitmap = capturedBitmap,
                    script = settings.ocrScript,
                    upscaleSmallText = settings.smallTextUpscale,
                    cropRect = cropRect,
                    lineByLine = !comicMode
                )

                if (rawBlocks.isEmpty()) {
                    Toast.makeText(
                        this@ScreenCaptureService,
                        "Nenhum texto encontrado. Tente ativar 'Ampliar texto pequeno' ou trocar o alfabeto OCR.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                // Only merge nearby lines inside speech bubbles in explicit Comic/Manga mode!
                val processedBlocks = if (comicMode) {
                    TextBlockMerger.mergeBlocks(rawBlocks, comicMode = true)
                } else {
                    rawBlocks
                }
                val sourceTexts = processedBlocks.map { it.text }

                val detectedSample = if (!settings.lockSourceLanguage && settings.autoDetectWhenUnlocked) {
                    app.translationRepository.detectLanguageOrNull(sourceTexts.joinToString(" "))
                } else {
                    null
                }
                val effectiveSource = SupportedLanguages.resolveSourceLanguage(
                    configuredSource = settings.sourceLang,
                    detectedSource = detectedSample,
                    locked = settings.lockSourceLanguage,
                    autoDetectEnabled = settings.autoDetectWhenUnlocked
                )

                val translatedTexts = app.translationRepository.translateBatch(
                    texts = sourceTexts,
                    sourceLang = effectiveSource,
                    targetLang = settings.targetLang,
                    settings = settings
                )

                val placed = OverlayLayoutEngine.layout(
                    blocks = processedBlocks,
                    translatedTexts = translatedTexts,
                    viewportWidth = capturedBitmap.width.toFloat(),
                    viewportHeight = capturedBitmap.height.toFloat(),
                    fontScale = settings.fontScale,
                    comicMode = comicMode,
                    antiOverlap = settings.comicAntiOverlap,
                    overlayAlpha = if (settings.eraseOriginalText) 1.0f else settings.overlayOpacity
                )

                // Render full PNG copy strictly for the "Salvar" gallery action
                val savedSnapshot = if (settings.eraseOriginalText) {
                    ImageTextInpainter.renderReplacedImage(
                        original = capturedBitmap,
                        placedBlocks = placed,
                        fontScale = settings.fontScale,
                        eraseOriginal = true
                    )
                } else null

                val elapsedMs = SystemClock.elapsedRealtime() - startMs
                val srcInfo = SupportedLanguages.byCode(effectiveSource)
                val tgtInfo = SupportedLanguages.byCode(settings.targetLang)
                val lockBadge = if (settings.lockSourceLanguage) "🔒" else ""
                val summary = "$lockBadge${srcInfo.code.uppercase()}→${tgtInfo.code.uppercase()} • ${placed.size} linhas • ${elapsedMs}ms"

                // Record concise history item
                app.historyStore.add(
                    sourceText = sourceTexts.take(3).joinToString(" | ").take(240),
                    translatedText = translatedTexts.take(3).joinToString(" | ").take(240),
                    sourceLang = effectiveSource,
                    targetLang = settings.targetLang,
                    engine = settings.engine.labelPt,
                    origin = if (comicMode) "comic" else "screen"
                )

                showTranslationOverlay(placed, summary, cropRect, savedSnapshot)
            } catch (e: Exception) {
                bubbleView?.visibility = View.VISIBLE
                Toast.makeText(
                    this@ScreenCaptureService,
                    e.localizedMessage ?: "Falha na tradução",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                capturedBitmap?.let { if (!it.isRecycled) it.recycle() }
                bubbleView?.visibility = View.VISIBLE
                bubbleView?.isBusy = false
                isTranslating = false
            }
        }
    }

    private fun acquireLatestBitmap(reader: ImageReader): Bitmap? {
        val image = reader.acquireLatestImage() ?: return null
        return try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val paddedBitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            paddedBitmap.copyPixelsFromBuffer(buffer)
            if (rowPadding == 0) {
                paddedBitmap
            } else {
                val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
                paddedBitmap.recycle()
                cropped
            }
        } finally {
            image.close()
        }
    }

    private fun getNavBarHeightPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(android.view.WindowInsets.Type.navigationBars())
            return insets.bottom
        }
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(48)
    }

    private fun showTranslationOverlay(
        placed: List<com.telatraduz.app.data.PlacedTranslation>,
        summary: String,
        lastCrop: BoxRect?,
        savedSnapshot: Bitmap? = null
    ) {
        removeOverlay()
        activeOverlayBitmap = savedSnapshot
        val saveAction: (() -> Unit)? = savedSnapshot?.let { bmp ->
            {
                scope.launch {
                    val res = ImageTextInpainter.saveToGallery(this@ScreenCaptureService, bmp)
                    Toast.makeText(
                        this@ScreenCaptureService,
                        if (res.isSuccess) "Salvo em ${res.getOrNull()}!" else "Erro ao salvar imagem.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        val ov = TranslationOverlayView(
            context = this,
            items = placed,
            summaryText = summary,
            navBarBottomPx = getNavBarHeightPx(),
            onSaveImage = saveAction,
            onDismiss = { removeOverlay() },
            onReTranslate = {
                removeOverlay()
                captureAndTranslate(lastCrop)
            }
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        overlayView = ov
        runCatching { windowManager.addView(ov, params) }
    }

    private fun removeOverlay() {
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        activeOverlayBitmap?.let { if (!it.isRecycled) it.recycle() }
        activeOverlayBitmap = null
    }

    private fun removeRegionSelector() {
        regionView?.let { runCatching { windowManager.removeView(it) } }
        regionView = null
    }

    private fun removeQuickMenu() {
        quickMenuView?.let { runCatching { windowManager.removeView(it) } }
        quickMenuView = null
    }

    private fun removeBubble() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    private fun releaseProjection() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val translatePi = PendingIntent.getService(
            this, 1,
            Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_TRANSLATE_NOW },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPi = PendingIntent.getService(
            this, 2,
            Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_translate_notif)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.notif_action_translate), translatePi)
            .addAction(0, getString(R.string.notif_action_stop), stopPi)
            .build()
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics).toInt()

    override fun onDestroy() {
        _isRunning.value = false
        removeOverlay()
        removeRegionSelector()
        removeQuickMenu()
        removeBubble()
        releaseProjection()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "telatraduz_capture_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.telatraduz.action.START"
        const val ACTION_STOP = "com.telatraduz.action.STOP"
        const val ACTION_TRANSLATE_NOW = "com.telatraduz.action.TRANSLATE_NOW"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun stop(context: Context) {
            context.startService(Intent(context, ScreenCaptureService::class.java).apply { action = ACTION_STOP })
        }
    }
}

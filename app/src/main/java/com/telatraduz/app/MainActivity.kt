package com.telatraduz.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.telatraduz.app.service.ScreenCaptureService
import com.telatraduz.app.ui.MainViewModel
import com.telatraduz.app.ui.screens.HomeScreen
import com.telatraduz.app.ui.screens.ImageCameraScreen
import com.telatraduz.app.ui.screens.ModelsHistoryScreen
import com.telatraduz.app.ui.screens.SettingsScreen
import com.telatraduz.app.ui.screens.TextVoiceScreen
import com.telatraduz.app.ui.theme.BrandColors
import com.telatraduz.app.ui.theme.TelaTraduzTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var pendingCameraUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TelaTraduzTheme {
                TelaTraduzRoot(
                    activity = this,
                    viewModel = viewModel,
                    createCameraUri = { createTempCameraUri() },
                    decodeBitmap = { uri -> decodeSampledBitmap(uri) },
                    getPendingCameraUri = { pendingCameraUri },
                    setPendingCameraUri = { pendingCameraUri = it }
                )
            }
        }
    }

    private fun createTempCameraUri(): Uri {
        val dir = File(cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    }

    private fun decodeSampledBitmap(uri: Uri): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxDim = 1800
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
}

@Composable
private fun TelaTraduzRoot(
    activity: ComponentActivity,
    viewModel: MainViewModel,
    createCameraUri: () -> Uri,
    decodeBitmap: (Uri) -> Bitmap?,
    getPendingCameraUri: () -> Uri?,
    setPendingCameraUri: (Uri?) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val isBubbleRunning by viewModel.isBubbleRunning.collectAsState()
    val isChatConnected by viewModel.isChatServiceConnected.collectAsState()
    val downloadedModels by viewModel.downloadedModels.collectAsState()
    val downloadingModels by viewModel.downloadingModels.collectAsState()
    val history by viewModel.history.collectAsState()
    val recentCodes by viewModel.recentLangCodes.collectAsState()
    val textState by viewModel.textState.collectAsState()
    val imageState by viewModel.imageState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableIntStateOf(0) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(activity)) }
    var hasNotif by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasOverlay = Settings.canDrawOverlays(activity)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotif = granted
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val intent = Intent(activity, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, res.data)
            }
            ContextCompat.startForegroundService(activity, intent)
        } else {
            Toast.makeText(activity, "Permissão de captura necessária para traduzir a tela.", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            decodeBitmap(it)?.let { bmp -> viewModel.processImageBitmap(bmp, origin = "image") }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok) {
            getPendingCameraUri()?.let { uri ->
                decodeBitmap(uri)?.let { bmp -> viewModel.processImageBitmap(bmp, origin = "camera") }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createCameraUri()
            setPendingCameraUri(uri)
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(activity, "Permissão de câmera negada.", Toast.LENGTH_SHORT).show()
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.updateTextInput(spoken)
                viewModel.translateInputText()
            }
        }
    }

    fun requestOverlay() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${activity.packageName}")
        )
        overlaySettingsLauncher.launch(intent)
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun toggleBubble() {
        if (isBubbleRunning) {
            ScreenCaptureService.stop(activity)
            return
        }
        hasOverlay = Settings.canDrawOverlays(activity)
        if (!hasOverlay) {
            Toast.makeText(activity, "Ative 'Sobrepor a outros apps' primeiro.", Toast.LENGTH_LONG).show()
            requestOverlay()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotif) {
            requestNotifications()
        }
        val mpm = activity.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    val navItems = listOf(
        Triple("Início", Icons.Rounded.AutoAwesome, 0),
        Triple("Texto", Icons.Rounded.Translate, 1),
        Triple("Imagem", Icons.Rounded.CameraAlt, 2),
        Triple("Modelos", Icons.Rounded.DownloadDone, 3),
        Triple("Ajustes", Icons.Rounded.Settings, 4)
    )

    Scaffold(
        containerColor = BrandColors.BgDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = BrandColors.SurfaceCard) {
                navItems.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandColors.Coral,
                            selectedTextColor = BrandColors.Coral,
                            indicatorColor = Color(0x22FF6242),
                            unselectedIconColor = BrandColors.TextMuted,
                            unselectedTextColor = BrandColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeTab) {
                0 -> HomeScreen(
                    settings = settings,
                    isBubbleRunning = isBubbleRunning,
                    hasOverlayPermission = hasOverlay,
                    hasNotificationPermission = hasNotif,
                    isChatServiceConnected = isChatConnected,
                    recentCodes = recentCodes,
                    downloadedCodes = downloadedModels,
                    onToggleBubble = { toggleBubble() },
                    onRequestOverlayPermission = { requestOverlay() },
                    onRequestNotificationPermission = { requestNotifications() },
                    onOpenAccessibilitySettings = {
                        activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onPickSource = { viewModel.setSourceLang(it) },
                    onPickTarget = { viewModel.setTargetLang(it) },
                    onSwapLanguages = { viewModel.swapLanguages() },
                    onToggleLockSource = {
                        viewModel.updateSettings { it.copy(lockSourceLanguage = !it.lockSourceLanguage) }
                    },
                    onSelectMode = { viewModel.setMode(it) },
                    onSelectEngine = { viewModel.setEngine(it) },
                    onSelectScript = { viewModel.setScript(it) }
                )
                1 -> TextVoiceScreen(
                    settings = settings,
                    state = textState,
                    recentCodes = recentCodes,
                    downloadedCodes = downloadedModels,
                    onInputChange = { viewModel.updateTextInput(it) },
                    onTranslate = { viewModel.translateInputText() },
                    onLaunchVoiceInput = {
                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.sourceLang)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale para traduzir…")
                        }
                        runCatching { voiceLauncher.launch(i) }.onFailure {
                            Toast.makeText(activity, "Reconhecimento de voz indisponível neste aparelho.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onPickSource = { viewModel.setSourceLang(it) },
                    onPickTarget = { viewModel.setTargetLang(it) },
                    onSwap = { viewModel.swapLanguages() },
                    onToggleLock = {
                        viewModel.updateSettings { it.copy(lockSourceLanguage = !it.lockSourceLanguage) }
                    }
                )
                2 -> ImageCameraScreen(
                    state = imageState,
                    onPickGallery = { galleryLauncher.launch("image/*") },
                    onOpenCamera = {
                        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            val uri = createCameraUri()
                            setPendingCameraUri(uri)
                            cameraLauncher.launch(uri)
                        } else {
                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onToggleOriginal = { viewModel.toggleImageOriginal() },
                    onToggleEraseMode = { viewModel.toggleEraseOriginal() },
                    onSaveImage = { viewModel.saveEditedImage() },
                    onShareImage = { viewModel.shareEditedImage() },
                    onClear = { viewModel.clearImage() }
                )
                3 -> ModelsHistoryScreen(
                    downloadedCodes = downloadedModels,
                    downloadingCodes = downloadingModels,
                    history = history,
                    onDownloadModel = { viewModel.downloadModel(it) },
                    onDeleteModel = { viewModel.deleteModel(it) },
                    onToggleFavorite = { viewModel.toggleHistoryFavorite(it) },
                    onDeleteHistory = { viewModel.deleteHistoryItem(it) },
                    onClearHistory = { viewModel.clearHistory() }
                )
                4 -> SettingsScreen(
                    settings = settings,
                    onUpdate = { transform -> viewModel.updateSettings(transform) }
                )
            }
        }
    }
}

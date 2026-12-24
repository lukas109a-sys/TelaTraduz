package com.telatraduz.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.telatraduz.app.TelaTraduzApp
import com.telatraduz.app.data.AppSettings
import com.telatraduz.app.data.HistoryItem
import com.telatraduz.app.data.OcrScript
import com.telatraduz.app.data.PlacedTranslation
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.data.TranslationEngine
import com.telatraduz.app.data.TranslationMode
import com.telatraduz.app.layout.OverlayLayoutEngine
import com.telatraduz.app.layout.TextBlockMerger
import com.telatraduz.app.ocr.ImageTextInpainter
import com.telatraduz.app.service.ChatAccessibilityService
import com.telatraduz.app.service.ScreenCaptureService
import com.telatraduz.app.translate.EngineComparisonItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TextTranslatorUiState(
    val input: String = "",
    val translated: String = "",
    val detectedSource: String = "en",
    val isLoading: Boolean = false,
    val comparisons: List<EngineComparisonItem> = emptyList(),
    val error: String? = null
)

data class ImageTranslatorUiState(
    val bitmap: Bitmap? = null,
    val editedBitmap: Bitmap? = null,
    val placedBlocks: List<PlacedTranslation> = emptyList(),
    val isProcessing: Boolean = false,
    val showOriginal: Boolean = false,
    val eraseOriginal: Boolean = true,
    val error: String? = null,
    val summary: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TelaTraduzApp

    val settings: StateFlow<AppSettings> = app.preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    val isBubbleRunning: StateFlow<Boolean> = ScreenCaptureService.isRunning
    val isChatServiceConnected: StateFlow<Boolean> = ChatAccessibilityService.isConnected
    val downloadedModels: StateFlow<Set<String>> = app.modelManager.downloadedCodes
    val downloadingModels: StateFlow<Set<String>> = app.modelManager.downloadingCodes
    val history: StateFlow<List<HistoryItem>> = app.historyStore.items

    private val _recentLangCodes = MutableStateFlow(listOf("pt", "en", "es", "ja", "ko"))
    val recentLangCodes: StateFlow<List<String>> = _recentLangCodes.asStateFlow()

    private val _textState = MutableStateFlow(TextTranslatorUiState())
    val textState: StateFlow<TextTranslatorUiState> = _textState.asStateFlow()

    private val _imageState = MutableStateFlow(ImageTranslatorUiState())
    val imageState: StateFlow<ImageTranslatorUiState> = _imageState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshModels()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun refreshModels() {
        viewModelScope.launch { app.modelManager.refreshDownloaded() }
    }

    fun downloadModel(code: String) {
        viewModelScope.launch {
            val res = app.modelManager.downloadModel(code)
            _statusMessage.value = if (res.isSuccess) {
                "Pacote offline '${SupportedLanguages.byCode(code).namePt}' baixado!"
            } else {
                "Erro ao baixar: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun deleteModel(code: String) {
        viewModelScope.launch {
            app.modelManager.deleteModel(code)
            _statusMessage.value = "Pacote '${SupportedLanguages.byCode(code).namePt}' removido."
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { app.preferences.update(transform) }
    }

    fun setSourceLang(code: String) {
        recordRecent(code)
        updateSettings {
            val recommended = SupportedLanguages.byCode(code).recommendedScript
            it.copy(
                sourceLang = code,
                ocrScript = if (code in listOf("ja", "zh", "zh-TW", "ko")) recommended else it.ocrScript
            )
        }
    }

    fun setTargetLang(code: String) {
        recordRecent(code)
        updateSettings { it.copy(targetLang = code) }
    }

    fun swapLanguages() {
        val current = settings.value
        if (current.sourceLang == SupportedLanguages.AUTO_CODE) return
        updateSettings {
            it.copy(sourceLang = current.targetLang, targetLang = current.sourceLang)
        }
    }

    fun setMode(mode: TranslationMode) = updateSettings { it.copy(activeMode = mode) }
    fun setEngine(engine: TranslationEngine) = updateSettings { it.copy(engine = engine) }
    fun setScript(script: OcrScript) = updateSettings { it.copy(ocrScript = script) }

    private fun recordRecent(code: String) {
        if (code == SupportedLanguages.AUTO_CODE) return
        _recentLangCodes.value = (listOf(code) + _recentLangCodes.value.filterNot { it == code }).take(6)
    }

    fun updateTextInput(value: String) {
        _textState.value = _textState.value.copy(input = value, error = null)
    }

    fun translateInputText() {
        val input = _textState.value.input.trim()
        if (input.isEmpty()) return
        val cfg = settings.value
        _textState.value = _textState.value.copy(isLoading = true, error = null)

        viewModelScope.launch {
            try {
                val (primary, usedSource) = app.translationRepository.translateSingle(input, cfg)
                val comparisons = app.translationRepository.compareEngines(
                    text = input,
                    sourceLang = usedSource,
                    targetLang = cfg.targetLang,
                    settings = cfg
                )
                _textState.value = _textState.value.copy(
                    translated = primary,
                    detectedSource = usedSource,
                    comparisons = comparisons,
                    isLoading = false
                )
                app.historyStore.add(
                    sourceText = input,
                    translatedText = primary,
                    sourceLang = usedSource,
                    targetLang = cfg.targetLang,
                    engine = cfg.engine.labelPt,
                    origin = "text"
                )
            } catch (e: Exception) {
                _textState.value = _textState.value.copy(
                    isLoading = false,
                    error = e.localizedMessage ?: "Falha ao traduzir"
                )
            }
        }
    }

    fun toggleHistoryFavorite(id: String) {
        viewModelScope.launch { app.historyStore.toggleFavorite(id) }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch { app.historyStore.delete(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            app.historyStore.clearNonFavorites()
            _statusMessage.value = "Histórico limpo (favoritos mantidos)."
        }
    }

    fun toggleImageOriginal() {
        _imageState.value = _imageState.value.copy(showOriginal = !_imageState.value.showOriginal)
    }

    fun toggleEraseOriginal() {
        val st = _imageState.value
        val nextErase = !st.eraseOriginal
        val bmp = st.bitmap
        val blocks = st.placedBlocks
        _imageState.value = st.copy(eraseOriginal = nextErase, isProcessing = bmp != null && blocks.isNotEmpty())
        updateSettings { it.copy(eraseOriginalText = nextErase) }
        if (bmp != null && blocks.isNotEmpty()) {
            viewModelScope.launch {
                val rendered = ImageTextInpainter.renderReplacedImage(
                    original = bmp,
                    placedBlocks = blocks,
                    fontScale = settings.value.fontScale,
                    eraseOriginal = nextErase
                )
                _imageState.value = _imageState.value.copy(
                    editedBitmap = rendered,
                    isProcessing = false
                )
            }
        }
    }

    fun saveEditedImage() {
        val bmp = _imageState.value.editedBitmap ?: _imageState.value.bitmap ?: return
        viewModelScope.launch {
            val res = ImageTextInpainter.saveToGallery(getApplication(), bmp)
            _statusMessage.value = if (res.isSuccess) {
                "Imagem salva em ${res.getOrNull()}!"
            } else {
                "Erro ao salvar: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun shareEditedImage() {
        val bmp = _imageState.value.editedBitmap ?: _imageState.value.bitmap ?: return
        viewModelScope.launch {
            runCatching { ImageTextInpainter.shareImage(getApplication(), bmp) }
                .onFailure { _statusMessage.value = "Erro ao compartilhar: ${it.localizedMessage}" }
        }
    }

    fun clearImage() {
        _imageState.value = ImageTranslatorUiState(eraseOriginal = settings.value.eraseOriginalText)
    }

    fun processImageBitmap(bitmap: Bitmap, origin: String = "image") {
        val cfg = settings.value
        _imageState.value = ImageTranslatorUiState(
            bitmap = bitmap,
            isProcessing = true,
            eraseOriginal = cfg.eraseOriginalText
        )

        viewModelScope.launch {
            try {
                val isComic = cfg.activeMode == TranslationMode.COMIC
                val raw = app.ocrEngine.detectBlocks(
                    originalBitmap = bitmap,
                    script = cfg.ocrScript,
                    upscaleSmallText = cfg.smallTextUpscale,
                    lineByLine = !isComic
                )
                if (raw.isEmpty()) {
                    _imageState.value = _imageState.value.copy(
                        isProcessing = false,
                        error = "Nenhum texto encontrado nesta imagem. Experimente trocar o alfabeto OCR."
                    )
                    return@launch
                }
                val merged = if (isComic) {
                    TextBlockMerger.mergeBlocks(raw, comicMode = true)
                } else {
                    raw
                }
                val sources = merged.map { it.text }
                val effectiveSource = SupportedLanguages.resolveSourceLanguage(
                    configuredSource = cfg.sourceLang,
                    detectedSource = if (!cfg.lockSourceLanguage && cfg.autoDetectWhenUnlocked) {
                        app.translationRepository.detectLanguageOrNull(sources.joinToString(" "))
                    } else null,
                    locked = cfg.lockSourceLanguage,
                    autoDetectEnabled = cfg.autoDetectWhenUnlocked
                )
                val translated = app.translationRepository.translateBatch(
                    texts = sources,
                    sourceLang = effectiveSource,
                    targetLang = cfg.targetLang,
                    settings = cfg
                )
                val placed = OverlayLayoutEngine.layout(
                    blocks = merged,
                    translatedTexts = translated,
                    viewportWidth = bitmap.width.toFloat(),
                    viewportHeight = bitmap.height.toFloat(),
                    fontScale = cfg.fontScale,
                    comicMode = isComic,
                    antiOverlap = cfg.comicAntiOverlap,
                    overlayAlpha = if (cfg.eraseOriginalText) 1.0f else cfg.overlayOpacity
                )
                val edited = ImageTextInpainter.renderReplacedImage(
                    original = bitmap,
                    placedBlocks = placed,
                    fontScale = cfg.fontScale,
                    eraseOriginal = cfg.eraseOriginalText
                )
                _imageState.value = _imageState.value.copy(
                    editedBitmap = edited,
                    placedBlocks = placed,
                    isProcessing = false,
                    summary = "${placed.size} blocos • ${effectiveSource.uppercase()} → ${cfg.targetLang.uppercase()} • ${if (cfg.eraseOriginalText) "Texto substituído" else "Balões"}"
                )
                app.historyStore.add(
                    sourceText = sources.take(3).joinToString(" | ").take(240),
                    translatedText = translated.take(3).joinToString(" | ").take(240),
                    sourceLang = effectiveSource,
                    targetLang = cfg.targetLang,
                    engine = cfg.engine.labelPt,
                    origin = origin
                )
            } catch (e: Exception) {
                _imageState.value = _imageState.value.copy(
                    isProcessing = false,
                    error = e.localizedMessage ?: "Erro ao processar imagem"
                )
            }
        }
    }
}

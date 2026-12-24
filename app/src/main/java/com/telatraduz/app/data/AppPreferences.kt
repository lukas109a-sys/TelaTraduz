package com.telatraduz.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "telatraduz_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val LOCK_SOURCE = booleanPreferencesKey("lock_source_lang")
        val AUTO_DETECT = booleanPreferencesKey("auto_detect_when_unlocked")
        val ENGINE = stringPreferencesKey("translation_engine")
        val OCR_SCRIPT = stringPreferencesKey("ocr_script")
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val COMIC_ANTI_OVERLAP = booleanPreferencesKey("comic_anti_overlap")
        val ERASE_ORIGINAL = booleanPreferencesKey("erase_original_text")
        val SMALL_TEXT_UPSCALE = booleanPreferencesKey("small_text_upscale")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val BUBBLE_SIZE_DP = intPreferencesKey("bubble_size_dp")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val AUTO_HIDE_ON_TAP = booleanPreferencesKey("auto_hide_on_tap")
        val CUSTOM_AI_ENDPOINT = stringPreferencesKey("custom_ai_endpoint")
        val CUSTOM_AI_MODEL = stringPreferencesKey("custom_ai_model")
        val CUSTOM_AI_API_KEY = stringPreferencesKey("custom_ai_api_key")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            sourceLang = p[Keys.SOURCE_LANG] ?: "en",
            targetLang = p[Keys.TARGET_LANG] ?: "pt",
            lockSourceLanguage = p[Keys.LOCK_SOURCE] ?: true,
            autoDetectWhenUnlocked = p[Keys.AUTO_DETECT] ?: false,
            engine = runCatching {
                TranslationEngine.valueOf(p[Keys.ENGINE] ?: TranslationEngine.ML_KIT_OFFLINE.name)
            }.getOrDefault(TranslationEngine.ML_KIT_OFFLINE),
            ocrScript = runCatching {
                OcrScript.valueOf(p[Keys.OCR_SCRIPT] ?: OcrScript.LATIN.name)
            }.getOrDefault(OcrScript.LATIN),
            activeMode = runCatching {
                TranslationMode.valueOf(p[Keys.ACTIVE_MODE] ?: TranslationMode.FULL_SCREEN.name)
            }.getOrDefault(TranslationMode.FULL_SCREEN),
            comicAntiOverlap = p[Keys.COMIC_ANTI_OVERLAP] ?: true,
            eraseOriginalText = p[Keys.ERASE_ORIGINAL] ?: true,
            smallTextUpscale = p[Keys.SMALL_TEXT_UPSCALE] ?: true,
            overlayOpacity = p[Keys.OVERLAY_OPACITY] ?: 0.92f,
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            bubbleSizeDp = p[Keys.BUBBLE_SIZE_DP] ?: 58,
            bubbleOpacity = p[Keys.BUBBLE_OPACITY] ?: 0.94f,
            autoHideOverlayOnTap = p[Keys.AUTO_HIDE_ON_TAP] ?: false,
            customAiEndpoint = p[Keys.CUSTOM_AI_ENDPOINT] ?: "https://api.openai.com/v1/chat/completions",
            customAiModel = p[Keys.CUSTOM_AI_MODEL] ?: "gpt-4o-mini",
            customAiApiKey = p[Keys.CUSTOM_AI_API_KEY] ?: ""
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val current = AppSettings(
                sourceLang = p[Keys.SOURCE_LANG] ?: "en",
                targetLang = p[Keys.TARGET_LANG] ?: "pt",
                lockSourceLanguage = p[Keys.LOCK_SOURCE] ?: true,
                autoDetectWhenUnlocked = p[Keys.AUTO_DETECT] ?: false,
                engine = runCatching {
                    TranslationEngine.valueOf(p[Keys.ENGINE] ?: TranslationEngine.ML_KIT_OFFLINE.name)
                }.getOrDefault(TranslationEngine.ML_KIT_OFFLINE),
                ocrScript = runCatching {
                    OcrScript.valueOf(p[Keys.OCR_SCRIPT] ?: OcrScript.LATIN.name)
                }.getOrDefault(OcrScript.LATIN),
                activeMode = runCatching {
                    TranslationMode.valueOf(p[Keys.ACTIVE_MODE] ?: TranslationMode.FULL_SCREEN.name)
                }.getOrDefault(TranslationMode.FULL_SCREEN),
                comicAntiOverlap = p[Keys.COMIC_ANTI_OVERLAP] ?: true,
                eraseOriginalText = p[Keys.ERASE_ORIGINAL] ?: true,
                smallTextUpscale = p[Keys.SMALL_TEXT_UPSCALE] ?: true,
                overlayOpacity = p[Keys.OVERLAY_OPACITY] ?: 0.92f,
                fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
                bubbleSizeDp = p[Keys.BUBBLE_SIZE_DP] ?: 58,
                bubbleOpacity = p[Keys.BUBBLE_OPACITY] ?: 0.94f,
                autoHideOverlayOnTap = p[Keys.AUTO_HIDE_ON_TAP] ?: false,
                customAiEndpoint = p[Keys.CUSTOM_AI_ENDPOINT] ?: "https://api.openai.com/v1/chat/completions",
                customAiModel = p[Keys.CUSTOM_AI_MODEL] ?: "gpt-4o-mini",
                customAiApiKey = p[Keys.CUSTOM_AI_API_KEY] ?: ""
            )
            val next = transform(current)
            p[Keys.SOURCE_LANG] = next.sourceLang
            p[Keys.TARGET_LANG] = next.targetLang
            p[Keys.LOCK_SOURCE] = next.lockSourceLanguage
            p[Keys.AUTO_DETECT] = next.autoDetectWhenUnlocked
            p[Keys.ENGINE] = next.engine.name
            p[Keys.OCR_SCRIPT] = next.ocrScript.name
            p[Keys.ACTIVE_MODE] = next.activeMode.name
            p[Keys.COMIC_ANTI_OVERLAP] = next.comicAntiOverlap
            p[Keys.ERASE_ORIGINAL] = next.eraseOriginalText
            p[Keys.SMALL_TEXT_UPSCALE] = next.smallTextUpscale
            p[Keys.OVERLAY_OPACITY] = next.overlayOpacity
            p[Keys.FONT_SCALE] = next.fontScale
            p[Keys.BUBBLE_SIZE_DP] = next.bubbleSizeDp
            p[Keys.BUBBLE_OPACITY] = next.bubbleOpacity
            p[Keys.AUTO_HIDE_ON_TAP] = next.autoHideOverlayOnTap
            p[Keys.CUSTOM_AI_ENDPOINT] = next.customAiEndpoint
            p[Keys.CUSTOM_AI_MODEL] = next.customAiModel
            p[Keys.CUSTOM_AI_API_KEY] = next.customAiApiKey
        }
    }
}

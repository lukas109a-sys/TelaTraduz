package com.telatraduz.app.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.telatraduz.app.data.AppSettings
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.data.TranslationEngine
import kotlinx.coroutines.tasks.await
import java.io.Closeable

data class EngineComparisonItem(
    val engine: TranslationEngine,
    val label: String,
    val resultText: String?,
    val error: String? = null
)

/**
 * Unified translation router with strict Source Language Lock enforcement,
 * ML Kit on-device caching, online fallback, and side-by-side multi-engine comparison.
 */
class TranslationRepository : Closeable {
    private val langIdentifier = LanguageIdentification.getClient()
    private val translatorCache = mutableMapOf<String, Translator>()

    suspend fun detectLanguageOrNull(text: String): String? {
        if (text.isBlank()) return null
        return runCatching {
            val tag = langIdentifier.identifyLanguage(text.take(300)).await()
            if (tag == "und") null else tag
        }.getOrNull()
    }

    suspend fun translateSingle(
        text: String,
        settings: AppSettings
    ): Pair<String, String> {
        val clean = text.trim()
        if (clean.isEmpty()) return "" to settings.sourceLang
        val detected = if (!settings.lockSourceLanguage && settings.autoDetectWhenUnlocked) {
            detectLanguageOrNull(clean)
        } else {
            null
        }
        val effectiveSource = SupportedLanguages.resolveSourceLanguage(
            configuredSource = settings.sourceLang,
            detectedSource = detected,
            locked = settings.lockSourceLanguage,
            autoDetectEnabled = settings.autoDetectWhenUnlocked
        )
        if (effectiveSource.equals(settings.targetLang, ignoreCase = true)) {
            return clean to effectiveSource
        }

        val list = translateBatch(listOf(clean), effectiveSource, settings.targetLang, settings)
        return (list.firstOrNull() ?: clean) to effectiveSource
    }

    suspend fun translateBatch(
        texts: List<String>,
        sourceLang: String,
        targetLang: String,
        settings: AppSettings
    ): List<String> {
        if (texts.isEmpty()) return emptyList()
        if (sourceLang.equals(targetLang, ignoreCase = true)) return texts

        return when (settings.engine) {
            TranslationEngine.ML_KIT_OFFLINE -> {
                translateBatchMlKit(texts, sourceLang, targetLang)
            }
            TranslationEngine.MY_MEMORY_ONLINE -> {
                texts.map { item ->
                    runCatching {
                        OnlineTranslators.translateWithMyMemory(item, sourceLang, targetLang)
                    }.getOrElse {
                        // Graceful fallback to offline ML Kit if network hiccups
                        runCatching { translateSingleMlKit(item, sourceLang, targetLang) }
                            .getOrDefault(item)
                    }
                }
            }
            TranslationEngine.CUSTOM_AI -> {
                OnlineTranslators.translateBatchWithCustomAi(texts, sourceLang, targetLang, settings)
            }
        }
    }

    /**
     * Runs available engines side-by-side (matching & surpassing EZ Screen Translator's multi-engine view,
     * with zero ads and zero premium paywall).
     */
    suspend fun compareEngines(
        text: String,
        sourceLang: String,
        targetLang: String,
        settings: AppSettings
    ): List<EngineComparisonItem> {
        val results = mutableListOf<EngineComparisonItem>()

        // 1. Offline ML Kit
        val mlResult = runCatching { translateSingleMlKit(text, sourceLang, targetLang) }
        results.add(
            EngineComparisonItem(
                engine = TranslationEngine.ML_KIT_OFFLINE,
                label = "ML Kit Offline (No aparelho)",
                resultText = mlResult.getOrNull(),
                error = mlResult.exceptionOrNull()?.localizedMessage
            )
        )

        // 2. MyMemory Online (free, 100+ languages)
        val mmResult = runCatching {
            OnlineTranslators.translateWithMyMemory(text, sourceLang, targetLang)
        }
        results.add(
            EngineComparisonItem(
                engine = TranslationEngine.MY_MEMORY_ONLINE,
                label = "MyMemory Online (100+ idiomas)",
                resultText = mmResult.getOrNull(),
                error = mmResult.exceptionOrNull()?.localizedMessage
            )
        )

        // 3. Custom AI (only if user configured an API key)
        if (settings.customAiApiKey.isNotBlank()) {
            val aiResult = runCatching {
                OnlineTranslators.translateBatchWithCustomAi(listOf(text), sourceLang, targetLang, settings)
                    .firstOrNull()
            }
            results.add(
                EngineComparisonItem(
                    engine = TranslationEngine.CUSTOM_AI,
                    label = "IA Contextual (${settings.customAiModel})",
                    resultText = aiResult.getOrNull(),
                    error = aiResult.exceptionOrNull()?.localizedMessage
                )
            )
        }

        return results
    }

    private suspend fun translateBatchMlKit(
        texts: List<String>,
        sourceLang: String,
        targetLang: String
    ): List<String> {
        val translator = getOrCreateTranslator(sourceLang, targetLang)
        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions).await()
        return texts.map { line ->
            if (line.isBlank()) line
            else runCatching { translator.translate(line).await() }.getOrDefault(line)
        }
    }

    private suspend fun translateSingleMlKit(
        text: String,
        sourceLang: String,
        targetLang: String
    ): String {
        val translator = getOrCreateTranslator(sourceLang, targetLang)
        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return translator.translate(text).await()
    }

    private fun getOrCreateTranslator(sourceLang: String, targetLang: String): Translator {
        val src = TranslateLanguage.fromLanguageTag(sourceLang)
            ?: throw IllegalArgumentException("Idioma de origem não disponível offline: $sourceLang")
        val tgt = TranslateLanguage.fromLanguageTag(targetLang)
            ?: throw IllegalArgumentException("Idioma de destino não disponível offline: $targetLang")
        val key = "$src->$tgt"
        return translatorCache.getOrPut(key) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(src)
                .setTargetLanguage(tgt)
                .build()
            Translation.getClient(options)
        }
    }

    override fun close() {
        translatorCache.values.forEach { runCatching { it.close() } }
        translatorCache.clear()
        runCatching { langIdentifier.close() }
    }
}

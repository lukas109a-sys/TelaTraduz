package com.telatraduz.app.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Manages on-device ML Kit translation models (zero cost, zero ads, works offline).
 */
class MlKitModelManager {
    private val modelManager = RemoteModelManager.getInstance()

    private val _downloadedCodes = MutableStateFlow<Set<String>>(emptySet())
    val downloadedCodes: StateFlow<Set<String>> = _downloadedCodes.asStateFlow()

    private val _downloadingCodes = MutableStateFlow<Set<String>>(emptySet())
    val downloadingCodes: StateFlow<Set<String>> = _downloadingCodes.asStateFlow()

    suspend fun refreshDownloaded() {
        runCatching {
            val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            _downloadedCodes.value = models.map { it.language }.toSet()
        }
    }

    suspend fun downloadModel(code: String): Result<Unit> = runCatching {
        val mlCode = TranslateLanguage.fromLanguageTag(code)
            ?: throw IllegalArgumentException("Idioma não suportado offline: $code")
        _downloadingCodes.value = _downloadingCodes.value + code
        try {
            val model = TranslateRemoteModel.Builder(mlCode).build()
            val conditions = DownloadConditions.Builder().build()
            modelManager.download(model, conditions).await()
            refreshDownloaded()
        } finally {
            _downloadingCodes.value = _downloadingCodes.value - code
        }
    }

    suspend fun deleteModel(code: String): Result<Unit> = runCatching {
        val mlCode = TranslateLanguage.fromLanguageTag(code)
            ?: return@runCatching
        val model = TranslateRemoteModel.Builder(mlCode).build()
        modelManager.deleteDownloadedModel(model).await()
        refreshDownloaded()
    }
}

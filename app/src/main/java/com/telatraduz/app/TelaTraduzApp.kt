package com.telatraduz.app

import android.app.Application
import com.telatraduz.app.data.AppPreferences
import com.telatraduz.app.data.HistoryStore
import com.telatraduz.app.ocr.OcrEngine
import com.telatraduz.app.translate.MlKitModelManager
import com.telatraduz.app.translate.TranslationRepository

class TelaTraduzApp : Application() {
    lateinit var preferences: AppPreferences
        private set
    lateinit var historyStore: HistoryStore
        private set
    lateinit var modelManager: MlKitModelManager
        private set
    lateinit var translationRepository: TranslationRepository
        private set
    lateinit var ocrEngine: OcrEngine
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        historyStore = HistoryStore(this)
        modelManager = MlKitModelManager()
        translationRepository = TranslationRepository()
        ocrEngine = OcrEngine()
    }
}

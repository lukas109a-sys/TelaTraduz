package com.telatraduz.app.data

import com.google.mlkit.vision.text.Text

/**
 * Pure bounding rectangle so layout & merge algorithms can be unit-tested on the JVM
 * without depending on Android's android.graphics.Rect.
 */
data class BoxRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = width * height

    fun intersects(other: BoxRect, padding: Float = 0f): Boolean {
        return left - padding < other.right &&
            right + padding > other.left &&
            top - padding < other.bottom &&
            bottom + padding > other.top
    }

    fun union(other: BoxRect): BoxRect = BoxRect(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom)
    )

    fun shift(dx: Float, dy: Float): BoxRect = BoxRect(
        left = left + dx,
        top = top + dy,
        right = right + dx,
        bottom = bottom + dy
    )
}

enum class TranslationMode(val labelPt: String, val subtitlePt: String) {
    FULL_SCREEN("Tela Inteira", "Traduz tudo na tela com 1 toque"),
    REGION("Selecionar Área", "Arraste para traduzir um trecho específico"),
    COMIC("Mangá & HQ", "Agrupa balões sem sobrepor palavras"),
    CHAT("Modo Chat", "Preenche resposta traduzida automaticamente")
}

enum class TranslationEngine(val labelPt: String, val descPt: String, val requiresNetwork: Boolean) {
    ML_KIT_OFFLINE("Offline (ML Kit)", "Grátis, instantâneo, 100% privado no aparelho", false),
    MY_MEMORY_ONLINE("Online (MyMemory)", "Mais de 100 idiomas sem precisar de chave", true),
    CUSTOM_AI("IA Contextual (API)", "Gemini ou OpenAI compatível para jogos e mangás", true)
}

enum class OcrScript(val labelPt: String, val hintPt: String) {
    LATIN("Latino", "PT, EN, ES, FR, DE, IT…"),
    JAPANESE("Japonês", "Mangás, RPGs, Kanji/Kana"),
    CHINESE("Chinês", "Manhua, Simpl./Trad."),
    KOREAN("Coreano", "Manhwa, Hangul")
}

data class LanguageInfo(
    val code: String,
    val namePt: String,
    val nativeName: String,
    val flag: String,
    val mlKitSupported: Boolean = true,
    val recommendedScript: OcrScript = OcrScript.LATIN
)

data class DetectedBlock(
    val id: Int,
    val text: String,
    val box: BoxRect,
    val isVertical: Boolean = false,
    val backgroundColor: Int = 0xEE181B24.toInt(),
    val sampleLuma: Float = 0.1f,
    val lineCount: Int = 1
)

data class PlacedTranslation(
    val id: Int,
    val originalText: String,
    val translatedText: String,
    val originalBox: BoxRect,
    val displayBox: BoxRect,
    val fontSizePx: Float,
    val lines: List<String>,
    val backgroundColor: Int,
    val textColor: Int,
    val isVerticalSource: Boolean = false,
    val leftAligned: Boolean = false,
    val singleLine: Boolean = false
)

data class TranslationResult(
    val sourceLang: String,
    val targetLang: String,
    val engineUsed: TranslationEngine,
    val blocks: List<PlacedTranslation>,
    val durationMs: Long,
    val warning: String? = null
)

data class HistoryItem(
    val id: String,
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val engine: String,
    val timestampMs: Long,
    val favorite: Boolean = false,
    val origin: String = "screen" // screen, text, voice, image, chat
)

data class AppSettings(
    val sourceLang: String = "en",
    val targetLang: String = "pt",
    /** Explicit lock fixes the top EZ Screen Translator user complaint (auto-resetting language). */
    val lockSourceLanguage: Boolean = true,
    val autoDetectWhenUnlocked: Boolean = false,
    val engine: TranslationEngine = TranslationEngine.ML_KIT_OFFLINE,
    val ocrScript: OcrScript = OcrScript.LATIN,
    val activeMode: TranslationMode = TranslationMode.FULL_SCREEN,
    val comicAntiOverlap: Boolean = true,
    val eraseOriginalText: Boolean = true,
    val smallTextUpscale: Boolean = true,
    val overlayOpacity: Float = 0.90f,
    val fontScale: Float = 1.0f,
    val bubbleSizeDp: Int = 58,
    val bubbleOpacity: Float = 0.92f,
    val autoHideOverlayOnTap: Boolean = false,
    val customAiEndpoint: String = "https://api.openai.com/v1/chat/completions",
    val customAiModel: String = "gpt-4o-mini",
    val customAiApiKey: String = ""
)

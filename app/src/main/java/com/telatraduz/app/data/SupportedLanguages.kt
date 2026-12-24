package com.telatraduz.app.data

/**
 * Rich catalog of languages: 59+ ML Kit Offline models plus extra online-only languages (100+ total coverage).
 * Every ML Kit code matches com.google.mlkit.nl.translate.TranslateLanguage string constants.
 */
object SupportedLanguages {
    const val AUTO_CODE = "auto"

    val autoLanguage = LanguageInfo(
        code = AUTO_CODE,
        namePt = "Detectar automaticamente",
        nativeName = "Auto",
        flag = "🌐",
        mlKitSupported = false
    )

    val all: List<LanguageInfo> = listOf(
        LanguageInfo("pt", "Português", "Português (BR)", "🇧🇷", true),
        LanguageInfo("en", "Inglês", "English", "🇺🇸", true),
        LanguageInfo("es", "Espanhol", "Español", "🇪🇸", true),
        LanguageInfo("ja", "Japonês", "日本語", "🇯🇵", true, OcrScript.JAPANESE),
        LanguageInfo("ko", "Coreano", "한국어", "🇰🇷", true, OcrScript.KOREAN),
        LanguageInfo("zh", "Chinês (Simplificado)", "简体中文", "🇨🇳", true, OcrScript.CHINESE),
        LanguageInfo("fr", "Francês", "Français", "🇫🇷", true),
        LanguageInfo("de", "Alemão", "Deutsch", "🇩🇪", true),
        LanguageInfo("it", "Italiano", "Italiano", "🇮🇹", true),
        LanguageInfo("ru", "Russo", "Русский", "🇷🇺", true),
        LanguageInfo("ar", "Árabe", "العربية", "🇸🇦", true),
        LanguageInfo("hi", "Hindi", "हिन्दी", "🇮🇳", true),
        LanguageInfo("tr", "Turco", "Türkçe", "🇹🇷", true),
        LanguageInfo("nl", "Holandês", "Nederlands", "🇳🇱", true),
        LanguageInfo("pl", "Polonês", "Polski", "🇵🇱", true),
        LanguageInfo("sv", "Sueco", "Svenska", "🇸🇪", true),
        LanguageInfo("no", "Norueguês", "Norsk", "🇳🇴", true),
        LanguageInfo("da", "Dinamarquês", "Dansk", "🇩🇰", true),
        LanguageInfo("fi", "Finlandês", "Suomi", "🇫🇮", true),
        LanguageInfo("cs", "Tcheco", "Čeština", "🇨🇿", true),
        LanguageInfo("el", "Grego", "Ελληνικά", "🇬🇷", true),
        LanguageInfo("he", "Hebraico", "עברית", "🇮🇱", true),
        LanguageInfo("hu", "Húngaro", "Magyar", "🇭🇺", true),
        LanguageInfo("id", "Indonésio", "Bahasa Indonesia", "🇮🇩", true),
        LanguageInfo("ms", "Malaio", "Bahasa Melayu", "🇲🇾", true),
        LanguageInfo("th", "Tailandês", "ไทย", "🇹🇭", true),
        LanguageInfo("vi", "Vietnamita", "Tiếng Việt", "🇻🇳", true),
        LanguageInfo("uk", "Ucraniano", "Українська", "🇺🇦", true),
        LanguageInfo("ro", "Romeno", "Română", "🇷🇴", true),
        LanguageInfo("bg", "Búlgaro", "Български", "🇧🇬", true),
        LanguageInfo("ca", "Catalão", "Català", "🇪🇸", true),
        LanguageInfo("hr", "Croata", "Hrvatski", "🇭🇷", true),
        LanguageInfo("sk", "Eslovaco", "Slovenčina", "🇸🇰", true),
        LanguageInfo("sl", "Esloveno", "Slovenščina", "🇸🇮", true),
        LanguageInfo("et", "Estoniano", "Eesti", "🇪🇪", true),
        LanguageInfo("lt", "Lituano", "Lietuvių", "🇱🇹", true),
        LanguageInfo("lv", "Letão", "Latviešu", "🇱🇻", true),
        LanguageInfo("fa", "Persa", "فارسی", "🇮🇷", true),
        LanguageInfo("ur", "Urdu", "اردو", "🇵🇰", true),
        LanguageInfo("bn", "Bengali", "বাংলা", "🇧🇩", true),
        LanguageInfo("ta", "Tâmil", "தமிழ்", "🇮🇳", true),
        LanguageInfo("te", "Telugu", "తెలుగు", "🇮🇳", true),
        LanguageInfo("mr", "Marati", "मराठी", "🇮🇳", true),
        LanguageInfo("gu", "Guzerate", "ગુજરાતી", "🇮🇳", true),
        LanguageInfo("kn", "Canarês", "ಕನ್ನಡ", "🇮🇳", true),
        LanguageInfo("tl", "Tagalo / Filipino", "Filipino", "🇵🇭", true),
        LanguageInfo("af", "Africâner", "Afrikaans", "🇿🇦", true),
        LanguageInfo("sq", "Albanês", "Shqip", "🇦🇱", true),
        LanguageInfo("be", "Bielorrusso", "Беларуская", "🇧🇾", true),
        LanguageInfo("eo", "Esperanto", "Esperanto", "🌍", true),
        LanguageInfo("gl", "Galego", "Galego", "🇪🇸", true),
        LanguageInfo("ka", "Georgiano", "ქართული", "🇬🇪", true),
        LanguageInfo("ht", "Crioulo Haitiano", "Kreyòl", "🇭🇹", true),
        LanguageInfo("is", "Islandês", "Íslenska", "🇮🇸", true),
        LanguageInfo("ga", "Irlandês", "Gaeilge", "🇮🇪", true),
        LanguageInfo("mk", "Macedônio", "Македонски", "🇲🇰", true),
        LanguageInfo("mt", "Maltês", "Malti", "🇲🇹", true),
        LanguageInfo("sw", "Suaíli", "Kiswahili", "🇰🇪", true),
        LanguageInfo("cy", "Galês", "Cymraeg", "🏴", true),
        // Extra online-only languages (expand coverage beyond offline ML Kit)
        LanguageInfo("zh-TW", "Chinês (Tradicional)", "繁體中文", "🇹🇼", false, OcrScript.CHINESE),
        LanguageInfo("sr", "Sérvio", "Српски", "🇷🇸", false),
        LanguageInfo("bs", "Bósnio", "Bosanski", "🇧🇦", false),
        LanguageInfo("az", "Azerbaijano", "Azərbaycan", "🇦🇿", false),
        LanguageInfo("hy", "Armênio", "Հայերեն", "🇦🇲", false),
        LanguageInfo("kk", "Cazaque", "Қазақ", "🇰🇿", false),
        LanguageInfo("uz", "Uzbeque", "Oʻzbek", "🇺🇿", false),
        LanguageInfo("mn", "Mongol", "Монгол", "🇲🇳", false),
        LanguageInfo("ne", "Nepalês", "नेपाली", "🇳🇵", false),
        LanguageInfo("si", "Cingalês", "සිංහල", "🇱🇰", false),
        LanguageInfo("km", "Khmer", "ខ្មែរ", "🇰🇭", false),
        LanguageInfo("lo", "Laosiano", "ລາວ", "🇱🇦", false),
        LanguageInfo("my", "Birmanês", "မြန်မာ", "🇲🇲", false),
        LanguageInfo("ml", "Malaiala", "മലയാളം", "🇮🇳", false),
        LanguageInfo("pa", "Punjabi", "ਪੰਜਾਬੀ", "🇮🇳", false),
        LanguageInfo("eu", "Basco", "Euskara", "🇪🇸", false),
        LanguageInfo("la", "Latim", "Latina", "🏛️", false),
        LanguageInfo("jv", "Javanês", "Basa Jawa", "🇮🇩", false),
        LanguageInfo("su", "Sundanês", "Basa Sunda", "🇮🇩", false),
        LanguageInfo("ceb", "Cebuano", "Cebuano", "🇵🇭", false),
        LanguageInfo("yo", "Iorubá", "Yorùbá", "🇳🇬", false),
        LanguageInfo("zu", "Zulu", "isiZulu", "🇿🇦", false),
        LanguageInfo("am", "Amárico", "አማርኛ", "🇪🇹", false),
        LanguageInfo("ha", "Hauçá", "Hausa", "🇳🇬", false),
        LanguageInfo("so", "Somali", "Soomaali", "🇸🇴", false),
        LanguageInfo("ps", "Pachto", "پښتو", "🇦🇫", false),
        LanguageInfo("ku", "Curdo", "Kurdî", "🌍", false),
        LanguageInfo("yi", "Iídiche", "ייִדיש", "🌍", false),
        LanguageInfo("lb", "Luxemburguês", "Lëtzebuergesch", "🇱🇺", false),
        LanguageInfo("fy", "Frísio", "Frysk", "🇳🇱", false),
        LanguageInfo("gd", "Gaélico Escocês", "Gàidhlig", "🏴", false),
        LanguageInfo("mg", "Malgaxe", "Malagasy", "🇲🇬", false),
        LanguageInfo("sn", "Shona", "chiShona", "🇿🇼", false),
        LanguageInfo("st", "Sessoto", "Sesotho", "🇱🇸", false),
        LanguageInfo("xh", "Xhosa", "isiXhosa", "🇿🇦", false),
        LanguageInfo("ig", "Igbo", "Igbo", "🇳🇬", false),
        LanguageInfo("ny", "Chichewa", "Chichewa", "🇲🇼", false),
        LanguageInfo("sm", "Samoano", "Samoa", "🇼🇸", false),
        LanguageInfo("mi", "Maori", "Māori", "🇳🇿", false),
        LanguageInfo("haw", "Havaiano", "ʻŌlelo Hawaiʻi", "🇺🇸", false),
        LanguageInfo("co", "Corso", "Corsu", "🇫🇷", false),
        LanguageInfo("sd", "Sindi", "سنڌي", "🇵🇰", false)
    )

    val offlineSupported: List<LanguageInfo> get() = all.filter { it.mlKitSupported }

    fun byCode(code: String): LanguageInfo {
        if (code == AUTO_CODE) return autoLanguage
        return all.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: all.firstOrNull { it.code == code.substringBefore("-") }
            ?: all.first()
    }

    /**
     * Resolves the effective source language respecting the user's explicit lock.
     * Prevents the EZ Screen Translator bug where source language switches on its own.
     */
    fun resolveSourceLanguage(
        configuredSource: String,
        detectedSource: String?,
        locked: Boolean,
        autoDetectEnabled: Boolean
    ): String {
        if (locked) {
            return if (configuredSource == AUTO_CODE) "en" else configuredSource
        }
        if (autoDetectEnabled || configuredSource == AUTO_CODE) {
            return if (!detectedSource.isNullOrBlank() && detectedSource != "und") {
                detectedSource
            } else {
                if (configuredSource == AUTO_CODE) "en" else configuredSource
            }
        }
        return configuredSource
    }
}

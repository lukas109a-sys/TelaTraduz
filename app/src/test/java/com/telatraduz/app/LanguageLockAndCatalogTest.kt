package com.telatraduz.app

import com.telatraduz.app.data.SupportedLanguages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageLockAndCatalogTest {

    @Test
    fun `language catalog supports over 100 total languages and 55+ offline`() {
        assertTrue("Expected >= 100 total languages, got ${SupportedLanguages.all.size}", SupportedLanguages.all.size >= 100)
        assertTrue("Expected >= 55 offline languages, got ${SupportedLanguages.offlineSupported.size}", SupportedLanguages.offlineSupported.size >= 55)
    }

    @Test
    fun `locked source language never switches when auto-detection guesses another language`() {
        val resolved = SupportedLanguages.resolveSourceLanguage(
            configuredSource = "en",
            detectedSource = "pt",
            locked = true,
            autoDetectEnabled = true
        )
        assertEquals("en", resolved)
    }

    @Test
    fun `unlocked source language accepts auto-detected tag`() {
        val resolved = SupportedLanguages.resolveSourceLanguage(
            configuredSource = "en",
            detectedSource = "ja",
            locked = false,
            autoDetectEnabled = true
        )
        assertEquals("ja", resolved)
    }
}

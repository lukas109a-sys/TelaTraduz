package com.telatraduz.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.data.AppSettings
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.ui.TextTranslatorUiState
import com.telatraduz.app.ui.components.LanguagePairCard
import com.telatraduz.app.ui.components.LanguagePickerSheet
import com.telatraduz.app.ui.theme.BrandColors
import java.util.Locale

/**
 * Text & Voice Translator screen inspired by screenshot 6:
 * Includes voice input (SpeechRecognizer), TTS read-aloud, Copy/Share,
 * AND side-by-side multi-engine comparison (ML Kit Offline vs MyMemory Online vs Custom AI).
 */
@Composable
fun TextVoiceScreen(
    settings: AppSettings,
    state: TextTranslatorUiState,
    recentCodes: List<String>,
    downloadedCodes: Set<String>,
    onInputChange: (String) -> Unit,
    onTranslate: () -> Unit,
    onLaunchVoiceInput: () -> Unit,
    onPickSource: (String) -> Unit,
    onPickTarget: (String) -> Unit,
    onSwap: () -> Unit,
    onToggleLock: () -> Unit
) {
    val context = LocalContext.current
    var pickingSource by remember { mutableStateOf(false) }
    var pickingTarget by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) {}
        instance
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { tts.shutdown() } }
    }

    fun speak(text: String, langCode: String) {
        if (text.isBlank()) return
        runCatching {
            tts.language = Locale.forLanguageTag(langCode)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tt_tts")
        }
    }

    fun copy(text: String) {
        if (text.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("TelaTraduz", text))
        Toast.makeText(context, "Copiado!", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Texto & Voz", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Traduza digitando ou falando e compare motores lado a lado.",
            style = MaterialTheme.typography.bodyMedium
        )

        LanguagePairCard(
            sourceCode = settings.sourceLang,
            targetCode = settings.targetLang,
            sourceLocked = settings.lockSourceLanguage,
            onPickSource = { pickingSource = true },
            onPickTarget = { pickingTarget = true },
            onSwap = onSwap,
            onToggleLock = onToggleLock
        )

        // Input Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BrandColors.SurfaceCard,
            border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = state.input,
                    onValueChange = onInputChange,
                    placeholder = { Text("Digite, cole ou use o microfone…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandColors.Coral,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = BrandColors.SurfaceElevated,
                        unfocusedContainerColor = BrandColors.SurfaceElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onLaunchVoiceInput) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Falar", tint = BrandColors.Amber)
                    }
                    IconButton(onClick = { speak(state.input, settings.sourceLang) }) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Ouvir", tint = BrandColors.TextSecondary)
                    }
                    if (state.input.isNotEmpty()) {
                        IconButton(onClick = { onInputChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Limpar", tint = BrandColors.TextSecondary)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onTranslate,
                        enabled = state.input.isNotBlank() && !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.Coral,
                            contentColor = Color(0xFF10131B)
                        )
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF10131B)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Traduzir", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        state.error?.let { err ->
            Text(err, color = Color(0xFFFF6B6B), fontSize = 13.sp)
        }

        // Primary Output Card
        if (state.translated.isNotBlank()) {
            val tgt = SupportedLanguages.byCode(settings.targetLang)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = BrandColors.SurfaceCard,
                border = BorderStroke(1.dp, Color(0x55FF6242))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${tgt.flag} ${tgt.namePt}", fontWeight = FontWeight.Bold, color = BrandColors.Amber)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { speak(state.translated, settings.targetLang) }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Ouvir tradução")
                        }
                        IconButton(onClick = { copy(state.translated) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar")
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, state.translated)
                            }
                            context.startActivity(Intent.createChooser(send, "Compartilhar tradução"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Compartilhar")
                        }
                    }
                    Text(
                        text = state.translated,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium,
                        color = BrandColors.TextPrimary
                    )
                }
            }
        }

        // Multi-engine Comparison Cards (like screenshot 6!)
        if (state.comparisons.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "COMPARAÇÃO ENTRE MOTORES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = BrandColors.TextMuted
            )
            state.comparisons.forEach { comp ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BrandColors.SurfaceCard,
                    border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = comp.label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.Sky
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = comp.resultText ?: (comp.error ?: "Indisponível"),
                                fontSize = 14.sp,
                                color = if (comp.resultText != null) BrandColors.TextPrimary else BrandColors.TextMuted
                            )
                        }
                        if (comp.resultText != null) {
                            IconButton(onClick = { copy(comp.resultText) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar", tint = BrandColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (pickingSource) {
        LanguagePickerSheet(
            title = "Idioma de origem",
            selectedCode = settings.sourceLang,
            recentCodes = recentCodes,
            downloadedCodes = downloadedCodes,
            onSelect = { onPickSource(it); pickingSource = false },
            onDismiss = { pickingSource = false }
        )
    }
    if (pickingTarget) {
        LanguagePickerSheet(
            title = "Idioma de destino",
            selectedCode = settings.targetLang,
            recentCodes = recentCodes,
            downloadedCodes = downloadedCodes,
            onSelect = { onPickTarget(it); pickingTarget = false },
            onDismiss = { pickingTarget = false }
        )
    }
}

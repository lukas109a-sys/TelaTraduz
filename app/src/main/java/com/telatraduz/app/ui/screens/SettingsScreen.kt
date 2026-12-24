package com.telatraduz.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.data.AppSettings
import com.telatraduz.app.ui.theme.BrandColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Personalize a leitura de mangás, jogos e a bolha flutuante.",
            style = MaterialTheme.typography.bodyMedium
        )

        // OCR & Anti-Overlap Card
        SettingsCard("QUALIDADE E ANTI-SOBREPOSIÇÃO") {
            ToggleRow(
                title = "Apagar texto original (Inpainting)",
                subtitle = "Remove o texto em outra língua e escreve em português direto na imagem/balão",
                checked = settings.eraseOriginalText,
                onCheckedChange = { v -> onUpdate { it.copy(eraseOriginalText = v) } }
            )
            ToggleRow(
                title = "Anti-sobreposição inteligente",
                subtitle = "Separa balões e redimensiona a fonte para nunca empilhar palavras em HQs e lojas",
                checked = settings.comicAntiOverlap,
                onCheckedChange = { v -> onUpdate { it.copy(comicAntiOverlap = v) } }
            )
            ToggleRow(
                title = "Ampliar texto pequeno (OCR)",
                subtitle = "Melhora leitura de legendas minúsculas de jogos e mangás",
                checked = settings.smallTextUpscale,
                onCheckedChange = { v -> onUpdate { it.copy(smallTextUpscale = v) } }
            )
            ToggleRow(
                title = "Travar idioma de origem",
                subtitle = "Evita o bug de troca automática para o idioma errado",
                checked = settings.lockSourceLanguage,
                onCheckedChange = { v -> onUpdate { it.copy(lockSourceLanguage = v) } }
            )
            ToggleRow(
                title = "Detectar idioma se destravado",
                subtitle = "Usa identificação ML Kit quando o cadeado estiver aberto",
                checked = settings.autoDetectWhenUnlocked,
                onCheckedChange = { v -> onUpdate { it.copy(autoDetectWhenUnlocked = v) } }
            )
        }

        // Visual Overlay & Bubble Sliders
        SettingsCard("APARÊNCIA DO OVERLAY E BOLHA") {
            SliderRow(
                label = "Opacidade dos balões traduzidos",
                valueLabel = "${(settings.overlayOpacity * 100).roundToInt()}%",
                value = settings.overlayOpacity,
                range = 0.55f..1.0f,
                onValueChange = { v -> onUpdate { it.copy(overlayOpacity = v) } }
            )
            SliderRow(
                label = "Tamanho da fonte na tela",
                valueLabel = "${(settings.fontScale * 100).roundToInt()}%",
                value = settings.fontScale,
                range = 0.75f..1.35f,
                onValueChange = { v -> onUpdate { it.copy(fontScale = v) } }
            )
            SliderRow(
                label = "Tamanho da bolha flutuante",
                valueLabel = "${settings.bubbleSizeDp} dp",
                value = settings.bubbleSizeDp.toFloat(),
                range = 46f..74f,
                onValueChange = { v -> onUpdate { it.copy(bubbleSizeDp = v.roundToInt()) } }
            )
            SliderRow(
                label = "Opacidade da bolha",
                valueLabel = "${(settings.bubbleOpacity * 100).roundToInt()}%",
                value = settings.bubbleOpacity,
                range = 0.45f..1.0f,
                onValueChange = { v -> onUpdate { it.copy(bubbleOpacity = v) } }
            )
        }

        // Optional Custom AI API Key (Gemini OpenAI-compat / OpenAI / Groq / OpenRouter)
        SettingsCard("IA CONTEXTUAL (OPCIONAL • SEM ASSINATURA)") {
            Text(
                "Use sua própria chave API (OpenAI, Groq, OpenRouter ou Gemini compatível) para traduções contextuais incríveis em RPGs e mangás. A chave fica salva apenas neste aparelho.",
                fontSize = 12.sp,
                color = BrandColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandColors.Coral,
                unfocusedBorderColor = BrandColors.StrokeSubtle,
                focusedContainerColor = BrandColors.SurfaceElevated,
                unfocusedContainerColor = BrandColors.SurfaceElevated
            )
            OutlinedTextField(
                value = settings.customAiEndpoint,
                onValueChange = { v -> onUpdate { it.copy(customAiEndpoint = v) } },
                label = { Text("Endpoint HTTPS") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = settings.customAiModel,
                onValueChange = { v -> onUpdate { it.copy(customAiModel = v) } },
                label = { Text("Modelo (ex: gpt-4o-mini, gemini-2.0-flash)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = settings.customAiApiKey,
                onValueChange = { v -> onUpdate { it.copy(customAiApiKey = v) } },
                label = { Text("Chave API (Bearer)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Privacy Promise Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0x1422C55E),
            border = BorderStroke(1.dp, Color(0x5522C55E))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = BrandColors.Emerald,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Privacidade Total • Zero Anúncios", fontWeight = FontWeight.Bold, color = BrandColors.Emerald)
                    Text(
                        "Sem anúncios em vídeo, sem coleta de localização ou dados financeiros. No modo offline, nenhuma captura sai do seu celular.",
                        fontSize = 12.sp,
                        color = BrandColors.TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = BrandColors.SurfaceCard,
        border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = BrandColors.Amber
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, fontSize = 11.5.sp, color = BrandColors.TextSecondary, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF10131B),
                checkedTrackColor = BrandColors.Coral
            )
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BrandColors.Amber)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BrandColors.Coral,
                activeTrackColor = BrandColors.Coral
            )
        )
    }
}

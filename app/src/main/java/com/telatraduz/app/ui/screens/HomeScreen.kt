package com.telatraduz.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.data.AppSettings
import com.telatraduz.app.data.OcrScript
import com.telatraduz.app.data.TranslationMode
import com.telatraduz.app.ui.components.EnginePickerSheet
import com.telatraduz.app.ui.components.LanguagePairCard
import com.telatraduz.app.ui.components.LanguagePickerSheet
import com.telatraduz.app.ui.theme.BrandColors

@Composable
fun HomeScreen(
    settings: AppSettings,
    isBubbleRunning: Boolean,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    isChatServiceConnected: Boolean,
    recentCodes: List<String>,
    downloadedCodes: Set<String>,
    onToggleBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onPickSource: (String) -> Unit,
    onPickTarget: (String) -> Unit,
    onSwapLanguages: () -> Unit,
    onToggleLockSource: () -> Unit,
    onSelectMode: (TranslationMode) -> Unit,
    onSelectEngine: (com.telatraduz.app.data.TranslationEngine) -> Unit,
    onSelectScript: (OcrScript) -> Unit
) {
    var pickingSource by remember { mutableStateOf(false) }
    var pickingTarget by remember { mutableStateOf(false) }
    var pickingEngine by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "power_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isBubbleRunning) 1.09f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TelaTraduz",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Tradução instantânea na tela",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0x1F22C55E),
                border = BorderStroke(1.dp, Color(0x5522C55E))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = BrandColors.Emerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Sem anúncios",
                        color = BrandColors.Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Iconic circular ON/OFF Power Button (like screenshot 7, modernized)
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(182.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        if (isBubbleRunning) BrandColors.ActiveGlowGradient
                        else androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(Color(0x2838BDF8), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(134.dp)
                    .clip(CircleShape)
                    .background(
                        if (isBubbleRunning) BrandColors.SunsetGradient
                        else androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(BrandColors.SurfaceElevated, Color(0xFF232C40))
                        )
                    )
                    .clickable { onToggleBubble() },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(116.dp),
                    shape = CircleShape,
                    color = if (isBubbleRunning) Color(0x24000000) else BrandColors.SurfaceCard,
                    border = BorderStroke(
                        1.5.dp,
                        if (isBubbleRunning) Color(0x88FFFFFF) else BrandColors.StrokeSubtle
                    )
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = "Ligar ou desligar bolha",
                            tint = if (isBubbleRunning) Color.White else BrandColors.TextSecondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isBubbleRunning) "ATIVO" else "ATIVAR",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            color = if (isBubbleRunning) Color.White else BrandColors.TextPrimary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isBubbleRunning) {
                "Bolha ativa! Toque nela em qualquer app • Segure p/ modos"
            } else {
                "Toque para ativar a bolha flutuante sobre jogos, mangás e apps"
            },
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(16.dp))

        // Engine Selector Pill (matching screenshot 7)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { pickingEngine = true },
            shape = RoundedCornerShape(16.dp),
            color = BrandColors.SurfaceCard,
            border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = BrandColors.Amber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MOTOR DE TRADUÇÃO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.TextMuted,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = settings.engine.labelPt,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    )
                }
                Text(
                    text = "LIVRE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.Emerald,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x1F22C55E))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = BrandColors.TextSecondary)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Language Pair with Source Lock
        LanguagePairCard(
            sourceCode = settings.sourceLang,
            targetCode = settings.targetLang,
            sourceLocked = settings.lockSourceLanguage,
            onPickSource = { pickingSource = true },
            onPickTarget = { pickingTarget = true },
            onSwap = onSwapLanguages,
            onToggleLock = onToggleLockSource
        )

        Spacer(Modifier.height(16.dp))

        // Quick Mode Grid
        SectionTitle("MODO DA BOLHA FLUTUANTE")
        Spacer(Modifier.height(8.dp))
        val modeIcons = mapOf(
            TranslationMode.FULL_SCREEN to Icons.Rounded.Fullscreen,
            TranslationMode.REGION to Icons.Rounded.Crop,
            TranslationMode.COMIC to Icons.Rounded.MenuBook,
            TranslationMode.CHAT to Icons.Rounded.Chat
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                listOf(TranslationMode.FULL_SCREEN, TranslationMode.REGION),
                listOf(TranslationMode.COMIC, TranslationMode.CHAT)
            ).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { mode ->
                        val selected = mode == settings.activeMode
                        ModeTile(
                            title = mode.labelPt,
                            subtitle = mode.subtitlePt,
                            icon = modeIcons[mode] ?: Icons.Rounded.Fullscreen,
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // OCR Script Picker (Latin, Japanese Manga, Chinese Manhua, Korean Manhwa)
        SectionTitle("ALFABETO DE RECONHECIMENTO (OCR)")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OcrScript.entries.forEach { script ->
                val selected = script == settings.ocrScript
                Surface(
                    modifier = Modifier.clickable { onSelectScript(script) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) Color(0x26FF6242) else BrandColors.SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (selected) BrandColors.Coral else BrandColors.StrokeSubtle
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                        Text(
                            text = script.labelPt,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (selected) BrandColors.Amber else BrandColors.TextPrimary
                        )
                        Text(
                            text = script.hintPt,
                            fontSize = 10.5.sp,
                            color = BrandColors.TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Permissions Checklist
        SectionTitle("PERMISSÕES NECESSÁRIAS")
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BrandColors.SurfaceCard,
            border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PermissionRow(
                    title = "Sobrepor a outros apps",
                    subtitle = "Necessário para exibir a bolha e as traduções",
                    granted = hasOverlayPermission,
                    onClick = onRequestOverlayPermission
                )
                PermissionRow(
                    title = "Notificações",
                    subtitle = "Mantém o serviço ativo no Android 13+",
                    granted = hasNotificationPermission,
                    onClick = onRequestNotificationPermission
                )
                PermissionRow(
                    title = "Acessibilidade (Opcional • Modo Chat)",
                    subtitle = "Preenche automaticamente mensagens traduzidas",
                    granted = isChatServiceConnected,
                    onClick = onOpenAccessibilitySettings
                )
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    if (pickingSource) {
        LanguagePickerSheet(
            title = "Idioma de origem",
            selectedCode = settings.sourceLang,
            recentCodes = recentCodes,
            downloadedCodes = downloadedCodes,
            onSelect = {
                onPickSource(it)
                pickingSource = false
            },
            onDismiss = { pickingSource = false }
        )
    }
    if (pickingTarget) {
        LanguagePickerSheet(
            title = "Idioma de destino",
            selectedCode = settings.targetLang,
            recentCodes = recentCodes,
            downloadedCodes = downloadedCodes,
            onSelect = {
                onPickTarget(it)
                pickingTarget = false
            },
            onDismiss = { pickingTarget = false }
        )
    }
    if (pickingEngine) {
        EnginePickerSheet(
            selected = settings.engine,
            onSelect = {
                onSelectEngine(it)
                pickingEngine = false
            },
            onDismiss = { pickingEngine = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.0.sp,
        color = BrandColors.TextMuted,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) Color(0x22FF6242) else BrandColors.SurfaceCard,
        border = BorderStroke(
            1.dp,
            if (selected) BrandColors.Coral else BrandColors.StrokeSubtle
        )
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BrandColors.Amber else BrandColors.TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = BrandColors.TextSecondary,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BrandColors.SurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) BrandColors.Emerald else BrandColors.Amber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, fontSize = 11.sp, color = BrandColors.TextSecondary)
        }
        Text(
            text = if (granted) "OK" else "Ativar",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (granted) BrandColors.Emerald else BrandColors.Coral
        )
    }
}

package com.telatraduz.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.data.LanguageInfo
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.data.TranslationEngine
import com.telatraduz.app.ui.theme.BrandColors

@Composable
fun LanguagePairCard(
    sourceCode: String,
    targetCode: String,
    sourceLocked: Boolean,
    onPickSource: () -> Unit,
    onPickTarget: () -> Unit,
    onSwap: () -> Unit,
    onToggleLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = SupportedLanguages.byCode(sourceCode)
    val tgt = SupportedLanguages.byCode(targetCode)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = BrandColors.SurfaceCard,
        border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LanguageChipButton(
                    lang = src,
                    label = "DE",
                    onClick = onPickSource,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSwap,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BrandColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Inverter idiomas",
                        tint = BrandColors.Amber
                    )
                }
                LanguageChipButton(
                    lang = tgt,
                    label = "PARA",
                    onClick = onPickTarget,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sourceLocked) Color(0x1AFFB020) else BrandColors.SurfaceElevated)
                    .clickable { onToggleLock() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (sourceLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (sourceLocked) BrandColors.Amber else BrandColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (sourceLocked) {
                        "Idioma de origem travado — nunca muda sozinho"
                    } else {
                        "Idioma destravado (toque para travar ${src.namePt})"
                    },
                    fontSize = 12.sp,
                    color = if (sourceLocked) BrandColors.Amber else BrandColors.TextSecondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LanguageChipButton(
    lang: LanguageInfo,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(BrandColors.SurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = BrandColors.TextMuted,
            letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = lang.flag, fontSize = 18.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = lang.namePt,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Searchable language picker bottom sheet with Recents section (inspired by screenshot 8,
 * expanded to 100+ languages with offline readiness badges).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    title: String,
    selectedCode: String,
    recentCodes: List<String>,
    downloadedCodes: Set<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val filtered = remember(query) {
        if (query.isBlank()) SupportedLanguages.all
        else SupportedLanguages.all.filter {
            it.namePt.contains(query, ignoreCase = true) ||
                it.nativeName.contains(query, ignoreCase = true) ||
                it.code.contains(query, ignoreCase = true)
        }
    }
    val recents = remember(recentCodes, query) {
        if (query.isNotBlank()) emptyList()
        else recentCodes.map { SupportedLanguages.byCode(it) }.distinctBy { it.code }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BrandColors.SurfaceCard,
        contentColor = BrandColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar entre ${SupportedLanguages.all.size} idiomas…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandColors.Coral,
                    unfocusedBorderColor = BrandColors.StrokeSubtle,
                    focusedContainerColor = BrandColors.SurfaceElevated,
                    unfocusedContainerColor = BrandColors.SurfaceElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (recents.isNotEmpty()) {
                    item {
                        Text(
                            "Recentes",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandColors.Amber,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(recents, key = { "recent_${it.code}" }) { lang ->
                        LanguageRow(
                            lang = lang,
                            isSelected = lang.code == selectedCode,
                            isDownloaded = downloadedCodes.contains(lang.code),
                            onClick = { onSelect(lang.code) }
                        )
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Todos os idiomas (${SupportedLanguages.all.size})",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
                items(filtered, key = { it.code }) { lang ->
                    LanguageRow(
                        lang = lang,
                        isSelected = lang.code == selectedCode,
                        isDownloaded = downloadedCodes.contains(lang.code),
                        onClick = { onSelect(lang.code) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageRow(
    lang: LanguageInfo,
    isSelected: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) Color(0x22FF6242) else BrandColors.SurfaceElevated,
        border = if (isSelected) BorderStroke(1.dp, BrandColors.Coral) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(lang.flag, fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(lang.namePt, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                Text(
                    text = "${lang.nativeName} • ${
                        when {
                            isDownloaded -> "Offline pronto"
                            lang.mlKitSupported -> "Offline disponível"
                            else -> "Online"
                        }
                    }",
                    fontSize = 11.5.sp,
                    color = if (isDownloaded) BrandColors.Emerald else BrandColors.TextSecondary
                )
            }
            if (isSelected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = BrandColors.Coral)
            }
        }
    }
}

/**
 * Engine selector sheet matching screenshot 7 — all engines unlocked, zero Premium paywall.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnginePickerSheet(
    selected: TranslationEngine,
    onSelect: (TranslationEngine) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BrandColors.SurfaceCard,
        contentColor = BrandColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Escolher motor de tradução", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar")
                }
            }
            Text(
                "Todos os motores liberados — sem anúncios e sem assinatura.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandColors.Emerald
            )
            TranslationEngine.entries.forEach { engine ->
                val isSelected = engine == selected
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(engine) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Color(0x22FF6242) else BrandColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) BrandColors.Coral else BrandColors.StrokeSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(engine.labelPt, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (engine.requiresNetwork) Color(0x2638BDF8) else Color(0x2622C55E)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (engine.requiresNetwork) "ONLINE" else "OFFLINE",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (engine.requiresNetwork) BrandColors.Sky else BrandColors.Emerald
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(engine.descPt, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = BrandColors.Coral)
                        }
                    }
                }
            }
        }
    }
}

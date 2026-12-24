package com.telatraduz.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.telatraduz.app.data.HistoryItem
import com.telatraduz.app.data.SupportedLanguages
import com.telatraduz.app.ui.theme.BrandColors

@Composable
fun ModelsHistoryScreen(
    downloadedCodes: Set<String>,
    downloadingCodes: Set<String>,
    history: List<HistoryItem>,
    onDownloadModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Offline Models, 1 = History
    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text("Modelos & Histórico", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))

        // Segmented control
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Offline (${downloadedCodes.size})", "Histórico (${history.size})").forEachIndexed { idx, label ->
                val selected = tab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { tab = idx },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) BrandColors.Coral else BrandColors.SurfaceCard,
                    border = BorderStroke(1.dp, if (selected) BrandColors.Coral else BrandColors.StrokeSubtle)
                ) {
                    Text(
                        text = label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = if (selected) Color(0xFF10131B) else BrandColors.TextPrimary,
                        modifier = Modifier.padding(vertical = 10.dp).padding(horizontal = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(if (tab == 0) "Buscar pacote offline…" else "Buscar traduções salvas…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandColors.Coral,
                unfocusedBorderColor = BrandColors.StrokeSubtle,
                focusedContainerColor = BrandColors.SurfaceElevated,
                unfocusedContainerColor = BrandColors.SurfaceElevated
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        if (tab == 0) {
            val models = remember(query, downloadedCodes) {
                SupportedLanguages.offlineSupported
                    .filter {
                        query.isBlank() || it.namePt.contains(query, ignoreCase = true) ||
                            it.nativeName.contains(query, ignoreCase = true)
                    }
                    .sortedByDescending { downloadedCodes.contains(it.code) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(models, key = { it.code }) { lang ->
                    val isDownloaded = downloadedCodes.contains(lang.code)
                    val isDownloading = downloadingCodes.contains(lang.code)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BrandColors.SurfaceCard,
                        border = BorderStroke(1.dp, if (isDownloaded) Color(0x4422C55E) else BrandColors.StrokeSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang.flag, fontSize = 22.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lang.namePt, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isDownloaded) "Instalado • 100% offline" else "${lang.nativeName} • ~30 MB",
                                    fontSize = 11.5.sp,
                                    color = if (isDownloaded) BrandColors.Emerald else BrandColors.TextSecondary
                                )
                            }
                            when {
                                isDownloading -> CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = BrandColors.Amber
                                )
                                isDownloaded -> IconButton(onClick = { onDeleteModel(lang.code) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remover", tint = Color(0xFFFF6B6B))
                                }
                                else -> IconButton(onClick = { onDownloadModel(lang.code) }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Baixar", tint = BrandColors.Amber)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.clickable { onlyFavorites = !onlyFavorites },
                    shape = RoundedCornerShape(10.dp),
                    color = if (onlyFavorites) Color(0x28FFB020) else BrandColors.SurfaceCard
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (onlyFavorites) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = BrandColors.Amber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Favoritos", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Limpar histórico", color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }
                }
            }

            val itemsList = remember(history, query, onlyFavorites) {
                history.filter {
                    (!onlyFavorites || it.favorite) &&
                        (query.isBlank() || it.sourceText.contains(query, true) || it.translatedText.contains(query, true))
                }
            }

            if (itemsList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Nenhuma tradução encontrada", fontWeight = FontWeight.Bold)
                    Text("Suas traduções ficam salvas apenas neste aparelho.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(itemsList, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = BrandColors.SurfaceCard,
                            border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${item.sourceLang.uppercase()} → ${item.targetLang.uppercase()} • ${item.origin}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.Amber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onToggleFavorite(item.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (item.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Favoritar",
                                            tint = BrandColors.Amber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("TelaTraduz", item.translatedText))
                                            Toast.makeText(context, "Copiado!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copiar", modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteHistory(item.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Apagar", tint = Color(0xFFFF6B6B), modifier = Modifier.size(17.dp))
                                    }
                                }
                                Text(item.sourceText, fontSize = 12.5.sp, color = BrandColors.TextSecondary, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Text(item.translatedText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 3)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }
}

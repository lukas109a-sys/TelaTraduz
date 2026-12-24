package com.telatraduz.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.ui.ImageTranslatorUiState
import com.telatraduz.app.ui.theme.BrandColors

/**
 * Photo & Camera translator screen with REAL in-place text replacement (Inpainting):
 * Erases foreign text from the image pixels, reconstructs the background cleanly
 * (median solid fill for speech bubbles / bilinear gradient blend for photos & games),
 * redraws crisp Portuguese text directly onto the bitmap, and lets you Save or Share the edited PNG.
 */
@Composable
fun ImageCameraScreen(
    state: ImageTranslatorUiState,
    onPickGallery: () -> Unit,
    onOpenCamera: () -> Unit,
    onToggleOriginal: () -> Unit,
    onToggleEraseMode: () -> Unit,
    onSaveImage: () -> Unit,
    onShareImage: () -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var zoom by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Imagem & Câmera", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Apaga o texto em outra língua e escreve em português direto na imagem — pronto para salvar ou compartilhar.",
            style = MaterialTheme.typography.bodyMedium
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenCamera,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandColors.Coral,
                    contentColor = Color(0xFF10131B)
                )
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Câmera", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onPickGallery,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Galeria", color = BrandColors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        }

        if (state.bitmap == null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                shape = RoundedCornerShape(22.dp),
                color = BrandColors.SurfaceCard,
                border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = BrandColors.Amber,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Substituição real na própria imagem", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Escolha um print, página de mangá ou foto: o app apaga o idioma estrangeiro, reconstrói o fundo e grava a versão em português.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Controls row: zoom + mode + original toggle + clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1f, 2f, 3f).forEach { factor ->
                    Surface(
                        modifier = Modifier.clickable { zoom = factor },
                        shape = RoundedCornerShape(10.dp),
                        color = if (zoom == factor) BrandColors.Amber else BrandColors.SurfaceCard
                    ) {
                        Text(
                            text = "${factor.toInt()}x",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (zoom == factor) Color(0xFF10131B) else BrandColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    modifier = Modifier.clickable { onToggleEraseMode() },
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.eraseOriginal) Color(0x2822C55E) else BrandColors.SurfaceCard,
                    border = BorderStroke(1.dp, if (state.eraseOriginal) BrandColors.Emerald else BrandColors.StrokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (state.eraseOriginal) BrandColors.Emerald else BrandColors.TextSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.eraseOriginal) "Apagar" else "Balão",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.eraseOriginal) BrandColors.Emerald else BrandColors.TextPrimary
                        )
                    }
                }
                Surface(
                    modifier = Modifier.clickable { onToggleOriginal() },
                    shape = RoundedCornerShape(10.dp),
                    color = BrandColors.SurfaceCard,
                    border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.showOriginal) "Ver Editada" else "Original",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    modifier = Modifier.clickable { onClear() },
                    shape = RoundedCornerShape(10.dp),
                    color = BrandColors.SurfaceCard
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Limpar",
                        modifier = Modifier.padding(6.dp).size(17.dp),
                        tint = Color(0xFFFF6B6B)
                    )
                }
            }

            // Real edited bitmap preview (or original on toggle)
            val displayBitmap = if (state.showOriginal) state.bitmap else (state.editedBitmap ?: state.bitmap)
            val ratio = (displayBitmap.width.toFloat() / displayBitmap.height.coerceAtLeast(1).toFloat())
                .coerceIn(0.45f, 2.2f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .clickable { onToggleOriginal() }
            ) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = if (state.showOriginal) "Imagem original" else "Imagem editada em português",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = zoom, scaleY = zoom)
                )

                // Small before/after badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC0D1017)
                ) {
                    Text(
                        text = if (state.showOriginal) "ORIGINAL" else if (state.eraseOriginal) "EDITADA • TEXTO SUBSTITUÍDO" else "EDITADA • BALÕES",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.showOriginal) BrandColors.Amber else BrandColors.Emerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (state.isProcessing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xA6000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = BrandColors.Amber)
                            Spacer(Modifier.height(10.dp))
                            Text("Apagando texto e reescrevendo…", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Save & Share real edited PNG actions
            if (state.editedBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSaveImage,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.Emerald,
                            contentColor = Color(0xFF0A1410)
                        )
                    ) {
                        Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salvar na Galeria", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onShareImage,
                        modifier = Modifier.weight(0.85f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrandColors.Coral)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp), tint = BrandColors.Coral)
                        Spacer(Modifier.width(6.dp))
                        Text("Compartilhar", color = BrandColors.Coral, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            if (state.summary.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(state.summary, fontSize = 12.sp, color = BrandColors.Emerald, fontWeight = FontWeight.SemiBold)
                    if (state.placedBlocks.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.clickable {
                                val all = state.placedBlocks.joinToString("\n\n") { it.translatedText }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("TelaTraduz", all))
                                Toast.makeText(context, "Todo o texto copiado!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = BrandColors.SurfaceCard
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copiar texto", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            state.error?.let {
                Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

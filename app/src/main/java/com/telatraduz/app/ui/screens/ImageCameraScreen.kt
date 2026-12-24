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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telatraduz.app.ui.ImageTranslatorUiState
import com.telatraduz.app.ui.theme.BrandColors
import kotlin.math.roundToInt

/**
 * Photo & Camera translator screen inspired by screenshot 5:
 * Supports picking images from gallery or capturing photos with the camera,
 * overlaying anti-overlap translated pills directly over the picture with zoom presets (1x / 2x / 3x).
 */
@Composable
fun ImageCameraScreen(
    state: ImageTranslatorUiState,
    onPickGallery: () -> Unit,
    onOpenCamera: () -> Unit,
    onToggleOriginal: () -> Unit,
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
            "Traduza fotos, páginas de mangá, cardápios ou placas com posicionamento anti-sobreposição.",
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
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = BrandColors.Amber,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Tire uma foto ou escolha uma imagem", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "As traduções aparecem exatamente sobre os balões e textos originais.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Controls bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1f, 2f, 3f).forEach { factor ->
                    Surface(
                        modifier = Modifier.clickable { zoom = factor },
                        shape = RoundedCornerShape(10.dp),
                        color = if (zoom == factor) BrandColors.Amber else BrandColors.SurfaceCard
                    ) {
                        Text(
                            text = "${factor.toInt()}x",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (zoom == factor) Color(0xFF10131B) else BrandColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    modifier = Modifier.clickable { onToggleOriginal() },
                    shape = RoundedCornerShape(10.dp),
                    color = BrandColors.SurfaceCard,
                    border = BorderStroke(1.dp, BrandColors.StrokeSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.showOriginal) "Traduzido" else "Original",
                            fontSize = 12.sp,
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
                        modifier = Modifier.padding(6.dp).size(18.dp),
                        tint = Color(0xFFFF6B6B)
                    )
                }
            }

            val bmp = state.bitmap
            val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .graphicsLayer(scaleX = zoom, scaleY = zoom)
            ) {
                val cw = constraints.maxWidth.toFloat()
                val ch = constraints.maxHeight.toFloat()
                val scaleX = cw / bmp.width.toFloat()
                val scaleY = ch / bmp.height.toFloat()

                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Imagem traduzida",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                if (!state.showOriginal) {
                    state.placedBlocks.forEach { block ->
                        val left = (block.displayBox.left * scaleX).roundToInt()
                        val top = (block.displayBox.top * scaleY).roundToInt()
                        val w = (block.displayBox.width * scaleX).coerceAtLeast(24f)
                        val h = (block.displayBox.height * scaleY).coerceAtLeast(18f)
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(left, top) }
                                .size(width = (w / context.resources.displayMetrics.density).dp, height = (h / context.resources.displayMetrics.density).dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(block.backgroundColor))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("TelaTraduz", block.translatedText))
                                    Toast.makeText(context, "Trecho copiado!", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = block.translatedText,
                                color = Color(block.textColor),
                                fontSize = (block.fontSizePx * scaleY / context.resources.displayMetrics.density).coerceIn(8f, 18f).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }

                if (state.isProcessing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = BrandColors.Amber)
                            Spacer(Modifier.height(10.dp))
                            Text("Reconhecendo e traduzindo…", fontWeight = FontWeight.Bold)
                        }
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
                                Text("Copiar tudo", fontSize = 12.sp)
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

package com.telatraduz.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BrandColors {
    val BgDark = Color(0xFF0C0F16)
    val SurfaceCard = Color(0xFF151A25)
    val SurfaceElevated = Color(0xFF1D2433)
    val StrokeSubtle = Color(0xFF283145)

    val Amber = Color(0xFFFFB020)
    val Coral = Color(0xFFFF6242)
    val Magenta = Color(0xFFE11D74)
    val Emerald = Color(0xFF22C55E)
    val Sky = Color(0xFF38BDF8)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9AA5B8)
    val TextMuted = Color(0xFF6B768B)

    val SunsetGradient = Brush.linearGradient(
        colors = listOf(Amber, Coral, Magenta)
    )
    val ActiveGlowGradient = Brush.radialGradient(
        colors = listOf(Color(0x66FF6242), Color(0x22FFB020), Color.Transparent)
    )
}

private val DarkScheme = darkColorScheme(
    primary = BrandColors.Coral,
    onPrimary = Color(0xFF10131B),
    secondary = BrandColors.Amber,
    onSecondary = Color(0xFF10131B),
    tertiary = BrandColors.Sky,
    background = BrandColors.BgDark,
    onBackground = BrandColors.TextPrimary,
    surface = BrandColors.SurfaceCard,
    onSurface = BrandColors.TextPrimary,
    surfaceVariant = BrandColors.SurfaceElevated,
    onSurfaceVariant = BrandColors.TextSecondary,
    outline = BrandColors.StrokeSubtle
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BrandColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = BrandColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal, color = BrandColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.TextSecondary)
)

@Composable
fun TelaTraduzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = AppTypography,
        content = content
    )
}

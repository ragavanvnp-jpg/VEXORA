package com.vexora.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** VEXORA brand palette: Premium Electric Blue, Metallic Silver, Chrome, Orange, Gold. */
object VexoraColors {
    val Navy = Color(0xFF04142E)
    val NavyDeep = Color(0xFF020D20)
    val ElectricBlue = Color(0xFF0066FF)
    val SkyBlue = Color(0xFF00A3FF)
    val Cyan = Color(0xFF00D4FF)
    val Silver = Color(0xFFC7D2E0)
    val Chrome = Color(0xFFE8EEF6)
    val Orange = Color(0xFFFF7A00)
    val Gold = Color(0xFFD4AF37)
    val Background = Color(0xFFF3F6FC)
    val Ink = Color(0xFF0B1B33)
    val Muted = Color(0xFF5B6B82)

    val PrimaryGradient = Brush.horizontalGradient(listOf(ElectricBlue, SkyBlue, Cyan))
    val HeroGradient = Brush.verticalGradient(listOf(NavyDeep, Navy, Color(0xFF06306E)))
    val AccentGradient = Brush.horizontalGradient(listOf(Orange, Gold))
    val ChromeGradient = Brush.horizontalGradient(
        listOf(Color.White, Silver, Color(0xFF8FA3BC), Chrome)
    )
}

private val LightScheme = lightColorScheme(
    primary = VexoraColors.ElectricBlue,
    onPrimary = Color.White,
    secondary = VexoraColors.Orange,
    onSecondary = Color.White,
    tertiary = VexoraColors.Gold,
    background = VexoraColors.Background,
    onBackground = VexoraColors.Ink,
    surface = Color.White,
    onSurface = VexoraColors.Ink,
    surfaceVariant = Color(0xFFE7EEF8),
    onSurfaceVariant = VexoraColors.Muted,
    outline = Color(0xFFC4D2E4)
)

private val VexoraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 1.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 26.sp, lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, letterSpacing = 0.4.sp
    )
)

@Composable
fun VexoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightScheme, typography = VexoraTypography, content = content)
}

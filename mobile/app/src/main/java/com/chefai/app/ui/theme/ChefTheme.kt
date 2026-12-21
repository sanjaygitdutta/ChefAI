package com.chefai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ChefPalette {
    val EspressoBg = Color(0xFF0C0805)
    val RoastSurface = Color(0xFF16100A)
    val WarmCard = Color(0xFF231810)
    val WarmCardElevated = Color(0xFF2F2015)
    val WarmCardGlass = Color(0xCC231810)
    val WarmBorder = Color(0xFF4D3420)
    val SubtleBorder = Color(0xFF332316)

    val Gold = Color(0xFFE2A445)
    val GoldLight = Color(0xFFF6CB7B)
    val GoldDeep = Color(0xFFB57824)
    val Amber = Color(0xFFEE7D3B)
    val SageGreen = Color(0xFF6BC07C)
    val FieryRed = Color(0xFFE0524B)
    val Cream = Color(0xFFFAF0DF)
    val MutedSand = Color(0xFFAD967C)
    val SoftSand = Color(0xFF7D6954)

    val GoldGradient = Brush.linearGradient(
        colors = listOf(GoldLight, Gold, Amber)
    )

    val HeroCardGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF3A2311), Color(0xFF21140A), Color(0xFF160E07))
    )

    val BackgroundGlow = Brush.verticalGradient(
        colors = listOf(Color(0xFF1E130A), EspressoBg, EspressoBg)
    )
}

private val ChefDarkScheme = darkColorScheme(
    primary = ChefPalette.Gold,
    onPrimary = ChefPalette.EspressoBg,
    primaryContainer = Color(0xFF473011),
    onPrimaryContainer = ChefPalette.GoldLight,
    secondary = ChefPalette.Amber,
    onSecondary = ChefPalette.EspressoBg,
    secondaryContainer = Color(0xFF4B2810),
    onSecondaryContainer = ChefPalette.Cream,
    tertiary = ChefPalette.SageGreen,
    onTertiary = ChefPalette.EspressoBg,
    background = ChefPalette.EspressoBg,
    onBackground = ChefPalette.Cream,
    surface = ChefPalette.RoastSurface,
    onSurface = ChefPalette.Cream,
    surfaceVariant = ChefPalette.WarmCard,
    onSurfaceVariant = ChefPalette.MutedSand,
    outline = ChefPalette.WarmBorder,
    error = ChefPalette.FieryRed,
    onError = Color.White
)

private val ChefTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun ChefAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChefDarkScheme,
        typography = ChefTypography,
        content = content
    )
}

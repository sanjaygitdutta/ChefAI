package com.chefai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ChefPalette {
    val EspressoBg = Color(0xFF0F0A05)
    val RoastSurface = Color(0xFF1B1209)
    val WarmCard = Color(0xFF281B0E)
    val WarmCardElevated = Color(0xFF342312)
    val WarmBorder = Color(0xFF5A3D1E)
    val Gold = Color(0xFFD4973A)
    val GoldLight = Color(0xFFF0BB6A)
    val Amber = Color(0xFFE8803A)
    val SageGreen = Color(0xFF6AAC6A)
    val FieryRed = Color(0xFFD64C45)
    val Cream = Color(0xFFF5E8D0)
    val MutedSand = Color(0xFFA38B70)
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
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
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
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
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

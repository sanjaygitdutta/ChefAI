package com.chefai.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.EggAlt
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.R
import com.chefai.app.ui.theme.ChefPalette

data class CuisineVisual(
    @DrawableRes val drawableRes: Int,
    val gradientStart: Color,
    val gradientEnd: Color,
    val accent: Color,
    val icon: ImageVector
)

object CuisineVisuals {
    fun forCuisine(cuisine: String): CuisineVisual {
        val lower = cuisine.lowercase()
        return when {
            lower.contains("indian") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_indian,
                gradientStart = Color(0xFF6B3210),
                gradientEnd = Color(0xFF2B1408),
                accent = Color(0xFFF5A642),
                icon = Icons.Rounded.LocalFireDepartment
            )
            lower.contains("italian") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_italian,
                gradientStart = Color(0xFF5D2119),
                gradientEnd = Color(0xFF23110D),
                accent = Color(0xFF7FD18B),
                icon = Icons.Rounded.LocalPizza
            )
            lower.contains("asian") || lower.contains("thai") || lower.contains("chinese") || lower.contains("japanese") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_asian,
                gradientStart = Color(0xFF4F222A),
                gradientEnd = Color(0xFF1F1014),
                accent = Color(0xFFF29C50),
                icon = Icons.Rounded.RamenDining
            )
            lower.contains("mediterranean") || lower.contains("greek") || lower.contains("middle") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_mediterranean,
                gradientStart = Color(0xFF1D4438),
                gradientEnd = Color(0xFF0E211B),
                accent = Color(0xFFE7C466),
                icon = Icons.Rounded.SetMeal
            )
            lower.contains("breakfast") || lower.contains("brunch") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_breakfast,
                gradientStart = Color(0xFF5D3A16),
                gradientEnd = Color(0xFF24160A),
                accent = Color(0xFFFAD07A),
                icon = Icons.Rounded.EggAlt
            )
            lower.contains("mexican") || lower.contains("tex") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_mexican,
                gradientStart = Color(0xFF5C2612),
                gradientEnd = Color(0xFF211209),
                accent = Color(0xFF91D46C),
                icon = Icons.Rounded.LunchDining
            )
            lower.contains("cafe") || lower.contains("sandwich") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_cafe,
                gradientStart = Color(0xFF433022),
                gradientEnd = Color(0xFF1C130C),
                accent = Color(0xFFE6B574),
                icon = Icons.Rounded.LocalCafe
            )
            lower.contains("dessert") || lower.contains("sweet") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_dessert,
                gradientStart = Color(0xFF4B2138),
                gradientEnd = Color(0xFF1E0E17),
                accent = Color(0xFFF2B399),
                icon = Icons.Rounded.BakeryDining
            )
            lower.contains("french") || lower.contains("european") -> CuisineVisual(
                drawableRes = R.drawable.cuisine_french,
                gradientStart = Color(0xFF2F3452),
                gradientEnd = Color(0xFF141624),
                accent = Color(0xFFF2C97D),
                icon = Icons.Rounded.SoupKitchen
            )
            else -> CuisineVisual(
                drawableRes = R.drawable.cuisine_comfort,
                gradientStart = Color(0xFF4B3014),
                gradientEnd = Color(0xFF1C1208),
                accent = ChefPalette.GoldLight,
                icon = Icons.Rounded.Restaurant
            )
        }
    }
}

/**
 * Full-bleed dark-editorial culinary hero photograph for the Welcome screen,
 * seamlessly fading into the warm obsidian app canvas with a floating Chef Aika crest badge.
 */
@Composable
fun WelcomeHeroPhotoBanner(
    modifier: Modifier = Modifier,
    height: Dp = 250.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(ChefPalette.WarmCard)
    ) {
        val heroBitmap = rememberLifecycleFoodBitmap(resId = R.drawable.hero_welcome, maxWidthPx = 960)
        if (heroBitmap != null) {
            Image(
                bitmap = heroBitmap,
                contentDescription = "Chef Aika gourmet culinary spread",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle top vignette + smooth bottom fade into ChefPalette.EspressoBg
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.45f),
                        0.32f to Color.Transparent,
                        0.68f to ChefPalette.EspressoBg.copy(alpha = 0.62f),
                        1.0f to ChefPalette.EspressoBg
                    )
                )
        )

        // Floating glass-gold brand crest anchored cleanly at bottom center
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(50))
                .background(ChefPalette.EspressoBg.copy(alpha = 0.86f))
                .border(1.dp, ChefPalette.Gold.copy(alpha = 0.65f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Restaurant,
                contentDescription = null,
                tint = ChefPalette.GoldLight,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "CHEF AIKA",
                color = ChefPalette.GoldLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp
            )
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ChefPalette.Amber,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Animated culinary emblem for Chef Aika branding.
 */
@Composable
fun ChefHeroCrest(
    modifier: Modifier = Modifier,
    size: Dp = 144.dp,
    accentColor: Color = ChefPalette.Gold
) {
    val transition = rememberInfiniteTransition(label = "crestGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.34f),
                        accentColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * pulse
                ),
                radius = radius * pulse,
                center = center
            )

            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = radius * 0.78f,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(size * 0.62f)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF3E2611), Color(0xFF1D1108))
                    )
                )
                .border(1.5.dp, accentColor.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Restaurant,
                contentDescription = "Chef Aika Emblem",
                tint = ChefPalette.GoldLight,
                modifier = Modifier.size(size * 0.28f)
            )
        }
    }
}

/**
 * Real offline studio food photography banner used across Home, Recipes, Dish AI & Recipe Detail cards,
 * with a calibrated cinematic scrim so badges and cuisine tags always stay crisp and readable.
 */
@Composable
fun CuisineArtHeader(
    cuisine: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeColor: Color = ChefPalette.SageGreen,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val visual = CuisineVisuals.forCuisine(cuisine)

    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(visual.gradientStart, visual.gradientEnd))
        )
    ) {
        val cuisineBitmap = rememberLifecycleFoodBitmap(resId = visual.drawableRes, maxWidthPx = 640)
        if (cuisineBitmap != null) {
            Image(
                bitmap = cuisineBitmap,
                contentDescription = "$cuisine cuisine dish",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Calibrated cinematic scrim keeping the food centerpiece bright while ensuring badge legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
                        0.42f to Color.Black.copy(alpha = 0.08f),
                        0.72f to Color.Black.copy(alpha = 0.24f),
                        1.0f to Color.Black.copy(alpha = 0.72f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.66f))
                        .border(1.dp, badgeColor.copy(alpha = 0.75f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(Modifier.size(1.dp))
            }

            trailingContent?.invoke()
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = cuisine.uppercase(),
                color = ChefPalette.Cream,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

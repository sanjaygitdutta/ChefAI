package com.chefai.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.ui.theme.ChefPalette

data class CuisineVisual(
    val gradientStart: Color,
    val gradientEnd: Color,
    val accent: Color,
    val icon: ImageVector
)

object CuisineVisuals {
    fun forCuisine(cuisine: String): CuisineVisual {
        return when (cuisine.lowercase()) {
            "indian", "indian-inspired" -> CuisineVisual(
                gradientStart = Color(0xFF6B3210),
                gradientEnd = Color(0xFF2B1408),
                accent = Color(0xFFF5A642),
                icon = Icons.Rounded.LocalFireDepartment
            )
            "italian", "italian-inspired" -> CuisineVisual(
                gradientStart = Color(0xFF5D2119),
                gradientEnd = Color(0xFF23110D),
                accent = Color(0xFF7FD18B),
                icon = Icons.Rounded.LocalPizza
            )
            "asian", "asian fusion" -> CuisineVisual(
                gradientStart = Color(0xFF4F222A),
                gradientEnd = Color(0xFF1F1014),
                accent = Color(0xFFF29C50),
                icon = Icons.Rounded.RamenDining
            )
            "mediterranean" -> CuisineVisual(
                gradientStart = Color(0xFF1D4438),
                gradientEnd = Color(0xFF0E211B),
                accent = Color(0xFFE7C466),
                icon = Icons.Rounded.SetMeal
            )
            "breakfast" -> CuisineVisual(
                gradientStart = Color(0xFF5D3A16),
                gradientEnd = Color(0xFF24160A),
                accent = Color(0xFFFAD07A),
                icon = Icons.Rounded.EggAlt
            )
            "mexican" -> CuisineVisual(
                gradientStart = Color(0xFF5C2612),
                gradientEnd = Color(0xFF211209),
                accent = Color(0xFF91D46C),
                icon = Icons.Rounded.LunchDining
            )
            "cafe" -> CuisineVisual(
                gradientStart = Color(0xFF433022),
                gradientEnd = Color(0xFF1C130C),
                accent = Color(0xFFE6B574),
                icon = Icons.Rounded.LocalCafe
            )
            "dessert" -> CuisineVisual(
                gradientStart = Color(0xFF4B2138),
                gradientEnd = Color(0xFF1E0E17),
                accent = Color(0xFFF2B399),
                icon = Icons.Rounded.BakeryDining
            )
            "french" -> CuisineVisual(
                gradientStart = Color(0xFF2F3452),
                gradientEnd = Color(0xFF141624),
                accent = Color(0xFFF2C97D),
                icon = Icons.Rounded.SoupKitchen
            )
            else -> CuisineVisual(
                gradientStart = Color(0xFF4B3014),
                gradientEnd = Color(0xFF1C1208),
                accent = ChefPalette.GoldLight,
                icon = Icons.Rounded.Restaurant
            )
        }
    }
}

/**
 * Animated culinary emblem for the Welcome hero and Chef Aika branding.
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

            drawCircle(
                color = accentColor.copy(alpha = 0.16f),
                radius = radius * 0.94f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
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
                contentDescription = "Chef AI Emblem",
                tint = ChefPalette.GoldLight,
                modifier = Modifier.size(size * 0.28f)
            )
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ChefPalette.Amber,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .size(18.dp)
            )
        }
    }
}

/**
 * Custom decorative artwork banner used on Dashboard & Recipe cards so every dish looks appetizing and distinct.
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
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(visual.gradientStart, visual.gradientEnd)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = visual.accent.copy(alpha = 0.14f),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.88f, size.height * 0.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.maxDimension * 0.30f,
                center = Offset(size.width * 0.12f, size.height * 0.95f)
            )
        }

        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = visual.accent.copy(alpha = 0.28f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(56.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.sp,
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
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.38f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = cuisine.uppercase(),
                color = ChefPalette.Cream.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

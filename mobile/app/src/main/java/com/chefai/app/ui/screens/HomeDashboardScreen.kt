package com.chefai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.MealLogEntity
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.DailyNutritionSummary
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.MatchedRecipe
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.ui.components.CuisineArtHeader
import com.chefai.app.ui.theme.ChefPalette
import java.time.LocalDate
import java.time.LocalTime

private val DAILY_CHEF_TIPS = listOf(
    "Salt mushrooms only after they turn golden — early salt draws out moisture and steams them.",
    "Always reserve half a cup of starchy pasta water; a splash makes any sauce glossy and restaurant-rich.",
    "Pat chicken, tofu, or potatoes completely dry before searing for maximum crunch.",
    "Finish soups, lentils, and roasted veggies with a tiny squeeze of lemon right before plating to brighten every flavor.",
    "Crack eggs into a separate cup first so shells never sneak into your hot pan."
)

@Composable
fun HomeDashboardScreen(
    preferences: UserPreferences,
    pantryItems: List<PantryItemEntity>,
    matchedRecipes: List<MatchedRecipe>,
    cookbookRecipes: List<RecipeDetail>,
    todayNutrition: DailyNutritionSummary = DailyNutritionSummary(),
    todayMealLogs: List<MealLogEntity> = emptyList(),
    onOpenScanner: () -> Unit,
    onOpenDishScanner: () -> Unit = onOpenScanner,
    onOpenFridge: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCookbook: () -> Unit,
    onOpenAllRecipes: () -> Unit,
    onQuickFilterUnder20: () -> Unit,
    onQuickFilterDietary: (String) -> Unit,
    onStockStarterFridge: () -> Unit,
    onGenerateCustomRecipe: () -> Unit,
    onRecipeClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteMealLog: (Long) -> Unit = {}
) {
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }
    val tipOfTheDay = remember {
        DAILY_CHEF_TIPS[(LocalDate.now().dayOfYear) % DAILY_CHEF_TIPS.size]
    }

    val expiringSoonItems = remember(pantryItems, todayEpoch) {
        pantryItems.filter { item ->
            val exp = item.expiryEpochDay
            exp != null && (exp - todayEpoch) <= 3L
        }
    }
    val readyToCookCount = remember(matchedRecipes) {
        matchedRecipes.count { it.matchPercent >= 70 }
    }
    val featuredMatches = remember(matchedRecipes) {
        matchedRecipes.take(8)
    }
    val topExpiringMatch = remember(matchedRecipes) {
        matchedRecipes.firstOrNull { it.usesExpiringItems.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.BackgroundGlow),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Editorial Greeting Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp, top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ChefPalette.SageGreen)
                        )
                        Text(
                            text = "${preferences.persona.label.uppercase()} • OFFLINE",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = ChefPalette.Gold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$greeting, Chef",
                        style = MaterialTheme.typography.displaySmall,
                        color = ChefPalette.Cream
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ChefPalette.WarmCard)
                        .border(1.dp, ChefPalette.SubtleBorder, CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Kitchen Settings",
                        tint = ChefPalette.GoldLight
                    )
                }
            }
        }

        // 2. Hero Command Center Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, ChefPalette.Gold.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ChefPalette.HeroCardGradient)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pantryItems.isEmpty()) "What's in your fridge?" else "Your Kitchen Is Ready",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ChefPalette.GoldLight
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (pantryItems.isEmpty())
                                    "Scan grocery labels, fresh produce, or stock 6 everyday staples for instant matches."
                                else
                                    "You can make $readyToCookCount high-match dish${if (readyToCookCount == 1) "" else "es"} right now.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChefPalette.MutedSand
                            )
                        }
                    }

                    // 3 Compact Kitchen Metrics
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .border(1.dp, ChefPalette.SubtleBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        DashboardMetric(
                            value = "${pantryItems.size}",
                            label = "In Fridge",
                            accent = ChefPalette.GoldLight,
                            onClick = onOpenFridge
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(30.dp)
                                .background(ChefPalette.SubtleBorder)
                        )
                        DashboardMetric(
                            value = "$readyToCookCount",
                            label = "Ready Now",
                            accent = ChefPalette.SageGreen,
                            onClick = onOpenAllRecipes
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(30.dp)
                                .background(ChefPalette.SubtleBorder)
                        )
                        DashboardMetric(
                            value = "${cookbookRecipes.size}",
                            label = "Cookbook",
                            accent = ChefPalette.Amber,
                            onClick = onOpenCookbook
                        )
                    }

                    // Dual CTA Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ChefPalette.GoldGradient)
                                .clickable(onClick = onOpenScanner),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = ChefPalette.EspressoBg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Scan Groceries",
                                    color = ChefPalette.EspressoBg,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ChefPalette.WarmCardElevated)
                                .border(1.dp, ChefPalette.Gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .clickable {
                                    if (pantryItems.isEmpty()) onStockStarterFridge() else onGenerateCustomRecipe()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (pantryItems.isEmpty()) Icons.Rounded.Kitchen else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ChefPalette.GoldLight,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    if (pantryItems.isEmpty()) "Try 6 Staples" else "Craft Dish",
                                    color = ChefPalette.GoldLight,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2B. Today's Nutrition Progress & Identify Finished Dish Card
        item {
            var showLoggedMeals by remember { mutableStateOf(false) }
            val calProgress = (todayNutrition.calories.toFloat() / preferences.dailyCalorieGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val protProgress = (todayNutrition.proteinGrams.toFloat() / preferences.dailyProteinGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Today's Nutrition", style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight)
                            Text(
                                if (todayNutrition.mealsCount == 0)
                                    "Log meals or snap a dish to track macros"
                                else
                                    "${todayNutrition.mealsCount} meal(s) • ${todayNutrition.carbsGrams}g C • ${todayNutrition.fatGrams}g F",
                                fontSize = 11.5.sp,
                                color = ChefPalette.MutedSand
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(ChefPalette.Amber.copy(alpha = 0.18f))
                                .border(1.dp, ChefPalette.Amber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenDishScanner)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = ChefPalette.GoldLight, modifier = Modifier.size(14.dp))
                                Text("Identify Dish", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = ChefPalette.GoldLight)
                            }
                        }
                    }

                    // Calories & Protein Progress Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Calories", fontSize = 11.sp, color = ChefPalette.MutedSand)
                                Text(
                                    "${todayNutrition.calories}/${preferences.dailyCalorieGoal}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ChefPalette.GoldLight
                                )
                            }
                            LinearProgressIndicator(
                                progress = { calProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = ChefPalette.Gold,
                                trackColor = ChefPalette.RoastSurface
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Protein", fontSize = 11.sp, color = ChefPalette.MutedSand)
                                Text(
                                    "${todayNutrition.proteinGrams}g/${preferences.dailyProteinGoal}g",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ChefPalette.SageGreen
                                )
                            }
                            LinearProgressIndicator(
                                progress = { protProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = ChefPalette.SageGreen,
                                trackColor = ChefPalette.RoastSurface
                            )
                        }
                    }

                    if (todayMealLogs.isNotEmpty()) {
                        Text(
                            text = if (showLoggedMeals) "Hide logged meals ▲" else "Show ${todayMealLogs.size} logged meal(s) ▼",
                            fontSize = 11.5.sp,
                            color = ChefPalette.Gold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { showLoggedMeals = !showLoggedMeals }
                        )
                        if (showLoggedMeals) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                todayMealLogs.forEach { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ChefPalette.RoastSurface)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.recipeName, fontSize = 12.5.sp, color = ChefPalette.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${entry.calories} kcal • ${entry.proteinGrams}g P", fontSize = 11.sp, color = ChefPalette.MutedSand)
                                        }
                                        IconButton(
                                            onClick = { onDeleteMealLog(entry.id) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove meal", tint = ChefPalette.MutedSand, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Zero-Waste Expiring Soon Alert (dynamic)
        if (expiringSoonItems.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            if (topExpiringMatch != null) onRecipeClick(topExpiringMatch.recipe.id) else onOpenFridge()
                        },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.FieryRed.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, ChefPalette.FieryRed.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ChefPalette.FieryRed.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ChefPalette.FieryRed, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Zero-Waste Alert: Use Soon",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChefPalette.Cream
                            )
                            Text(
                                text = expiringSoonItems.take(3).joinToString(", ") { it.name } +
                                    (topExpiringMatch?.let { " → Try ${it.recipe.name}" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChefPalette.GoldLight,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Cook expiring",
                            tint = ChefPalette.GoldLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 4. Featured Horizontal Recipe Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (pantryItems.isEmpty()) "Popular Offline Recipes" else "Best Matches For You",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ChefPalette.Cream
                        )
                        Text(
                            text = if (pantryItems.isEmpty()) "Hand-crafted 400+ global dishes" else "Ranked by your fridge & preferences",
                            fontSize = 12.sp,
                            color = ChefPalette.MutedSand
                        )
                    }
                    TextButton(onClick = onOpenAllRecipes) {
                        Text("See all", color = ChefPalette.Gold, fontWeight = FontWeight.SemiBold)
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(featuredMatches, key = { it.recipe.id }) { match ->
                        FeaturedRecipeCarouselCard(
                            match = match,
                            showMatchPercent = pantryItems.isNotEmpty(),
                            onClick = { onRecipeClick(match.recipe.id) },
                            onToggleFavorite = { onToggleFavorite(match.recipe.id) }
                        )
                    }
                }
            }
        }

        // 5. Quick Cravings 2x2 Grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Quick Cravings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChefPalette.Cream,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CravingTile(
                        title = "Under 20m",
                        subtitle = "Fast weeknight meals",
                        icon = Icons.Rounded.Bolt,
                        gradient = listOf(Color(0xFF472C12), Color(0xFF22150A)),
                        accent = ChefPalette.GoldLight,
                        modifier = Modifier.weight(1f),
                        onClick = onQuickFilterUnder20
                    )
                    CravingTile(
                        title = "High Protein",
                        subtitle = "Fitness-friendly fuel",
                        icon = Icons.Rounded.FitnessCenter,
                        gradient = listOf(Color(0xFF1A3A2C), Color(0xFF102019)),
                        accent = ChefPalette.SageGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onQuickFilterDietary(DietaryTag.HIGH_PROTEIN.id) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CravingTile(
                        title = "Plant-Based",
                        subtitle = "Fresh vegetarian picks",
                        icon = Icons.Rounded.Eco,
                        gradient = listOf(Color(0xFF2D3C19), Color(0xFF161E0D)),
                        accent = Color(0xFFA7DC73),
                        modifier = Modifier.weight(1f),
                        onClick = { onQuickFilterDietary(DietaryTag.VEGETARIAN.id) }
                    )
                    CravingTile(
                        title = "My Cookbook",
                        subtitle = "${cookbookRecipes.size} saved & custom",
                        icon = Icons.Rounded.Book,
                        gradient = listOf(Color(0xFF442228), Color(0xFF201014)),
                        accent = ChefPalette.Amber,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCookbook
                    )
                }
            }
        }

        // 6. Daily Tip Card from Chef Aika
        item {
            val isFiery = preferences.persona == ChefPersona.RAMSAY_PLAYFUL
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(
                    1.dp,
                    if (isFiery) ChefPalette.FieryRed.copy(alpha = 0.45f) else ChefPalette.SubtleBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background((if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFiery) Icons.Rounded.LocalFireDepartment else Icons.Rounded.TipsAndUpdates,
                            contentDescription = null,
                            tint = if (isFiery) ChefPalette.FieryRed else ChefPalette.GoldLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chef Aika's Kitchen Secret",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChefPalette.GoldLight
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tipOfTheDay,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChefPalette.Cream
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMetric(
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 2.dp)
    ) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = ChefPalette.MutedSand
        )
    }
}

@Composable
private fun FeaturedRecipeCarouselCard(
    match: MatchedRecipe,
    showMatchPercent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val recipe = match.recipe
    val badgeText = when {
        match.usesExpiringItems.isNotEmpty() -> "USE SOON"
        showMatchPercent -> "${match.matchPercent}% MATCH"
        else -> "${recipe.totalMinutes} MIN"
    }
    val badgeColor = when {
        match.usesExpiringItems.isNotEmpty() -> ChefPalette.FieryRed
        showMatchPercent && match.matchPercent >= 75 -> ChefPalette.SageGreen
        else -> ChefPalette.GoldLight
    }

    Card(
        modifier = Modifier
            .width(244.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
        border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
    ) {
        Column {
            CuisineArtHeader(
                cuisine = recipe.cuisine,
                badgeText = badgeText,
                badgeColor = badgeColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (recipe.isFavorite) ChefPalette.FieryRed else ChefPalette.Cream,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = ChefPalette.Cream,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = ChefPalette.Gold
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("${recipe.totalMinutes}m", fontSize = 12.sp, color = ChefPalette.MutedSand)
                        }
                        Text("${recipe.caloriesPerServing} kcal", fontSize = 12.sp, color = ChefPalette.MutedSand)
                    }

                    Text(
                        text = "${recipe.proteinGrams}g P",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChefPalette.SageGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun CravingTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(96.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradient))
                .padding(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent.copy(alpha = 0.2f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(44.dp)
            )
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = ChefPalette.Cream)
                Text(subtitle, fontSize = 11.5.sp, color = ChefPalette.MutedSand, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

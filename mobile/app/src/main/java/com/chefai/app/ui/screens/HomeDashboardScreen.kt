package com.chefai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import com.chefai.app.data.model.StockStatus
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.domain.engine.DailyDietaryPlan
import com.chefai.app.domain.engine.GroceryPulse
import com.chefai.app.ui.components.CuisineArtHeader
import com.chefai.app.ui.components.GroceryCheckInDialog
import com.chefai.app.ui.theme.ChefPalette
import java.time.LocalDate
import java.time.LocalTime

private val DAILY_CHEF_TIPS = listOf(
    "Salt mushrooms only after they turn golden — early salt draws out moisture and steams them.",
    "Always reserve half a cup of starchy pasta water; a splash makes any sauce glossy and restaurant-rich.",
    "Pat paneer, tofu, chicken, or potatoes dry before searing for maximum golden crust.",
    "Finish lentils, soups, and roasted veggies with a squeeze of lemon right before serving to brighten flavors.",
    "Toast whole spices in warm oil for 20 seconds until fragrant — never rush the aromatics."
)

private data class HeroRecipeCardModel(
    val match: MatchedRecipe,
    val customBadge: String? = null,
    val customBadgeColor: Color? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    preferences: UserPreferences,
    pantryItems: List<PantryItemEntity>,
    matchedRecipes: List<MatchedRecipe>,
    cookbookRecipes: List<RecipeDetail>,
    todayNutrition: DailyNutritionSummary = DailyNutritionSummary(),
    todayMealLogs: List<MealLogEntity> = emptyList(),
    groceryPulse: GroceryPulse = GroceryPulse(),
    dailyDietaryPlan: DailyDietaryPlan = DailyDietaryPlan(),
    onOpenScanner: () -> Unit,
    onOpenDishScanner: () -> Unit = onOpenScanner,
    onOpenFridge: () -> Unit,
    onOpenShopping: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenCookbook: () -> Unit,
    onOpenAllRecipes: () -> Unit,
    onQuickFilterUnder20: () -> Unit,
    onQuickFilterDietary: (String) -> Unit,
    onStockStarterFridge: () -> Unit,
    onGenerateCustomRecipe: () -> Unit,
    onRecipeClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteMealLog: (Long) -> Unit = {},
    onAddBuyNextToShopping: (String) -> Unit = {},
    onAddAllLowToShopping: () -> Unit = {},
    onSubmitDailyCheckIn: (Map<PantryItemEntity, StockStatus>, Boolean) -> Unit = { _, _ -> },
    onDismissDailyCheckIn: () -> Unit = {}
) {
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    var showCheckInDialog by remember { mutableStateOf(false) }
    var showLoggedMeals by remember { mutableStateOf(false) }

    val needsDailyCheckIn = pantryItems.isNotEmpty() && preferences.lastGroceryCheckEpochDay < todayEpoch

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

    val readyToCookCount = remember(matchedRecipes) {
        matchedRecipes.count { it.matchPercent >= 70 }
    }
    val topExpiringMatch = remember(matchedRecipes) {
        matchedRecipes.firstOrNull { it.usesExpiringItems.isNotEmpty() }
    }

    // Build unified photo carousel: Daily Main Pick + Daily Light Pick + Top Fridge Matches (deduplicated)
    val heroCards = remember(dailyDietaryPlan, matchedRecipes) {
        val seen = linkedSetOf<String>()
        val list = mutableListOf<HeroRecipeCardModel>()
        dailyDietaryPlan.mainMealPick?.let { pick ->
            if (seen.add(pick.recipe.id)) {
                list += HeroRecipeCardModel(
                    match = pick,
                    customBadge = if (pick.usesExpiringItems.isNotEmpty()) "USE SOON" else "TODAY'S PICK",
                    customBadgeColor = if (pick.usesExpiringItems.isNotEmpty()) ChefPalette.FieryRed else ChefPalette.GoldLight
                )
            }
        }
        dailyDietaryPlan.morningOrLightPick?.let { pick ->
            if (seen.add(pick.recipe.id)) {
                list += HeroRecipeCardModel(
                    match = pick,
                    customBadge = "LIGHT PICK",
                    customBadgeColor = ChefPalette.SageGreen
                )
            }
        }
        for (m in matchedRecipes) {
            if (list.size >= 8) break
            if (seen.add(m.recipe.id)) {
                list += HeroRecipeCardModel(match = m)
            }
        }
        list
    }

    val activeDietSubtitle = remember(dailyDietaryPlan.activeDietLabels, preferences.isProCached) {
        val diet = dailyDietaryPlan.activeDietLabels.take(2).joinToString(" • ").uppercase()
        if (preferences.isProCached) "$diet • CHEF AIKA PRO" else "$diet • SMART KITCHEN"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.BackgroundGlow),
        contentPadding = PaddingValues(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ============================================================
        // SECTION 1: Editorial Greeting + 3 Tactile Action Pills
        // ============================================================
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ChefPalette.SageGreen)
                            )
                            Text(
                                text = activeDietSubtitle,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = ChefPalette.Gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(3.dp))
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

                // 3-Button Primary Action Strip right under the thumb
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Primary CTA: Scan Food / Labels
                    Row(
                        modifier = Modifier
                            .weight(1.15f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChefPalette.GoldGradient)
                            .clickable(onClick = onOpenScanner)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = ChefPalette.EspressoBg,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Scan Food",
                            color = ChefPalette.EspressoBg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }

                    // Secondary CTA: 2,024-Dish AI
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChefPalette.WarmCardElevated)
                            .border(1.dp, ChefPalette.Amber.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenDishScanner)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = ChefPalette.GoldLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Dish AI",
                            color = ChefPalette.GoldLight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }

                    // Third CTA: 5-Sec Live Stock Check (or Load Staples if empty)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (needsDailyCheckIn) ChefPalette.SageGreen.copy(alpha = 0.16f)
                                else ChefPalette.WarmCard
                            )
                            .border(
                                1.dp,
                                if (needsDailyCheckIn) ChefPalette.SageGreen.copy(alpha = 0.65f)
                                else ChefPalette.SubtleBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (pantryItems.isEmpty()) onStockStarterFridge() else showCheckInDialog = true
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (pantryItems.isEmpty()) Icons.Rounded.Kitchen else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (needsDailyCheckIn) ChefPalette.SageGreen else ChefPalette.Cream,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (pantryItems.isEmpty()) "6 Staples" else "Check-In",
                            color = if (needsDailyCheckIn) ChefPalette.SageGreen else ChefPalette.Cream,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ============================================================
        // SECTION 2: Photo-First "Today's Picks For Your Diet" Carousel
        // (Appears immediately above the fold!)
        // ============================================================
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (pantryItems.isEmpty()) "Chef's Picks For You" else "Today's Picks For You",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ChefPalette.Cream
                        )
                        if (dailyDietaryPlan.coachTip.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dailyDietaryPlan.coachTip,
                                fontSize = 12.sp,
                                color = ChefPalette.MutedSand,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenAllRecipes,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("See all", color = ChefPalette.Gold, fontWeight = FontWeight.SemiBold)
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(heroCards, key = { it.match.recipe.id }) { cardModel ->
                        PhotoHeroRecipeCard(
                            model = cardModel,
                            showMatchPercent = pantryItems.isNotEmpty(),
                            onClick = { onRecipeClick(cardModel.match.recipe.id) },
                            onToggleFavorite = { onToggleFavorite(cardModel.match.recipe.id) }
                        )
                    }
                }
            }
        }

        // ============================================================
        // SECTION 3: Unified "Live Kitchen & Nutrition" Master Card
        // (Merges Fridge Stock, Running Low, To Buy, Buy Next & Macros — zero duplicate boxes!)
        // ============================================================
        item {
            val calProgress = (todayNutrition.calories.toFloat() / preferences.dailyCalorieGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val protProgress = (todayNutrition.proteinGrams.toFloat() / preferences.dailyProteinGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.Gold.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = ChefPalette.Gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Live Kitchen & Nutrition",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChefPalette.GoldLight
                            )
                        }

                        if (needsDailyCheckIn) {
                            Text(
                                text = "All Good ✓",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ChefPalette.SageGreen,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ChefPalette.SageGreen.copy(alpha = 0.14f))
                                    .clickable(onClick = onDismissDailyCheckIn)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        } else if (pantryItems.isNotEmpty()) {
                            Text(
                                text = "Update Stock",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ChefPalette.Gold,
                                modifier = Modifier.clickable { showCheckInDialog = true }
                            )
                        }
                    }

                    // 4-Stat Unified Strip (ZERO duplicate numbers!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChefPalette.RoastSurface)
                            .border(1.dp, ChefPalette.SubtleBorder, RoundedCornerShape(14.dp))
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        PulseMetric(
                            value = "${groceryPulse.inStockCount}",
                            label = "In Stock",
                            accent = ChefPalette.SageGreen,
                            onClick = onOpenFridge
                        )
                        Box(Modifier.width(1.dp).height(26.dp).background(ChefPalette.SubtleBorder))
                        PulseMetric(
                            value = "${groceryPulse.runningLowItems.size}",
                            label = "Low",
                            accent = if (groceryPulse.runningLowItems.isNotEmpty()) ChefPalette.Amber else ChefPalette.MutedSand,
                            onClick = { if (pantryItems.isNotEmpty()) showCheckInDialog = true else onOpenFridge() }
                        )
                        Box(Modifier.width(1.dp).height(26.dp).background(ChefPalette.SubtleBorder))
                        PulseMetric(
                            value = "${groceryPulse.toBuyCount}",
                            label = "To Buy",
                            accent = if (groceryPulse.toBuyCount > 0) ChefPalette.GoldLight else ChefPalette.MutedSand,
                            onClick = onOpenShopping
                        )
                        Box(Modifier.width(1.dp).height(26.dp).background(ChefPalette.SubtleBorder))
                        PulseMetric(
                            value = "$readyToCookCount",
                            label = "Ready",
                            accent = ChefPalette.Cream,
                            onClick = onOpenAllRecipes
                        )
                    }

                    // Slim Today's Calories & Protein Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Today's Calories", fontSize = 11.sp, color = ChefPalette.MutedSand)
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
                                    .height(6.dp)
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
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = ChefPalette.SageGreen,
                                trackColor = ChefPalette.RoastSurface
                            )
                        }
                    }

                    // Expandable logged meals row (only when user has logged meals today)
                    if (todayMealLogs.isNotEmpty()) {
                        Text(
                            text = if (showLoggedMeals) "Hide ${todayMealLogs.size} logged meal(s) ▲" else "View ${todayMealLogs.size} logged meal(s) ▼",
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
                                            Text(entry.recipeName, fontSize = 12.sp, color = ChefPalette.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${entry.calories} kcal • ${entry.proteinGrams}g P", fontSize = 11.sp, color = ChefPalette.MutedSand)
                                        }
                                        IconButton(
                                            onClick = { onDeleteMealLog(entry.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove meal", tint = ChefPalette.MutedSand, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dynamic Expiring-Soon Strip (only when items expire within 3 days)
                    if (groceryPulse.expiringSoonItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ChefPalette.FieryRed.copy(alpha = 0.14f))
                                .border(1.dp, ChefPalette.FieryRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable {
                                    if (topExpiringMatch != null) onRecipeClick(topExpiringMatch.recipe.id) else onOpenFridge()
                                }
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ChefPalette.FieryRed, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Use soon: ${groceryPulse.expiringSoonItems.take(2).joinToString(", ") { it.name }}" +
                                    (topExpiringMatch?.let { " → ${it.recipe.name}" } ?: ""),
                                fontSize = 12.sp,
                                color = ChefPalette.Cream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = ChefPalette.GoldLight, modifier = Modifier.size(15.dp))
                        }
                    }

                    // Dynamic Running-Low Strip (only when items are marked Low)
                    if (groceryPulse.runningLowItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ChefPalette.Amber.copy(alpha = 0.14f))
                                .border(1.dp, ChefPalette.Amber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Running low: ${groceryPulse.runningLowItems.take(3).joinToString(", ") { it.name }}",
                                fontSize = 12.sp,
                                color = ChefPalette.GoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+ Add to List",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ChefPalette.Amber,
                                modifier = Modifier.clickable(onClick = onAddAllLowToShopping)
                            )
                        }
                    }

                    // Smart "Buy Next" Chips (unlocks the most meals for user's diet!)
                    if (groceryPulse.recommendedBuyNext.isNotEmpty()) {
                        HorizontalDivider(color = ChefPalette.SubtleBorder, thickness = 1.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Buy next to unlock more meals for your diet:",
                                fontSize = 11.5.sp,
                                color = ChefPalette.MutedSand
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                groceryPulse.recommendedBuyNext.forEach { rec ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(ChefPalette.RoastSurface)
                                            .border(1.dp, ChefPalette.Gold.copy(alpha = 0.4f), RoundedCornerShape(50))
                                            .clickable { onAddBuyNextToShopping(rec.name) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = ChefPalette.Gold, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "${rec.name} (+${rec.unlockedRecipesCount})",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ChefPalette.Cream
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // SECTION 4: Sleek 1-Row Quick Cravings & Tools Strip
        // ============================================================
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Cravings & Tools",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChefPalette.Cream,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickCravingPill(
                        label = "Under 20m",
                        icon = Icons.Rounded.Bolt,
                        accent = ChefPalette.GoldLight,
                        onClick = onQuickFilterUnder20
                    )
                    QuickCravingPill(
                        label = "High Protein",
                        icon = Icons.Rounded.FitnessCenter,
                        accent = ChefPalette.SageGreen,
                        onClick = { onQuickFilterDietary(DietaryTag.HIGH_PROTEIN.id) }
                    )
                    QuickCravingPill(
                        label = "Plant-Based",
                        icon = Icons.Rounded.Eco,
                        accent = Color(0xFFA7DC73),
                        onClick = { onQuickFilterDietary(DietaryTag.VEGETARIAN.id) }
                    )
                    QuickCravingPill(
                        label = "Craft Dish",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = ChefPalette.Gold,
                        onClick = {
                            if (pantryItems.isEmpty()) onStockStarterFridge() else onGenerateCustomRecipe()
                        }
                    )
                    QuickCravingPill(
                        label = "Cookbook (${cookbookRecipes.size})",
                        icon = Icons.Rounded.Book,
                        accent = ChefPalette.Amber,
                        onClick = onOpenCookbook
                    )
                }
            }
        }

        // ============================================================
        // SECTION 5: Compact Daily Chef Secret Card
        // ============================================================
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
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background((if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFiery) Icons.Rounded.LocalFireDepartment else Icons.Rounded.TipsAndUpdates,
                            contentDescription = null,
                            tint = if (isFiery) ChefPalette.FieryRed else ChefPalette.GoldLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chef Aika's Kitchen Secret",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChefPalette.GoldLight
                        )
                        Spacer(Modifier.height(3.dp))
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

    if (showCheckInDialog && pantryItems.isNotEmpty()) {
        GroceryCheckInDialog(
            title = "Update Kitchen Stock",
            subtitle = "Tap anything that's Low or Out — we'll update your Fridge & Shopping List in 1 click.",
            items = pantryItems,
            confirmLabel = "Save Updates",
            dismissLabel = "Cancel",
            onDismiss = { showCheckInDialog = false },
            onConfirm = { updates, addLow ->
                showCheckInDialog = false
                onSubmitDailyCheckIn(updates, addLow)
            }
        )
    }
}

@Composable
private fun PulseMetric(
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
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = ChefPalette.MutedSand
        )
    }
}

@Composable
private fun PhotoHeroRecipeCard(
    model: HeroRecipeCardModel,
    showMatchPercent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val match = model.match
    val recipe = match.recipe
    val badgeText = model.customBadge ?: when {
        match.usesExpiringItems.isNotEmpty() -> "USE SOON"
        showMatchPercent -> "${match.matchPercent}% MATCH"
        else -> "${recipe.totalMinutes} MIN"
    }
    val badgeColor = model.customBadgeColor ?: when {
        match.usesExpiringItems.isNotEmpty() -> ChefPalette.FieryRed
        showMatchPercent && match.matchPercent >= 75 -> ChefPalette.SageGreen
        else -> ChefPalette.GoldLight
    }

    Card(
        modifier = Modifier
            .width(256.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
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
                    .height(138.dp),
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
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
                        text = if (showMatchPercent && model.customBadge != null) "${match.matchPercent}% • ${recipe.proteinGrams}g P"
                        else "${recipe.proteinGrams}g P",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChefPalette.SageGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickCravingPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ChefPalette.WarmCard)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = ChefPalette.Cream
        )
    }
}

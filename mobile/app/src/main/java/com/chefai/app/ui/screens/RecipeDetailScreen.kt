package com.chefai.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.StockStatus
import com.chefai.app.domain.engine.DailyKitchenPlanner
import com.chefai.app.domain.engine.IngredientNormalizer
import com.chefai.app.domain.engine.IngredientSubstitutionEngine
import com.chefai.app.domain.engine.SubstitutionAdvice
import com.chefai.app.ui.components.CuisineArtHeader
import com.chefai.app.ui.components.GroceryCheckInDialog
import com.chefai.app.ui.theme.ChefPalette

@Composable
fun RecipeDetailScreen(
    recipe: RecipeDetail?,
    pantryItems: List<PantryItemEntity>,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null,
    onLogMeal: (() -> Unit)? = null,
    onSubmitPostCookCheckIn: ((Map<PantryItemEntity, StockStatus>, Boolean) -> Unit)? = null,
    onStartCookAlong: (servings: Int) -> Unit,
    onAddMissingToShopping: (List<String>) -> Unit,
    onStartQuickTimer: (seconds: Int, label: String) -> Unit
) {
    if (recipe == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChefPalette.EspressoBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading recipe...", color = ChefPalette.MutedSand)
        }
        return
    }

    val context = LocalContext.current
    var desiredServings by remember(recipe.id) { mutableIntStateOf(recipe.servings) }
    var substitutionModal by remember { mutableStateOf<SubstitutionAdvice?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPostCookCheckIn by remember { mutableStateOf(false) }

    val usedPantryItems = remember(recipe.id, pantryItems) {
        DailyKitchenPlanner.findPantryItemsUsedInRecipe(recipe, pantryItems)
    }

    val scale = desiredServings.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()
    val pantrySet = remember(pantryItems) { pantryItems.map { it.normalizedName }.toSet() }
    val missingIngredients = remember(recipe, pantrySet) {
        recipe.ingredients
            .filter { !it.isStaple }
            .filter { IngredientNormalizer.normalize(it.normalizedName) !in pantrySet }
            .map { it.name }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChefPalette.Cream)
                }
                Text(
                    recipe.cuisine,
                    style = MaterialTheme.typography.titleMedium,
                    color = ChefPalette.Gold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (recipe.isCustomGenerated && onDeleteCustom != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete custom recipe",
                                tint = ChefPalette.FieryRed
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val shareBody = buildString {
                                append("🍳 ${recipe.name} (${recipe.totalMinutes}m • ${recipe.caloriesPerServing} kcal • ${recipe.proteinGrams}g protein)\n\n")
                                append("Ingredients ($desiredServings servings):\n")
                                recipe.ingredients.take(10).forEach { ing ->
                                    append("• ${ing.formatScaled(scale)}\n")
                                }
                                append("\nCooked 100% offline with Chef Aika by QuantumRho — Free on Google Play:\n")
                                append("https://play.google.com/store/apps/details?id=com.chefai.app")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Recipe: ${recipe.name} — Chef Aika")
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Recipe"))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share recipe",
                            tint = ChefPalette.GoldLight
                        )
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (recipe.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (recipe.isFavorite) ChefPalette.FieryRed else ChefPalette.MutedSand
                        )
                    }
                }
            }
        }

        // Title & Macro Card with Cuisine Artwork Header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
            ) {
                Column {
                    CuisineArtHeader(
                        cuisine = recipe.cuisine,
                        badgeText = "${recipe.totalMinutes} MIN • ${recipe.difficulty.uppercase()}",
                        badgeColor = ChefPalette.GoldLight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    )
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            recipe.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = ChefPalette.GoldLight
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            recipe.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChefPalette.Cream
                        )
                        if (recipe.allergens.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Contains: ${recipe.allergens.joinToString(", ") { it.replaceFirstChar { ch -> ch.uppercase() } }}",
                                fontSize = 12.sp,
                                color = ChefPalette.Amber,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricTile("Calories", "${recipe.caloriesPerServing}")
                            MetricTile("Protein", "${recipe.proteinGrams}g")
                            MetricTile("Carbs", "${recipe.carbsGrams}g")
                            MetricTile("Fat", "${recipe.fatGrams}g")
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onStartCookAlong(desiredServings) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Hands-Free Cook-Along", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        if (onLogMeal != null) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (usedPantryItems.isNotEmpty() && onSubmitPostCookCheckIn != null) {
                                        showPostCookCheckIn = true
                                    } else {
                                        onLogMeal()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ChefPalette.SageGreen.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChefPalette.SageGreen)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (usedPantryItems.isNotEmpty() && onSubmitPostCookCheckIn != null)
                                        "I Cooked This • Update Stock & Log (${recipe.caloriesPerServing} kcal)"
                                    else
                                        "Log 1 Serving (${recipe.caloriesPerServing} kcal • ${recipe.proteinGrams}g P)",
                                    color = ChefPalette.SageGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Serving Scaler + Ingredients
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ingredients", style = MaterialTheme.typography.headlineSmall, color = ChefPalette.GoldLight)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 2, 4, 6).forEach { count ->
                                FilterChip(
                                    selected = desiredServings == count,
                                    onClick = { desiredServings = count },
                                    label = { Text("${count}x", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChefPalette.Gold,
                                        selectedLabelColor = ChefPalette.EspressoBg
                                    )
                                )
                            }
                        }
                    }

                    Text(
                        "Tap any ingredient for instant offline substitutions",
                        fontSize = 12.sp,
                        color = ChefPalette.MutedSand
                    )
                    Spacer(Modifier.height(10.dp))

                    recipe.ingredients.forEach { ing ->
                        val norm = IngredientNormalizer.normalize(ing.normalizedName)
                        val owned = ing.isStaple || norm in pantrySet

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    substitutionModal = IngredientSubstitutionEngine.findSubstitution(ing.normalizedName)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (owned) ChefPalette.SageGreen else ChefPalette.WarmBorder
                                )
                                Text(
                                    text = ing.formatScaled(scale),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (owned) ChefPalette.Cream else ChefPalette.Amber
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Substitutions",
                                modifier = Modifier.size(18.dp),
                                tint = ChefPalette.MutedSand
                            )
                        }
                    }

                    if (missingIngredients.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onAddMissingToShopping(missingIngredients) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ChefPalette.Amber)
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp), tint = ChefPalette.GoldLight)
                            Spacer(Modifier.width(8.dp))
                            Text("Add ${missingIngredients.size} Missing to Shopping List", color = ChefPalette.GoldLight)
                        }
                    }
                }
            }
        }

        // Steps Header
        item {
            Text(
                "Step-by-Step Instructions",
                style = MaterialTheme.typography.headlineSmall,
                color = ChefPalette.GoldLight
            )
        }

        itemsIndexed(recipe.steps) { index, step ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ChefPalette.Gold),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                fontWeight = FontWeight.Bold,
                                color = ChefPalette.EspressoBg,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = step.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = ChefPalette.Cream,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val timerSecs = step.suggestedTimerSeconds
                    if (timerSecs != null && timerSecs > 0) {
                        Spacer(Modifier.height(10.dp))
                        val mins = timerSecs / 60
                        val rem = timerSecs % 60
                        val formatted = if (rem == 0) "${mins}m" else "${mins}m ${rem}s"
                        OutlinedButton(
                            onClick = {
                                onStartQuickTimer(timerSecs, step.timerLabel ?: "Step ${index + 1}")
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ChefPalette.Gold)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChefPalette.Gold)
                            Spacer(Modifier.width(6.dp))
                            Text("Start Timer: ${step.timerLabel ?: "Step ${index + 1}"} ($formatted)", color = ChefPalette.GoldLight, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Chef Tip + Allergen Disclaimer
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.Gold.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, ChefPalette.Gold.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("💡 Chef Aika's Tip", style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight)
                    Spacer(Modifier.height(4.dp))
                    Text(recipe.chefTip, style = MaterialTheme.typography.bodyMedium, color = ChefPalette.Cream)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Nutrition values are estimates. Always check allergens and cook meats/eggs to safe temperatures.",
                fontSize = 11.sp,
                color = ChefPalette.MutedSand
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    substitutionModal?.let { advice ->
        AlertDialog(
            onDismissRequest = { substitutionModal = null },
            containerColor = ChefPalette.WarmCardElevated,
            title = {
                Text("Swap for ${advice.ingredient}", color = ChefPalette.GoldLight)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    advice.alternatives.forEach { alt ->
                        Text("• $alt", color = ChefPalette.Cream, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(advice.note, color = ChefPalette.MutedSand, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { substitutionModal = null }) {
                    Text("Got it", color = ChefPalette.Gold)
                }
            }
        )
    }

    if (showDeleteConfirm && onDeleteCustom != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ChefPalette.WarmCardElevated,
            title = { Text("Delete custom recipe?", color = ChefPalette.GoldLight) },
            text = { Text("Remove \"${recipe.name}\" from your offline cookbook?", color = ChefPalette.Cream) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteCustom()
                    }
                ) {
                    Text("Delete", color = ChefPalette.FieryRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = ChefPalette.MutedSand)
                }
            }
        )
    }
    if (showPostCookCheckIn && usedPantryItems.isNotEmpty() && onSubmitPostCookCheckIn != null) {
        GroceryCheckInDialog(
            title = "I Cooked ${recipe.name}!",
            subtitle = "1-tap update for ingredients used — we'll refresh your fridge & log your macros:",
            items = usedPantryItems,
            confirmLabel = "Save Stock & Log",
            dismissLabel = "Just Log Meal",
            onDismiss = {
                showPostCookCheckIn = false
                onLogMeal?.invoke()
            },
            onConfirm = { updates, addLow ->
                showPostCookCheckIn = false
                onSubmitPostCookCheckIn(updates, addLow)
            }
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 11.sp, color = ChefPalette.MutedSand)
    }
}

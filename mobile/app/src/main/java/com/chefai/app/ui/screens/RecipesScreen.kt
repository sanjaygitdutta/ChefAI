package com.chefai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import com.chefai.app.ui.components.CuisineArtHeader
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.MatchedRecipe
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.ui.theme.ChefPalette

@Composable
fun RecipesScreen(
    matchedRecipes: List<MatchedRecipe>,
    isCatalogLoading: Boolean = false,
    pantryCount: Int,
    searchQuery: String,
    maxMinutesFilter: Int?,
    extraDietaryFilters: Set<String>,
    onSearchChange: (String) -> Unit,
    onToggleMaxMinutes: (Int) -> Unit,
    onToggleDietary: (String) -> Unit,
    onRecipeClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onGenerateCustomRecipe: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search recipes, cuisines, ingredients...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ChefPalette.MutedSand) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChefPalette.Gold,
                    unfocusedBorderColor = ChefPalette.WarmBorder
                )
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = maxMinutesFilter == 20,
                    onClick = { onToggleMaxMinutes(20) },
                    label = { Text("⚡ Under 20m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChefPalette.Gold,
                        selectedLabelColor = ChefPalette.EspressoBg
                    )
                )
                listOf(
                    DietaryTag.HIGH_PROTEIN,
                    DietaryTag.VEGETARIAN,
                    DietaryTag.VEGAN,
                    DietaryTag.KETO,
                    DietaryTag.GLUTEN_FREE
                ).forEach { tag ->
                    val selected = tag.id in extraDietaryFilters
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleDietary(tag.id) },
                        label = { Text(tag.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Gold,
                            selectedLabelColor = ChefPalette.EspressoBg
                        )
                    )
                }
            }
        }

        // Custom Offline Recipe Composer Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCardElevated),
                border = BorderStroke(1.dp, ChefPalette.Gold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Chef Aika Custom Composer",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChefPalette.GoldLight
                        )
                        Text(
                            if (pantryCount > 0)
                                "Build a custom dish from your $pantryCount fridge items offline"
                            else
                                "Add fridge ingredients first to craft a custom dish",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChefPalette.MutedSand
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onGenerateCustomRecipe,
                        enabled = pantryCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.Gold,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Craft", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (matchedRecipes.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (isCatalogLoading)
                            "Loading 412 offline recipes..."
                        else
                            "No recipes match your current filters. Try clearing a filter or crafting a custom dish!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.MutedSand
                    )
                }
            }
        } else {
            items(
                items = matchedRecipes,
                key = { it.recipe.id },
                contentType = { "recipe_card" }
            ) { match ->
                MatchedRecipeCard(
                    match = match,
                    onClick = { onRecipeClick(match.recipe.id) },
                    onToggleFavorite = { onToggleFavorite(match.recipe.id) }
                )
            }
        }
    }
}

@Composable
fun CookbookScreen(
    recipes: List<RecipeDetail>,
    onBack: (() -> Unit)? = null,
    onRecipeClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ChefPalette.Cream
                        )
                    }
                }
                Column {
                    Text(
                        "Saved Cookbook",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ChefPalette.GoldLight
                    )
                    Text(
                        "Favorites and Chef Aika custom creations stored locally",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.MutedSand
                    )
                }
            }
        }

        if (recipes.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("📖", fontSize = 36.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No saved recipes yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChefPalette.Cream
                        )
                        Text(
                            "Tap the heart on any recipe or craft a custom recipe from your fridge.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChefPalette.MutedSand
                        )
                    }
                }
            }
        } else {
            items(recipes, key = { it.id }) { recipe ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRecipeClick(recipe.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (recipe.isCustomGenerated) {
                                    BadgePill("Custom AI", ChefPalette.Amber)
                                }
                                BadgePill(recipe.cuisine, ChefPalette.WarmBorder)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                recipe.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = ChefPalette.GoldLight
                            )
                            Text(
                                "${recipe.totalMinutes}m • ${recipe.caloriesPerServing} kcal • Cooked ${recipe.timesCooked}×",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChefPalette.MutedSand
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(recipe.id) }) {
                            Icon(
                                imageVector = if (recipe.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (recipe.isFavorite) ChefPalette.FieryRed else ChefPalette.MutedSand
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchedRecipeCard(
    match: MatchedRecipe,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val recipe = match.recipe
    val matchColor = when {
        match.matchPercent >= 80 -> ChefPalette.SageGreen
        match.matchPercent >= 45 -> ChefPalette.Gold
        else -> ChefPalette.MutedSand
    }

    val badgeText = when {
        match.usesExpiringItems.isNotEmpty() -> "USES EXPIRING • ${match.matchPercent}%"
        else -> "${match.matchPercent}% MATCH"
    }
    val badgeAccent = if (match.usesExpiringItems.isNotEmpty()) ChefPalette.FieryRed else matchColor

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
        border = BorderStroke(
            width = if (match.usesExpiringItems.isNotEmpty()) 1.5.dp else 1.dp,
            color = if (match.usesExpiringItems.isNotEmpty()) ChefPalette.Amber else ChefPalette.SubtleBorder
        )
    ) {
        Column {
            CuisineArtHeader(
                cuisine = recipe.cuisine,
                badgeText = badgeText,
                badgeColor = badgeAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp),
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
                            imageVector = if (recipe.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (recipe.isFavorite) ChefPalette.FieryRed else ChefPalette.Cream,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )

            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChefPalette.GoldLight
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = recipe.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChefPalette.MutedSand,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = ChefPalette.Gold)
                            Spacer(Modifier.width(3.dp))
                            Text("${recipe.totalMinutes}m", fontSize = 12.sp, color = ChefPalette.Cream)
                        }
                        Text("${recipe.caloriesPerServing} kcal", fontSize = 12.sp, color = ChefPalette.Cream)
                        Text("${recipe.proteinGrams}g P", fontSize = 12.sp, color = ChefPalette.SageGreen)
                    }

                    if (match.missingIngredients.isEmpty()) {
                        Text("Ready to cook!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ChefPalette.SageGreen)
                    } else {
                        Text(
                            "Missing ${match.missingIngredients.size}",
                            fontSize = 12.sp,
                            color = ChefPalette.Amber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, accentColor: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accentColor.copy(alpha = 0.2f))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (accentColor == ChefPalette.WarmBorder) ChefPalette.Cream else accentColor
        )
    }
}

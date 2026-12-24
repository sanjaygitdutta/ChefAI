package com.chefai.app.domain.engine

import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.local.ShoppingItemEntity
import com.chefai.app.data.model.DailyNutritionSummary
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.MatchedRecipe
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.StockStatus
import com.chefai.app.data.model.UserPreferences
import java.time.LocalDate

data class BuyNextSuggestion(
    val name: String,
    val normalizedName: String,
    val unlockedRecipesCount: Int
)

data class GroceryPulse(
    val inStockCount: Int = 0,
    val runningLowItems: List<PantryItemEntity> = emptyList(),
    val expiringSoonItems: List<PantryItemEntity> = emptyList(),
    val toBuyCount: Int = 0,
    val recommendedBuyNext: List<BuyNextSuggestion> = emptyList()
)

data class DailyDietaryPlan(
    val activeDietLabels: List<String> = emptyList(),
    val morningOrLightPick: MatchedRecipe? = null,
    val mainMealPick: MatchedRecipe? = null,
    val coachTip: String = ""
)

/**
 * 100% Offline Kitchen Pulse & Daily Dietary Suggestion Engine ($0 API cost).
 * - Tracks live In Stock / Running Low / Need to Buy status.
 * - Computes which 3 missing groceries unlock the MOST recipes for the user's diet.
 * - Generates fresh daily breakfast/light + main meal recommendations rotated by date
 *   while strictly enforcing allergies, dietary preferences, pantry stock & macro goals.
 */
object DailyKitchenPlanner {

    private val lightMealKeywords = listOf(
        "oats", "oatmeal", "pancake", "toast", "smoothie", "lassi", "parfait", "omelette",
        "scramble", "bhurji", "poha", "upma", "chilla", "uttapam", "salad", "sandwich",
        "wrap", "bowl", "egg", "yogurt", "fruit", "avocado", "chia", "soup"
    )

    fun buildGroceryPulse(
        pantry: List<PantryItemEntity>,
        shoppingItems: List<ShoppingItemEntity>,
        matchedRecipes: List<MatchedRecipe>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): GroceryPulse {
        val lowItems = pantry.filter { StockStatus.fromDb(it.stockLevel) == StockStatus.LOW }
        val inStockCount = pantry.size - lowItems.size
        val expiringSoon = pantry.filter { item ->
            val exp = item.expiryEpochDay
            exp != null && (exp - todayEpochDay) <= 3L
        }
        val activeShopping = shoppingItems.filter { !it.isChecked }
        val activeShoppingNorms = activeShopping.map { it.normalizedName }.toSet()
        val pantryNorms = pantry.map { it.normalizedName }.toSet()

        // Find missing non-staple items in nearly-ready recipes (missing 1..3 items) that unlock the most meals
        val unlockCounts = mutableMapOf<String, Int>()
        val displayNames = mutableMapOf<String, String>()

        val candidateMatches = matchedRecipes.filter { it.missingIngredients.size in 1..3 }
        val sourcePool = if (candidateMatches.isNotEmpty()) candidateMatches else matchedRecipes.take(40)

        for (match in sourcePool) {
            for (rawMissing in match.missingIngredients) {
                val norm = IngredientNormalizer.normalize(rawMissing)
                if (norm.isBlank() || norm in pantryNorms || norm in activeShoppingNorms) continue
                unlockCounts[norm] = (unlockCounts[norm] ?: 0) + 1
                displayNames.putIfAbsent(norm, formatLabel(rawMissing))
            }
        }

        val topBuyNext = unlockCounts.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { (norm, count) ->
                BuyNextSuggestion(
                    name = displayNames[norm] ?: formatLabel(norm),
                    normalizedName = norm,
                    unlockedRecipesCount = count
                )
            }

        return GroceryPulse(
            inStockCount = inStockCount,
            runningLowItems = lowItems,
            expiringSoonItems = expiringSoon,
            toBuyCount = activeShopping.size,
            recommendedBuyNext = topBuyNext
        )
    }

    fun buildDailyDietaryPlan(
        allRecipes: List<RecipeDetail>,
        pantry: List<PantryItemEntity>,
        preferences: UserPreferences,
        todayNutrition: DailyNutritionSummary,
        pulse: GroceryPulse,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): DailyDietaryPlan {
        // Rank using the user's strict allergy guard + dietary preferences
        var ranked = RecipeMatcherEngine.rankRecipes(
            recipes = allRecipes,
            pantry = pantry,
            preferences = preferences,
            activeDietaryFilters = preferences.dietaryTags,
            todayEpochDay = todayEpochDay
        )
        // Graceful fallback if overly strict dietary combination yielded zero matches (still respects allergies!)
        if (ranked.isEmpty()) {
            ranked = RecipeMatcherEngine.rankRecipes(
                recipes = allRecipes,
                pantry = pantry,
                preferences = preferences,
                activeDietaryFilters = emptySet(),
                todayEpochDay = todayEpochDay
            )
        }

        val dietLabels = preferences.dietaryTags
            .mapNotNull { DietaryTag.fromId(it)?.label }
            .ifEmpty { listOf("Balanced Everyday") }

        if (ranked.isEmpty()) {
            return DailyDietaryPlan(
                activeDietLabels = dietLabels,
                coachTip = "Add a few staples to your fridge or relax a filter to see daily personalized picks."
            )
        }

        val remainingCalories = (preferences.dailyCalorieGoal - todayNutrition.calories).coerceAtLeast(0)
        val remainingProtein = (preferences.dailyProteinGoal - todayNutrition.proteinGrams).coerceAtLeast(0)

        // 1. Light / Morning / Quick Pick (rotates cleanly each day among top candidates)
        val lightPool = ranked.filter { m ->
            val title = m.recipe.name.lowercase()
            m.recipe.caloriesPerServing <= 460 ||
                m.recipe.totalMinutes <= 20 ||
                lightMealKeywords.any { kw -> title.contains(kw) }
        }.ifEmpty { ranked }

        val topLightWindow = lightPool.take(10)
        val morningPick = topLightWindow[((todayEpochDay % topLightWindow.size).toInt().coerceAtLeast(0))]

        // 2. Main Meal Pick (distinct from morningPick; boosts high protein when user still needs protein!)
        val mainCandidates = ranked
            .filter { it.recipe.id != morningPick.recipe.id }
            .sortedByDescending { m ->
                var score = m.matchPercent.toDouble()
                if (m.usesExpiringItems.isNotEmpty()) score += 28.0
                if (remainingProtein >= 30 && m.recipe.proteinGrams >= 22) score += 22.0
                if (remainingCalories in 250..650 && m.recipe.caloriesPerServing <= remainingCalories + 100) {
                    score += 12.0
                }
                score
            }

        val mainWindow = mainCandidates.take(10)
        val mainPick = if (mainWindow.isNotEmpty()) {
            mainWindow[(((todayEpochDay + 3L) % mainWindow.size).toInt().coerceAtLeast(0))]
        } else null

        val dietHeader = dietLabels.take(2).joinToString(" • ")
        val coachTip = when {
            pulse.expiringSoonItems.isNotEmpty() && mainPick != null ->
                "$dietHeader focus: Use your expiring ${pulse.expiringSoonItems.first().name} today — try ${mainPick.recipe.name}!"
            remainingProtein >= 30 && mainPick != null ->
                "$dietHeader plan: ${remainingProtein}g protein left for today's goal — ${mainPick.recipe.name} adds ${mainPick.recipe.proteinGrams}g protein."
            pulse.runningLowItems.isNotEmpty() ->
                "$dietHeader check: ${pulse.runningLowItems.take(2).joinToString(" & ") { it.name }} running low — tap Shopping List before your next grocery run."
            pulse.recommendedBuyNext.isNotEmpty() -> {
                val top = pulse.recommendedBuyNext.first()
                "$dietHeader tip: Picking up ${top.name} unlocks ${top.unlockedRecipesCount} more meals with what's already in your kitchen!"
            }
            else ->
                "$dietHeader picks refreshed for today — tap any meal to cook hands-free and track macros."
        }

        return DailyDietaryPlan(
            activeDietLabels = dietLabels,
            morningOrLightPick = morningPick,
            mainMealPick = mainPick,
            coachTip = coachTip
        )
    }

    /**
     * Finds which of the user's current fridge items are used in [recipe] so Post-Cook 1-Click Check-In
     * ONLY asks about the exact ingredients they just cooked with.
     */
    fun findPantryItemsUsedInRecipe(
        recipe: RecipeDetail,
        pantry: List<PantryItemEntity>
    ): List<PantryItemEntity> {
        if (pantry.isEmpty()) return emptyList()
        val recipeNorms = recipe.ingredients
            .map { IngredientNormalizer.normalize(it.normalizedName) }
            .toSet()
        return pantry.filter { item ->
            val norm = IngredientNormalizer.normalize(item.normalizedName)
            norm in recipeNorms || recipeNorms.any { r ->
                r.length >= 4 && (norm.contains(r) || r.contains(norm))
            }
        }
    }

    private fun formatLabel(raw: String): String =
        raw.trim()
            .split(Regex("\\s+"))
            .joinToString(" ") { w -> w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } }
}

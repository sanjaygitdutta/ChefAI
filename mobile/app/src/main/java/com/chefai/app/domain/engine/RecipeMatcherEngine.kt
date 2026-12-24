package com.chefai.app.domain.engine

import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.MatchedRecipe
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.UserPreferences
import java.time.LocalDate

object RecipeMatcherEngine {

    fun rankRecipes(
        recipes: List<RecipeDetail>,
        pantry: List<PantryItemEntity>,
        preferences: UserPreferences,
        activeDietaryFilters: Set<String> = preferences.dietaryTags,
        maxMinutes: Int? = null,
        searchQuery: String = "",
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): List<MatchedRecipe> {
        val pantrySet = pantry.map { it.normalizedName }.toSet()
        val expiringSet = pantry
            .filter { item ->
                val exp = item.expiryEpochDay
                exp != null && (exp - todayEpochDay) <= 3L
            }
            .map { it.normalizedName }
            .toSet()

        val normalizedAllergies = preferences.allergies
            .map { it.lowercase().trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val allergyPatterns = normalizedAllergies.associateWith { allergy ->
            Regex("\\b${Regex.escape(allergy)}s?\\b")
        }
        val activeDietaryLower = activeDietaryFilters.map { it.lowercase() }
        val appliancesLower = preferences.appliances.map { it.lowercase() }.toSet()
        val query = searchQuery.trim().lowercase()

        return recipes
            .asSequence()
            .filter { recipe ->
                if (normalizedAllergies.isEmpty()) true
                else {
                    // Hard allergen safety block using word boundaries so "egg" never blocks "eggplant"
                    normalizedAllergies.none { allergy ->
                        val pattern = allergyPatterns.getValue(allergy)
                        recipe.allergens.any { it.equals(allergy, ignoreCase = true) } ||
                            recipe.ingredients.any { pattern.containsMatchIn(it.normalizedName.lowercase()) }
                    }
                }
            }
            .filter { recipe ->
                // Dietary tag filter
                if (activeDietaryLower.isEmpty()) true
                else activeDietaryLower.all { required ->
                    recipe.dietaryTags.any { it.equals(required, ignoreCase = true) }
                }
            }
            .filter { recipe ->
                // Appliance compatibility
                if (appliancesLower.isEmpty()) true
                else recipe.appliances.any { it.lowercase() in appliancesLower }
            }
            .filter { recipe ->
                maxMinutes == null || recipe.totalMinutes <= maxMinutes
            }
            .filter { recipe ->
                if (query.isEmpty()) true
                else recipe.name.lowercase().contains(query) ||
                    recipe.cuisine.lowercase().contains(query) ||
                    recipe.description.lowercase().contains(query) ||
                    recipe.ingredients.any {
                        it.name.lowercase().contains(query) || it.normalizedName.contains(query)
                    }
            }
            .map { recipe ->
                val coreIngredients = recipe.ingredients.filter { !it.isStaple }
                val targetList = coreIngredients.ifEmpty { recipe.ingredients }

                val matched = mutableListOf<String>()
                val missing = mutableListOf<String>()
                val usesExpiring = mutableListOf<String>()

                for (ing in targetList) {
                    val norm = IngredientNormalizer.normalize(ing.normalizedName)
                    if (norm in pantrySet) {
                        matched += ing.name
                        if (norm in expiringSet) {
                            usesExpiring += ing.name
                        }
                    } else {
                        missing += ing.name
                    }
                }

                val basePercent = if (targetList.isEmpty()) 0
                else ((matched.size.toDouble() / targetList.size.toDouble()) * 100.0).toInt()

                MatchedRecipe(
                    recipe = recipe,
                    matchPercent = basePercent,
                    matchedIngredients = matched,
                    missingIngredients = missing,
                    usesExpiringItems = usesExpiring
                )
            }
            .sortedWith(
                compareByDescending<MatchedRecipe> { it.usesExpiringItems.isNotEmpty() }
                    .thenByDescending { it.matchPercent }
                    .thenBy { it.missingIngredients.size }
                    .thenBy { it.recipe.totalMinutes }
            )
            .toList()
    }
}

package com.chefai.app

import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.RecipeIngredient
import com.chefai.app.data.model.RecipeStep
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.domain.engine.IngredientNormalizer
import com.chefai.app.domain.engine.IngredientSubstitutionEngine
import com.chefai.app.domain.engine.OfflineRecipeGeneratorEngine
import com.chefai.app.domain.engine.RecipeMatcherEngine
import com.chefai.app.domain.engine.VoiceCommandRouter
import com.chefai.app.domain.engine.VoiceIntent
import com.chefai.app.domain.scanner.OfflineVisionMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChefEnginesUnitTest {

    @Test
    fun ingredientNormalizer_handlesSynonymsAndPlurals() {
        assertEquals("bell pepper", IngredientNormalizer.normalize("Capsicum"))
        assertEquals("yogurt", IngredientNormalizer.normalize("Greek Yogurt"))
        assertEquals("tomato", IngredientNormalizer.normalize("Tomatoes"))
        assertEquals("coriander", IngredientNormalizer.normalize("fresh cilantro"))
        assertEquals("shrimp", IngredientNormalizer.normalize("Prawns"))
    }

    @Test
    fun recipeMatcher_enforcesAllergiesAndPrioritizesExpiringItems() {
        val peanutDish = sampleRecipe(
            id = "r_peanut",
            name = "Peanut Noodles",
            allergens = listOf("peanut"),
            ingredients = listOf("noodle", "peanut butter")
        )
        val expiringSpinachDish = sampleRecipe(
            id = "r_spinach",
            name = "Spinach Egg Skillet",
            allergens = emptyList(),
            ingredients = listOf("egg", "spinach")
        )
        val regularEggDish = sampleRecipe(
            id = "r_egg",
            name = "Simple Eggs",
            allergens = emptyList(),
            ingredients = listOf("egg")
        )

        val today = 20_000L
        val pantry = listOf(
            PantryItemEntity(name = "Eggs", normalizedName = "egg", expiryEpochDay = today + 10),
            PantryItemEntity(name = "Spinach", normalizedName = "spinach", expiryEpochDay = today + 1),
            PantryItemEntity(name = "Noodles", normalizedName = "noodle", expiryEpochDay = null)
        )
        val prefs = UserPreferences(allergies = setOf("peanut"))

        val ranked = RecipeMatcherEngine.rankRecipes(
            recipes = listOf(peanutDish, regularEggDish, expiringSpinachDish),
            pantry = pantry,
            preferences = prefs,
            todayEpochDay = today
        )

        assertFalse(ranked.any { it.recipe.id == "r_peanut" })
        assertEquals("r_spinach", ranked.first().recipe.id)
        assertEquals(100, ranked.first().matchPercent)
        assertTrue(ranked.first().usesExpiringItems.isNotEmpty())
    }

    @Test
    fun offlineGenerator_createsStructuredRecipeWithStepsAndMacros() {
        val recipe = OfflineRecipeGeneratorEngine.generateFromIngredients(
            ingredients = listOf("Chicken", "Broccoli", "Rice", "Soy Sauce", "Garlic"),
            servings = 4,
            dietaryTags = setOf("high-protein"),
            persona = ChefPersona.RAMSAY_PLAYFUL
        )

        assertTrue(recipe.isCustomGenerated)
        assertTrue(recipe.name.isNotBlank())
        assertEquals(4, recipe.servings)
        assertTrue(recipe.steps.size >= 4)
        assertTrue(recipe.caloriesPerServing > 100)
        assertTrue(recipe.chefTip.contains("SEASON", ignoreCase = true))
    }

    @Test
    fun voiceRouter_parsesNavigationTimersSubstitutionsAndPersona() {
        assertEquals(VoiceIntent.NextStep, VoiceCommandRouter.parse("Okay next step please"))
        assertEquals(VoiceIntent.PreviousStep, VoiceCommandRouter.parse("Go back"))
        assertEquals(VoiceIntent.RepeatStep, VoiceCommandRouter.parse("Can you repeat that?"))

        val timer = VoiceCommandRouter.parse("Set a pasta timer for 8 minutes")
        assertTrue(timer is VoiceIntent.SetTimer)
        assertEquals(480, (timer as VoiceIntent.SetTimer).seconds)
        assertEquals("Pasta", timer.label)

        val sub = VoiceCommandRouter.parse("I don't have butter")
        assertTrue(sub is VoiceIntent.Substitute)
        assertEquals("butter", (sub as VoiceIntent.Substitute).ingredient)

        val persona = VoiceCommandRouter.parse("Switch to Ramsay mode")
        assertEquals(VoiceIntent.SwitchPersona(ChefPersona.RAMSAY_PLAYFUL), persona)
    }

    @Test
    fun substitutionEngine_returnsKnownAndFallbackAdvice() {
        val eggSwap = IngredientSubstitutionEngine.findSubstitution("eggs")
        assertTrue(eggSwap.alternatives.isNotEmpty())

        val unknownSwap = IngredientSubstitutionEngine.findSubstitution("dragonfruit")
        assertTrue(unknownSwap.alternatives.isNotEmpty())
    }

    @Test
    fun visionMapper_filtersGenericLabelsAndMapsFoodItems() {
        val mapped = OfflineVisionMapper.mapImageLabels(
            listOf(
                "Food" to 0.99f,
                "Tableware" to 0.95f,
                "Tomato" to 0.88f,
                "Broccoli" to 0.72f,
                "Banana" to 0.30f
            )
        )
        assertEquals(listOf("Tomato", "Broccoli"), mapped)
    }

    @Test
    fun recipeIngredient_scalesQuantitiesWithFractions() {
        val ing = RecipeIngredient("milk", "milk", quantity = 0.5, unit = "cup")
        assertEquals("1 cup milk", ing.formatScaled(2.0))
        assertEquals("¼ cup milk", ing.formatScaled(0.5))
    }

    private fun sampleRecipe(
        id: String,
        name: String,
        allergens: List<String>,
        ingredients: List<String>
    ) = RecipeDetail(
        id = id,
        name = name,
        description = "Test recipe",
        cuisine = "Test",
        difficulty = "Easy",
        prepMinutes = 5,
        cookMinutes = 10,
        servings = 2,
        caloriesPerServing = 300,
        proteinGrams = 20,
        carbsGrams = 30,
        fatGrams = 10,
        dietaryTags = emptyList(),
        allergens = allergens,
        appliances = listOf("stovetop"),
        ingredients = ingredients.map {
            RecipeIngredient(name = it, normalizedName = it, quantity = 1.0, unit = "cup")
        },
        steps = listOf(RecipeStep("Cook everything well.")),
        chefTip = "Enjoy!"
    )
}

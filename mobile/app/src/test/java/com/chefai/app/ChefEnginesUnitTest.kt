package com.chefai.app

import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.local.ShoppingItemEntity
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.DailyNutritionSummary
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.RecipeIngredient
import com.chefai.app.data.model.RecipeStep
import com.chefai.app.data.model.SeedRecipe
import com.chefai.app.data.model.UserPreferences
import kotlinx.serialization.json.Json
import java.io.File
import com.chefai.app.domain.engine.DailyKitchenPlanner
import com.chefai.app.domain.engine.IngredientNormalizer
import com.chefai.app.domain.engine.IngredientSubstitutionEngine
import com.chefai.app.domain.engine.OfflineRecipeGeneratorEngine
import com.chefai.app.domain.engine.RecipeMatcherEngine
import com.chefai.app.domain.engine.VoiceCommandRouter
import com.chefai.app.domain.engine.VoiceIntent
import com.chefai.app.domain.scanner.DetectedGrocery
import com.chefai.app.domain.scanner.DetectionSource
import com.chefai.app.domain.scanner.FoodLabelResolver
import com.chefai.app.domain.scanner.ImageSamplingMath
import com.chefai.app.domain.scanner.OfflineDishRecognizer
import com.chefai.app.domain.scanner.OfflineVisionMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertEquals("okra", IngredientNormalizer.normalize("Bhindi"))
        assertEquals("eggplant", IngredientNormalizer.normalize("Baingan"))
        assertEquals("cauliflower", IngredientNormalizer.normalize("Gobhi"))
        assertEquals("chickpea flour", IngredientNormalizer.normalize("Besan"))
        assertEquals("semolina", IngredientNormalizer.normalize("Suji"))
        assertEquals("coconut milk", IngredientNormalizer.normalize("Coconut Milk"))
        assertEquals("peanut butter", IngredientNormalizer.normalize("Peanut Butter"))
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
        assertTrue(recipe.allergens.contains("soy"))
    }

    @Test
    fun offlineGenerator_infersAllergensFromSelectedIngredients() {
        val recipe = OfflineRecipeGeneratorEngine.generateFromIngredients(
            ingredients = listOf("Eggs", "Paneer", "Pasta", "Peanuts", "Shrimp"),
            servings = 2,
            dietaryTags = emptySet(),
            persona = ChefPersona.WARM
        )

        assertTrue(recipe.allergens.containsAll(listOf("egg", "dairy", "gluten", "peanut", "shellfish")))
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
    fun ocrMapper_extractsPackageLabelsAndIgnoresAllergenWarnings() {
        val sampleLabel = """
            AMUL MALAI PANEER
            Fresh Cottage Cheese • Net Wt 200g
            Organic Rolled Oats & Coconut Milk
            Allergen Warning: May contain peanuts, soy, and wheat
            Best Before 12/2026
        """.trimIndent()

        val detected = OfflineVisionMapper.extractIngredientsFromOcrText(sampleLabel)
        val names = detected.map { it.name }

        assertTrue(names.contains("Paneer"))
        assertTrue(names.contains("Oats"))
        assertTrue(names.contains("Coconut Milk"))
        assertFalse(names.contains("Peanuts"))
        assertFalse(names.contains("Flour"))
    }

    @Test
    fun multimodalMerge_prefersHigherTrustSourceAndNeverFabricatesBroadCategories() {
        val visual = listOf(DetectedGrocery("Tomato", DetectionSource.VISUAL_AI, 0.75f))
        val ocr = listOf(DetectedGrocery("Tomato", DetectionSource.LABEL_OCR, 0.94f))
        val merged = OfflineVisionMapper.mergeDetections(visual, ocr)

        assertEquals(1, merged.size)
        assertEquals(DetectionSource.LABEL_OCR, merged.first().source)

        // Trust guard: vague broad categories & false substrings must NEVER fabricate ingredients
        val unsafeLabels = listOf(
            "Meat" to 0.96f,
            "Dairy" to 0.94f,
            "Citrus" to 0.91f,
            "Leafy vegetable" to 0.89f,
            "Baked goods" to 0.92f,
            "Sea cucumber" to 0.95f,
            "Cabbage butterfly" to 0.93f,
            "Prairie chicken" to 0.97f,
            "Vegetable" to 0.95f
        )
        assertTrue(OfflineVisionMapper.mapVisualDetections(unsafeLabels, 0.35f).isEmpty())
    }

    @Test
    fun fridgeScanOutcome_splitsConfidentPossibleAndUnreadablePackages() {
        val outcome = OfflineVisionMapper.analyzeFridgeScan(
            rawOcrText = "",
            visualLabels = listOf(
                "Granny Smith" to 0.85f,
                "cucumber" to 0.50f,
                "broccoli" to 0.20f
            )
        )
        assertEquals(listOf("Apple"), outcome.confidentItems.map { it.name })
        assertEquals(listOf("Cucumber"), outcome.possibleMatches.map { it.name })
        assertFalse(outcome.sawUnreadablePackage)

        val packageOutcome = OfflineVisionMapper.analyzeFridgeScan(
            rawOcrText = "",
            visualLabels = listOf("carton" to 0.78f)
        )
        assertTrue(packageOutcome.confidentItems.isEmpty())
        assertTrue(packageOutcome.possibleMatches.isEmpty())
        assertTrue(packageOutcome.sawUnreadablePackage)
    }

    @Test
    fun foodLabelResolver_handlesRawKnowledgeGraphMidsAndBackground() {
        val resolver = FoodLabelResolver(
            listOf("__background__", "Palak paneer", "/g/11b8_rxx4d", "Hyderabadi biryani")
        )
        assertNull(resolver.resolve(0, "__background__"))
        assertEquals("Palak paneer", resolver.resolve(1, "/g/112yg39sc"))
        assertNull(resolver.resolve(2, "/g/11b8_rxx4d"))
        assertEquals("Hyderabadi biryani", resolver.resolve(3, "Hyderabadi biryani"))
    }

    @Test
    fun dishRecognizer_surfacesTop3CandidatesAndRejectsLowConfidenceNoise() {
        val palakPaneer = sampleRecipe("r_palak", "Silky Palak Paneer", listOf("dairy"), listOf("paneer", "spinach"))
        val dalMakhani = sampleRecipe("r_dal", "Creamy Dal Makhani", listOf("dairy"), listOf("lentils", "butter"))
        val chole = sampleRecipe("r_chole", "Dhaba-Style Chole", emptyList(), listOf("chickpea", "tomato"))
        val catalog = listOf(palakPaneer, dalMakhani, chole)

        // Medium confidence from 2,024-class food_v1 -> honest non-high-confidence + Top 3 switcher
        val mediumMatch = OfflineDishRecognizer.identifyDish(
            visualLabels = listOf("Palak paneer" to 0.41f, "Dal makhani" to 0.24f, "Chole bhature" to 0.19f),
            ocrText = "",
            catalog = catalog
        )
        assertTrue(mediumMatch != null)
        assertFalse(mediumMatch!!.isHighConfidence)
        assertEquals(3, mediumMatch.topCandidates.size)
        assertEquals("r_palak", mediumMatch.matchingRecipes.first().id)

        // User taps candidate #2 ("Dal makhani") -> re-ranks to Dal Makhani
        val switched = OfflineDishRecognizer.selectCandidate(
            candidateLabel = "Dal makhani",
            confidencePercent = 24,
            existingCandidates = mediumMatch.topCandidates,
            catalog = catalog
        )
        assertTrue(switched != null)
        assertEquals("r_dal", switched!!.matchingRecipes.first().id)

        // Low-confidence noise must return null instead of hallucinating a recipe
        val noise = OfflineDishRecognizer.identifyDish(
            visualLabels = listOf("__background__" to 0.90f, "Chaudin" to 0.09f),
            ocrText = "",
            catalog = catalog
        )
        assertNull(noise)
    }

    @Test
    fun recipeIngredient_scalesQuantitiesWithFractions() {
        val ing = RecipeIngredient("milk", "milk", quantity = 0.5, unit = "cup")
        assertEquals("1 cup milk", ing.formatScaled(2.0))
        assertEquals("¼ cup milk", ing.formatScaled(0.5))
    }

    @Test
    fun recipeMatcher_eggAllergyBlocksEggsButKeepsEggplant() {
        val eggDish = sampleRecipe("r_eggs", "Masala Eggs", listOf("egg"), listOf("egg", "onion"))
        val eggplantDish = sampleRecipe("r_baingan", "Baingan Bharta", emptyList(), listOf("eggplant", "onion"))

        val ranked = RecipeMatcherEngine.rankRecipes(
            recipes = listOf(eggDish, eggplantDish),
            pantry = listOf(PantryItemEntity(name = "Eggplant", normalizedName = "eggplant")),
            preferences = UserPreferences(allergies = setOf("egg"))
        )

        assertFalse(ranked.any { it.recipe.id == "r_eggs" })
        assertTrue(ranked.any { it.recipe.id == "r_baingan" })
    }

    @Test
    fun voiceRouter_doesNotMisfireStopAsSubstitution() {
        assertEquals(VoiceIntent.StopSpeaking, VoiceCommandRouter.parse("no stop"))
        assertEquals(VoiceIntent.PreviousStep, VoiceCommandRouter.parse("no go back"))

        val validSwap = VoiceCommandRouter.parse("I have no butter")
        assertTrue(validSwap is VoiceIntent.Substitute)
        assertEquals("butter", (validSwap as VoiceIntent.Substitute).ingredient)
    }

    @Test
    fun dishRecognizer_identifiesPlatedMealAndMenuTextRespectingAllergies() {
        val pasta = sampleRecipe("r_pasta", "Garlic Butter Parmesan Pasta", listOf("gluten", "dairy"), listOf("pasta", "garlic"))
        val palakPaneer = sampleRecipe("r_palak", "Silky Palak Paneer", listOf("dairy"), listOf("paneer", "spinach"))
        val chickpeaCurry = sampleRecipe("r_chole", "Dhaba-Style Chickpea Curry", emptyList(), listOf("chickpea", "tomato"))
        val catalog = listOf(pasta, palakPaneer, chickpeaCurry)

        val visualMatch = OfflineDishRecognizer.identifyDish(
            visualLabels = listOf("Spaghetti" to 0.89f),
            ocrText = "",
            catalog = catalog
        )
        assertTrue(visualMatch != null)
        assertEquals("r_pasta", visualMatch!!.matchingRecipes.first().id)

        val menuMatch = OfflineDishRecognizer.identifyDish(
            visualLabels = emptyList(),
            ocrText = "HOUSE SPECIAL: Silky Palak Paneer - Rs 280",
            catalog = catalog
        )
        assertTrue(menuMatch != null)
        assertEquals("r_palak", menuMatch!!.matchingRecipes.first().id)

        // With dairy allergy, curry search must exclude Palak Paneer and keep Chickpea Curry
        val dairyFreeCurry = OfflineDishRecognizer.matchByCategoryKey(
            categoryKey = "curry",
            catalog = catalog,
            allergies = setOf("dairy")
        )
        assertTrue(dairyFreeCurry != null)
        assertFalse(dairyFreeCurry!!.matchingRecipes.any { it.id == "r_palak" })
        assertTrue(dairyFreeCurry.matchingRecipes.any { it.id == "r_chole" })
    }

    @Test
    fun dailyKitchenPlanner_tracksLiveStockBuyNextAndRespectsDietAndAllergies() {
        val today = 20_500L
        val pantry = listOf(
            PantryItemEntity(id = 1, name = "Spinach", normalizedName = "spinach", stockLevel = "FULL", expiryEpochDay = today + 1),
            PantryItemEntity(id = 2, name = "Onion", normalizedName = "onion", stockLevel = "LOW"),
            PantryItemEntity(id = 3, name = "Tomato", normalizedName = "tomato", stockLevel = "FULL")
        )
        val shopping = listOf(
            ShoppingItemEntity(id = 1, name = "Garlic", normalizedName = "garlic", isChecked = false)
        )

        val paneerDish = sampleRecipe(
            id = "r_paneer",
            name = "Palak Paneer Bowl",
            allergens = listOf("dairy"),
            ingredients = listOf("spinach", "paneer", "onion"),
            dietaryTags = listOf("vegetarian", "high-protein"),
            protein = 28
        )
        val tofuDish = sampleRecipe(
            id = "r_tofu",
            name = "Spinach Tofu Scramble",
            allergens = emptyList(),
            ingredients = listOf("spinach", "tofu", "tomato"),
            dietaryTags = listOf("vegan", "vegetarian", "high-protein"),
            protein = 24
        )
        val tofuCurry = sampleRecipe(
            id = "r_tofu_curry",
            name = "Quick Tomato Tofu Curry",
            allergens = emptyList(),
            ingredients = listOf("tomato", "tofu", "onion"),
            dietaryTags = listOf("vegan", "vegetarian", "high-protein"),
            protein = 26
        )
        val catalog = listOf(paneerDish, tofuDish, tofuCurry)
        val prefs = UserPreferences(
            dietaryTags = setOf("vegan", "high-protein"),
            allergies = setOf("dairy"),
            dailyProteinGoal = 90
        )

        val matched = RecipeMatcherEngine.rankRecipes(catalog, pantry, prefs, prefs.dietaryTags, todayEpochDay = today)
        val pulse = DailyKitchenPlanner.buildGroceryPulse(pantry, shopping, matched, todayEpochDay = today)

        assertEquals(2, pulse.inStockCount)
        assertEquals(1, pulse.runningLowItems.size)
        assertEquals("Onion", pulse.runningLowItems.first().name)
        assertEquals(1, pulse.toBuyCount)
        // Tofu unlocks BOTH vegan high-protein dishes missing 1 ingredient!
        assertEquals("tofu", pulse.recommendedBuyNext.first().normalizedName)
        assertEquals(2, pulse.recommendedBuyNext.first().unlockedRecipesCount)

        val plan = DailyKitchenPlanner.buildDailyDietaryPlan(
            allRecipes = catalog,
            pantry = pantry,
            preferences = prefs,
            todayNutrition = DailyNutritionSummary(calories = 400, proteinGrams = 20, mealsCount = 1),
            pulse = pulse,
            todayEpochDay = today
        )
        assertTrue(plan.morningOrLightPick != null)
        assertTrue(plan.mainMealPick != null)
        // Dairy-allergy user must NEVER be suggested Palak Paneer
        assertFalse(plan.morningOrLightPick?.recipe?.id == "r_paneer")
        assertFalse(plan.mainMealPick?.recipe?.id == "r_paneer")
        assertTrue(plan.coachTip.contains("Spinach", ignoreCase = true))

        // Post-cook matcher finds only fridge items actually used in the dish
        val usedInTofuDish = DailyKitchenPlanner.findPantryItemsUsedInRecipe(tofuDish, pantry)
        assertEquals(setOf("spinach", "tomato"), usedInTofuDish.map { it.normalizedName }.toSet())
    }

    @Test
    fun imageSamplingMath_capsHighMegapixelPhotosToSafeMemoryBounds() {
        // 48 MP photo (8000x6000) capped at 1280px -> sampleSize=8 (1000x750, 64x smaller RAM!)
        assertEquals(8, ImageSamplingMath.computeInSampleSize(8000, 6000, 1280))
        // 12 MP photo (4000x3000) capped at 1280px -> sampleSize=4 (1000x750)
        assertEquals(4, ImageSamplingMath.computeInSampleSize(4000, 3000, 1280))
        // Already compact photo (800x450) capped at 1280px -> sampleSize=1
        assertEquals(1, ImageSamplingMath.computeInSampleSize(800, 450, 1280))
        // 800x450 cuisine banner capped at 640px -> sampleSize=2 (400x225 RGB_565 ~ 175 KB!)
        assertEquals(2, ImageSamplingMath.computeInSampleSize(800, 450, 640))
        // Defensive bounds
        assertEquals(1, ImageSamplingMath.computeInSampleSize(0, 0, 1280))
        // ML Kit strictly requires {0, 90, 180, 270}
        assertEquals(0, ImageSamplingMath.normalizeMlKitRotation(0))
        assertEquals(90, ImageSamplingMath.normalizeMlKitRotation(90))
        assertEquals(180, ImageSamplingMath.normalizeMlKitRotation(180))
        assertEquals(270, ImageSamplingMath.normalizeMlKitRotation(-90))
        assertEquals(0, ImageSamplingMath.normalizeMlKitRotation(360))
    }

    @Test
    fun fullCatalog412Recipes_ranksAndPlansWellUnderAnrBudget() {
        val seedFile = File("src/main/assets/recipes_seed.json")
        assertTrue("recipes_seed.json must exist", seedFile.exists())
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val seeds = json.decodeFromString<List<SeedRecipe>>(seedFile.readText())
        assertTrue("Expected 400+ recipes, got ${seeds.size}", seeds.size >= 400)

        val catalog = seeds.map { s ->
            RecipeDetail(
                id = s.id, name = s.name, description = s.description, cuisine = s.cuisine,
                difficulty = s.difficulty, prepMinutes = s.prepMinutes, cookMinutes = s.cookMinutes,
                servings = s.servings, caloriesPerServing = s.caloriesPerServing,
                proteinGrams = s.proteinGrams, carbsGrams = s.carbsGrams, fatGrams = s.fatGrams,
                dietaryTags = s.dietaryTags, allergens = s.allergens, appliances = s.appliances,
                ingredients = s.ingredients, steps = s.steps, chefTip = s.chefTip
            )
        }
        val pantry = listOf("Eggs", "Onion", "Tomato", "Garlic", "Cheese", "Spinach", "Paneer", "Rice")
            .mapIndexed { i, n ->
                PantryItemEntity(id = i.toLong() + 1, name = n, normalizedName = IngredientNormalizer.normalize(n))
            }
        val prefs = UserPreferences(dietaryTags = setOf("high-protein"), allergies = setOf("peanut"))

        // Warm-up once then measure steady-state ranking + grocery pulse + daily plan across all 412 recipes
        RecipeMatcherEngine.rankRecipes(catalog, pantry, prefs)
        val startNs = System.nanoTime()
        val ranked = RecipeMatcherEngine.rankRecipes(catalog, pantry, prefs)
        val pulse = DailyKitchenPlanner.buildGroceryPulse(pantry, emptyList(), ranked)
        val plan = DailyKitchenPlanner.buildDailyDietaryPlan(catalog, pantry, prefs, DailyNutritionSummary(), pulse)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertTrue(ranked.isNotEmpty())
        assertTrue(plan.morningOrLightPick != null)
        // Must execute in well under 250ms (previously took 6,000-15,000ms on phones!)
        assertTrue("Full 412-recipe pipeline too slow: ${elapsedMs}ms", elapsedMs < 250L)
    }

    private fun sampleRecipe(
        id: String,
        name: String,
        allergens: List<String>,
        ingredients: List<String>,
        dietaryTags: List<String> = emptyList(),
        protein: Int = 20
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
        proteinGrams = protein,
        carbsGrams = 30,
        fatGrams = 10,
        dietaryTags = dietaryTags,
        allergens = allergens,
        appliances = listOf("stovetop"),
        ingredients = ingredients.map {
            RecipeIngredient(name = it, normalizedName = it, quantity = 1.0, unit = "cup")
        },
        steps = listOf(RecipeStep("Cook everything well.")),
        chefTip = "Enjoy!"
    )
}

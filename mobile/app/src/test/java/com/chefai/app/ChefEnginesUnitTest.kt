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
import com.chefai.app.domain.scanner.ImageSamplingMath
import com.chefai.app.domain.scanner.OfflineDishRecognizer
import com.chefai.app.domain.scanner.OfflineVisionMapper
import com.chefai.app.domain.vision.QuantumRhoVisionClient
import com.chefai.app.domain.vision.ScanQuotaPolicy
import com.chefai.app.domain.vision.ScanQuotaState
import com.chefai.app.domain.vision.VisionScanApiOutcome
import com.chefai.app.domain.vision.VisionScanMode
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
    fun multimodalMerge_prefersVisionAiAndManualOverLowerTrustSources() {
        val ocr = listOf(DetectedGrocery("Tomato", DetectionSource.LABEL_OCR, 0.94f))
        val ai = listOf(DetectedGrocery("Tomato", DetectionSource.VISION_AI, 0.97f, quantityHint = "3 medium"))
        val merged = OfflineVisionMapper.mergeDetections(ocr, ai)

        assertEquals(1, merged.size)
        assertEquals(DetectionSource.VISION_AI, merged.first().source)
        assertEquals("3 medium", merged.first().quantityHint)
    }

    @Test
    fun scanQuotaPolicy_enforces3PerDay_midnightReset_adBonusCap_andProUnlimited() {
        val day1 = 20_500L
        var state = ScanQuotaState(epochDay = day1)

        assertEquals(3, state.totalRemaining(day1))
        assertTrue(state.canRunAiScan(day1))

        // Consume all 3 free daily scans
        state = state.consumeOneScan(day1).consumeOneScan(day1).consumeOneScan(day1)
        assertEquals(0, state.totalRemaining(day1))
        assertFalse(state.canRunAiScan(day1))

        // Watch 1 rewarded ad -> +3 bonus scans
        assertTrue(state.canWatchRewardedAd(day1))
        state = state.grantRewardedAdBonus(day1)
        assertEquals(3, state.totalRemaining(day1))
        assertTrue(state.canRunAiScan(day1))

        // Daily ad reward cap enforced at MAX_AD_REWARDS_PER_DAY (4)
        repeat(ScanQuotaPolicy.MAX_AD_REWARDS_PER_DAY) {
            state = state.grantRewardedAdBonus(day1)
        }
        assertFalse(state.canWatchRewardedAd(day1))

        // Midnight rollover automatically resets back to 3 fresh free scans
        val day2 = day1 + 1
        assertEquals(3, state.totalRemaining(day2))
        assertTrue(state.canWatchRewardedAd(day2))

        // Pro subscriber always has unlimited scans and never sees rewarded ads
        val pro = state.copy(isPro = true)
        assertTrue(pro.canRunAiScan(day1))
        assertEquals(Int.MAX_VALUE, pro.totalRemaining(day1))
        assertFalse(pro.canWatchRewardedAd(day1))
    }

    @Test
    fun quantumRhoVisionClient_parsesIngredientsDishAnd429QuotaResponses() {
        val ingJson = """
            {
              "ok": true,
              "mode": "ingredients",
              "modelUsed": "gemini-3.1-flash-lite",
              "quota": { "dailyLimit": 3, "usedToday": 1, "freeRemaining": 2, "bonusRemaining": 0, "remaining": 2, "quotaToken": "tok.sig" },
              "result": {
                "isFoodScene": true,
                "sceneSummary": "Two red onions on a woven mat",
                "items": [
                  { "name": "Red Onion", "quantityHint": "2 bulbs", "confidence": 98, "category": "Vegetable" },
                  { "name": "Blurry Guess", "quantityHint": "", "confidence": 40, "category": "Other" }
                ]
              }
            }
        """.trimIndent()

        val ingOutcome = QuantumRhoVisionClient.parseScanResponse(200, ingJson, VisionScanMode.INGREDIENTS)
        assertTrue(ingOutcome is VisionScanApiOutcome.IngredientsSuccess)
        val okIng = ingOutcome as VisionScanApiOutcome.IngredientsSuccess
        assertEquals(1, okIng.items.size)
        assertEquals("Red Onion", okIng.items.first().name)
        assertEquals(2, okIng.serverQuota?.freeRemaining)

        val dishJson = """
            {
              "ok": true,
              "mode": "dish",
              "modelUsed": "gemini-3.1-flash-lite",
              "result": {
                "isFoodDish": true,
                "dishName": "Dal Tadka",
                "confidence": 95,
                "cuisine": "Indian",
                "summary": "Yellow lentil curry tempered with cumin and garlic.",
                "keyIngredients": ["Lentils", "Onion", "Tomato", "Garlic", "Cumin"],
                "estimatedCalories": 290,
                "estimatedProteinGrams": 16,
                "alternateNames": ["Dal Fry"]
              }
            }
        """.trimIndent()

        val dishOutcome = QuantumRhoVisionClient.parseScanResponse(200, dishJson, VisionScanMode.DISH)
        assertTrue(dishOutcome is VisionScanApiOutcome.DishSuccess)
        assertEquals("Dal Tadka", (dishOutcome as VisionScanApiOutcome.DishSuccess).dish.dishName)

        val limitJson = """
            { "ok": false, "error": "DAILY_LIMIT_REACHED", "message": "3 free scans used today." }
        """.trimIndent()
        val limitOutcome = QuantumRhoVisionClient.parseScanResponse(429, limitJson, VisionScanMode.INGREDIENTS)
        assertTrue(limitOutcome is VisionScanApiOutcome.DailyLimitReached)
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

        // Framing-box center crop math trims outer borders cleanly
        val crop = ImageSamplingMath.computeCenterCropBounds(1000, 1000, 0.80f, 0.70f)
        assertEquals(100, crop.left)
        assertEquals(150, crop.top)
        assertEquals(800, crop.width)
        assertEquals(700, crop.height)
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

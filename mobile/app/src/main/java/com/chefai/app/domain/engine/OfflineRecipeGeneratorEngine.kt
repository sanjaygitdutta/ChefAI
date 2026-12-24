package com.chefai.app.domain.engine

import android.app.ActivityManager
import android.content.Context
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.DeviceAiTier
import com.chefai.app.data.model.IngredientCategory
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.RecipeIngredient
import com.chefai.app.data.model.RecipeStep
import java.util.UUID

/**
 * Contract for pluggable on-device AI engines.
 * Tier 1 uses [OfflineRecipeGeneratorEngine] with 0 MB extra model downloads.
 * Tier 2/3 can plug in ML Kit GenAI (Gemini Nano) or LiteRT-LM (Gemma 3n) Play AI Packs
 * without changing any UI or ViewModel code.
 */
interface OnDeviceRecipeEngine {
    fun generateFromIngredients(
        ingredients: List<String>,
        servings: Int,
        dietaryTags: Set<String>,
        persona: ChefPersona
    ): RecipeDetail
}

object DeviceHardwareInspector {
    fun detectTier(context: Context): Pair<DeviceAiTier, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = (memInfo.totalMem / (1024L * 1024L * 1024L)).coerceAtLeast(1L)
        val tier = when {
            totalRamGb >= 8L -> DeviceAiTier.TIER_3_FLAGSHIP
            totalRamGb >= 6L -> DeviceAiTier.TIER_2_AICORE
            else -> DeviceAiTier.TIER_1_LITE
        }
        return tier to totalRamGb
    }
}

/**
 * 100% offline, zero-API-cost creative recipe composer.
 * Synthesizes a structured, delicious, step-by-step recipe with timers and macro estimates
 * from any combination of ingredients in the user's fridge.
 */
object OfflineRecipeGeneratorEngine : OnDeviceRecipeEngine {

    override fun generateFromIngredients(
        ingredients: List<String>,
        servings: Int,
        dietaryTags: Set<String>,
        persona: ChefPersona
    ): RecipeDetail {
        val cleaned = ingredients
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { IngredientNormalizer.normalize(it) }

        val normalized = cleaned.map { it to IngredientNormalizer.normalize(it) }

        val proteins = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.PROTEIN }
        val veggies = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.VEGETABLE }
        val grains = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.GRAIN }
        val dairy = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.DAIRY }
        val fruits = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.FRUIT }
        val condiments = normalized.filter { IngredientNormalizer.inferCategory(it.second) == IngredientCategory.CONDIMENT }

        val hasEggs = normalized.any { it.second == "egg" }
        val hasPastaOrNoodle = normalized.any { it.second in setOf("pasta", "noodle") }
        val hasRice = normalized.any { it.second == "rice" }
        val hasOatsOrFruitOnly = (grains.any { it.second == "oats" } || fruits.isNotEmpty()) &&
            proteins.none { it.second in setOf("chicken", "salmon", "shrimp", "tuna", "paneer", "tofu") } &&
            veggies.none { it.second in setOf("onion", "garlic", "broccoli", "potato") }
        val hasSoy = normalized.any { it.second == "soy sauce" }

        val heroName = buildHeroTitle(proteins, veggies, grains, fruits, hasEggs, hasPastaOrNoodle, hasRice, hasOatsOrFruitOnly, hasSoy)

        val steps = buildSteps(
            proteins = proteins.map { it.first },
            veggies = veggies.map { it.first },
            grains = grains.map { it.first },
            dairy = dairy.map { it.first },
            fruits = fruits.map { it.first },
            condiments = condiments.map { it.first },
            hasEggs = hasEggs,
            hasPastaOrNoodle = hasPastaOrNoodle,
            hasRice = hasRice,
            hasOatsOrFruitOnly = hasOatsOrFruitOnly,
            hasSoy = hasSoy
        )

        val recipeIngredients = buildList {
            normalized.forEach { (display, norm) ->
                val (qty, unit) = estimatePortion(norm, servings)
                add(
                    RecipeIngredient(
                        name = display.replaceFirstChar { it.lowercase() },
                        normalizedName = norm,
                        quantity = qty,
                        unit = unit,
                        isStaple = false
                    )
                )
            }
            if (!hasOatsOrFruitOnly) {
                add(RecipeIngredient("cooking oil or butter", "oil", 1.5 * (servings / 2.0), "tbsp", isStaple = true))
                add(RecipeIngredient("salt & cracked black pepper", "salt", 0.5, "tsp", isStaple = true))
            } else {
                add(RecipeIngredient("pinch of cinnamon & salt", "cinnamon", 0.25, "tsp", isStaple = true))
            }
        }

        val prepMins = (4 + cleaned.size).coerceIn(5, 12)
        val cookMins = when {
            hasOatsOrFruitOnly -> 7
            hasEggs && grains.isEmpty() -> 8
            hasPastaOrNoodle -> 14
            proteins.any { it.second in setOf("chicken", "salmon") } -> 15
            else -> 12
        }

        val proteinG = (proteins.size * 18 + dairy.size * 6 + grains.size * 4).coerceIn(8, 46)
        val carbsG = (grains.size * 34 + veggies.size * 6 + fruits.size * 18).coerceIn(8, 68)
        val fatG = (10 + dairy.size * 7 + proteins.size * 4).coerceIn(6, 28)
        val calories = (proteinG * 4) + (carbsG * 4) + (fatG * 9)

        val tip = when (persona) {
            ChefPersona.WARM -> "Taste right before plating — a tiny squeeze of acid or pinch of salt makes custom fridge creations shine!"
            ChefPersona.PRO_CHEF -> "Prep and chop everything before turning on the burner. High heat + dry ingredients equals clean caramelization."
            ChefPersona.RAMSAY_PLAYFUL -> "SEASON IT PROPERLY! Taste as you go, keep that pan hot, and plate it like you actually care!"
        }

        val inferredCuisine = when {
            hasSoy -> "Asian Fusion"
            hasPastaOrNoodle && !hasSoy -> "Italian-Inspired"
            hasOatsOrFruitOnly -> "Breakfast"
            normalized.any { it.second in setOf("paneer", "lentil", "cumin", "turmeric", "garam masala") } -> "Indian-Inspired"
            else -> "Chef Aika Kitchen"
        }

        val inferredAllergens = buildSet {
            for ((_, norm) in normalized) {
                when (norm) {
                    "egg" -> add("egg")
                    "milk", "cheese", "butter", "yogurt", "paneer" -> add("dairy")
                    "peanut", "peanut butter" -> add("peanut")
                    "pasta", "noodle", "bread", "tortilla", "flour", "semolina" -> add("gluten")
                    "soy sauce", "tofu" -> add("soy")
                    "salmon", "tuna", "fish" -> add("fish")
                    "shrimp" -> add("shellfish")
                }
            }
        }.toList()

        return RecipeDetail(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = heroName,
            description = "Custom on-device recipe crafted by Chef Aika from your ${cleaned.take(4).joinToString(", ")}.",
            cuisine = inferredCuisine,
            difficulty = "Easy",
            prepMinutes = prepMins,
            cookMinutes = cookMins,
            servings = servings,
            caloriesPerServing = calories,
            proteinGrams = proteinG,
            carbsGrams = carbsG,
            fatGrams = fatG,
            dietaryTags = dietaryTags.toList(),
            allergens = inferredAllergens,
            appliances = listOf("stovetop"),
            ingredients = recipeIngredients,
            steps = steps,
            chefTip = tip,
            isFavorite = true,
            isCustomGenerated = true
        )
    }

    private fun buildHeroTitle(
        proteins: List<Pair<String, String>>,
        veggies: List<Pair<String, String>>,
        grains: List<Pair<String, String>>,
        fruits: List<Pair<String, String>>,
        hasEggs: Boolean,
        hasPastaOrNoodle: Boolean,
        hasRice: Boolean,
        hasOatsOrFruitOnly: Boolean,
        hasSoy: Boolean
    ): String {
        val lead = (proteins.firstOrNull() ?: veggies.firstOrNull() ?: fruits.firstOrNull() ?: grains.firstOrNull())
            ?.first?.replaceFirstChar { it.uppercase() } ?: "Fridge"
        val secondary = (veggies.firstOrNull { !it.first.equals(lead, ignoreCase = true) }
            ?: fruits.firstOrNull { !it.first.equals(lead, ignoreCase = true) })
            ?.first?.replaceFirstChar { it.uppercase() }

        val pairLabel = if (secondary != null) "$lead & $secondary" else lead

        return when {
            hasOatsOrFruitOnly -> "Warm $pairLabel Breakfast Bowl"
            hasPastaOrNoodle && hasSoy -> "Sizzling $pairLabel Wok Noodles"
            hasPastaOrNoodle -> "One-Pan $pairLabel Skillet Pasta"
            hasRice && hasSoy -> "Golden $pairLabel Fried Rice"
            hasRice -> "Savory $pairLabel Power Rice Bowl"
            hasEggs && veggies.isNotEmpty() -> "Chef Aika's $pairLabel Skillet Frittata"
            hasSoy -> "Crispy $pairLabel Stir-Fry"
            proteins.isNotEmpty() -> "Pan-Seared $pairLabel Skillet"
            else -> "Golden Roasted $pairLabel Medley"
        }
    }

    private fun buildSteps(
        proteins: List<String>,
        veggies: List<String>,
        grains: List<String>,
        dairy: List<String>,
        fruits: List<String>,
        condiments: List<String>,
        hasEggs: Boolean,
        hasPastaOrNoodle: Boolean,
        hasRice: Boolean,
        hasOatsOrFruitOnly: Boolean,
        hasSoy: Boolean
    ): List<RecipeStep> {
        if (hasOatsOrFruitOnly) {
            val base = grains.firstOrNull() ?: "oats"
            val topping = (fruits + dairy + condiments).joinToString(", ").ifBlank { "your toppings" }
            return listOf(
                RecipeStep("Dice or slice ${fruits.joinToString(", ").ifBlank { "your fruit" }} into bite-sized pieces."),
                RecipeStep("Simmer $base with ${dairy.firstOrNull() ?: "water"} and a pinch of salt and cinnamon over low heat until creamy.", 300, "Simmer Bowl"),
                RecipeStep("Transfer to a warm bowl, layer on $topping, and serve immediately.")
            )
        }

        val steps = mutableListOf<RecipeStep>()

        val prepTargets = (veggies + proteins).joinToString(", ").ifBlank { "your ingredients" }
        steps += RecipeStep("Wash and cut $prepTargets into even, bite-sized pieces so everything cooks at the same speed.")

        if (hasPastaOrNoodle) {
            steps += RecipeStep(
                "Boil ${grains.firstOrNull() ?: "pasta"} in generously salted water until al dente. Save half a cup of starchy cooking water before draining.",
                480,
                "Boil Pasta/Noodles"
            )
        }

        if (proteins.isNotEmpty() && !hasEggs) {
            steps += RecipeStep(
                "Heat oil in a wide skillet over medium-high heat. Season ${proteins.joinToString(", ")} with salt and pepper and sear undisturbed until golden and cooked through.",
                300,
                "Sear Protein"
            )
        }

        if (veggies.isNotEmpty()) {
            val aromatics = veggies.filter { IngredientNormalizer.normalize(it) in setOf("onion", "garlic", "ginger") }
            val otherVeggies = veggies.filterNot { it in aromatics }
            val text = if (aromatics.isNotEmpty() && otherVeggies.isNotEmpty()) {
                "Sauté ${aromatics.joinToString(", ")} until fragrant, then add ${otherVeggies.joinToString(", ")} and cook until vibrant and tender-crisp."
            } else {
                "Sauté ${veggies.joinToString(", ")} over medium-high heat with a pinch of salt until lightly caramelized and crisp-tender."
            }
            steps += RecipeStep(text, 240, "Sauté Veggies")
        }

        if (hasEggs) {
            steps += RecipeStep(
                "Whisk the eggs with salt and pepper, pour directly into the pan, and cook gently on medium-low until softly set and fluffy.",
                180,
                "Cook Eggs"
            )
        }

        val finishers = buildList {
            if (hasRice) add("cooked rice")
            if (hasPastaOrNoodle) add("drained pasta/noodles with a splash of cooking water")
            if (hasSoy) add("soy sauce around the hot pan edge")
            if (dairy.isNotEmpty()) add(dairy.joinToString(", "))
            if (condiments.isNotEmpty()) add(condiments.filterNot { it.equals("soy sauce", true) }.joinToString(", "))
        }.filter { it.isNotBlank() }

        if (finishers.isNotEmpty()) {
            steps += RecipeStep(
                "Fold in ${finishers.joinToString(", ")} and toss together for 2 minutes until glossy, cohesive, and piping hot.",
                120,
                "Bring Together"
            )
        }

        steps += RecipeStep("Taste, adjust salt and black pepper, plate warm, and enjoy your zero-waste creation!")
        return steps
    }

    private fun estimatePortion(normalized: String, servings: Int): Pair<Double, String> {
        val factor = servings / 2.0
        return when (IngredientNormalizer.inferCategory(normalized)) {
            IngredientCategory.PROTEIN -> when (normalized) {
                "egg" -> (2.0 * servings) to "pcs"
                else -> (250.0 * factor) to "g"
            }
            IngredientCategory.GRAIN -> when (normalized) {
                "bread", "tortilla" -> (2.0 * servings) to "pcs"
                "rice", "oats" -> (1.5 * factor) to "cups"
                else -> (180.0 * factor) to "g"
            }
            IngredientCategory.DAIRY -> when (normalized) {
                "butter" -> (2.0 * factor) to "tbsp"
                else -> (0.5 * factor) to "cup"
            }
            IngredientCategory.VEGETABLE -> when (normalized) {
                "garlic" -> (3.0 * factor).coerceAtLeast(2.0) to "cloves"
                "spinach", "broccoli", "cabbage" -> (1.5 * factor) to "cups"
                else -> (1.0 * factor).coerceAtLeast(1.0) to "medium"
            }
            IngredientCategory.FRUIT -> (1.0 * factor).coerceAtLeast(1.0) to "medium"
            IngredientCategory.CONDIMENT -> (2.0 * factor) to "tbsp"
            else -> (1.0 * factor) to "portion"
        }
    }
}

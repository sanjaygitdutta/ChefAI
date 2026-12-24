package com.chefai.app.domain.scanner

import com.chefai.app.data.model.RecipeDetail

data class DishCandidate(
    val label: String,
    val confidencePercent: Int,
    val isFromOcr: Boolean = false
)

data class DishRecognitionResult(
    val detectedLabel: String,
    val confidencePercent: Int,
    val isHighConfidence: Boolean,
    val sourceHint: String,
    val topCandidates: List<DishCandidate>,
    val matchingRecipes: List<RecipeDetail>
)

/**
 * 100% Offline Finished-Dish Recognizer powered by:
 * 1. Google AIY Food V1 (food_v1.tflite — 2,024 real global & Indian dish classes)
 * 2. ML Kit Text Recognition (for restaurant menus, recipe screenshots & dish cards)
 *
 * Trust-first design:
 * - Never pretends to be sure when confidence is low (< 18% rejected cleanly).
 * - Surfaces Top 3 ranked dish candidates so users can tap #2 or #3 if #1 is a close cousin.
 * - Strictly enforces the user's allergen blocklist on every returned recipe.
 */
object OfflineDishRecognizer {

    // In a 2,024-class softmax model, 0.50+ is a strong confident hit and 0.18..0.49 is a plausible top-3 match.
    const val HIGH_FOOD_V1_CONFIDENCE = 0.50f
    const val MIN_FOOD_V1_CONFIDENCE = 0.18f

    private val dishKeywordFamilies: Map<String, List<String>> = mapOf(
        // Indian classics (all present in Google food_v1 2,024 classes)
        "biryani" to listOf("biryani", "pulao", "fried rice", "rice"),
        "pulao" to listOf("pulao", "biryani", "rice"),
        "paneer" to listOf("paneer", "palak", "tikka", "masala", "curry"),
        "palak" to listOf("palak", "spinach", "paneer", "curry"),
        "butter chicken" to listOf("butter chicken", "tikka", "masala", "chicken", "curry"),
        "tandoori" to listOf("tandoori", "tikka", "chicken", "paneer"),
        "tikka" to listOf("tikka", "tandoori", "masala", "paneer", "chicken"),
        "dal" to listOf("dal", "lentil", "tadka", "curry", "khichdi"),
        "chole" to listOf("chole", "chickpea", "chana", "curry", "masala"),
        "chana" to listOf("chana", "chickpea", "chole", "curry"),
        "rajma" to listOf("rajma", "bean", "curry"),
        "paratha" to listOf("paratha", "flatbread", "aloo", "roti", "wrap"),
        "roti" to listOf("roti", "paratha", "flatbread", "wrap"),
        "naan" to listOf("flatbread", "paratha", "garlic", "curry"),
        "samosa" to listOf("samosa", "aloo", "potato", "chaat", "tikki"),
        "idli" to listOf("idli", "sambar", "chutney", "uttapam", "upma"),
        "dosa" to listOf("dosa", "uttapam", "chilla", "crepe", "pancake"),
        "poha" to listOf("poha", "upma", "rice"),
        "khichdi" to listOf("khichdi", "dal", "rice", "porridge"),
        "curry" to listOf("curry", "masala", "paneer", "dal", "chole", "chicken"),
        "masala" to listOf("masala", "curry", "tikka", "paneer", "chana"),
        "korma" to listOf("korma", "curry", "masala", "chicken"),
        "vindaloo" to listOf("curry", "spicy", "chicken", "potato"),
        "lassi" to listOf("lassi", "smoothie", "yogurt", "mango"),
        "raita" to listOf("raita", "yogurt", "cucumber", "salad"),

        // Italian & Pasta
        "pizza" to listOf("pizza", "flatbread", "quesadilla", "toast"),
        "pasta" to listOf("pasta", "spaghetti", "penne", "macaroni", "carbonara", "arrabbiata"),
        "spaghetti" to listOf("spaghetti", "pasta", "aglio", "arrabbiata", "carbonara"),
        "macaroni" to listOf("macaroni", "mac", "cheese", "pasta"),
        "carbonara" to listOf("carbonara", "pasta", "spaghetti", "parmesan"),
        "lasagna" to listOf("pasta", "baked", "cheese", "tomato"),
        "risotto" to listOf("risotto", "mushroom", "rice"),
        "bruschetta" to listOf("bruschetta", "toast", "tomato", "garlic"),

        // Asian & Bowls
        "noodle" to listOf("noodle", "ramen", "hakka", "pad thai", "stir-fry"),
        "ramen" to listOf("ramen", "noodle", "soup", "miso"),
        "pho" to listOf("soup", "noodle", "broth", "ramen"),
        "pad thai" to listOf("pad thai", "noodle", "peanut", "stir-fry"),
        "fried rice" to listOf("fried rice", "rice", "pulao", "stir-fry"),
        "rice" to listOf("rice", "pulao", "biryani", "fried rice", "bowl"),
        "stir" to listOf("stir-fry", "wok", "noodle", "fried rice"),
        "teriyaki" to listOf("teriyaki", "glazed", "soy", "chicken", "salmon", "tofu"),
        "miso" to listOf("miso", "soup", "tofu", "ramen"),
        "dumpling" to listOf("noodle", "soup", "stir-fry", "ginger"),

        // Breakfast & Eggs
        "omelette" to listOf("omelette", "frittata", "bhurji", "scramble", "shakshuka", "egg"),
        "omelet" to listOf("omelette", "frittata", "bhurji", "scramble", "egg"),
        "scrambled" to listOf("scramble", "bhurji", "omelette", "egg"),
        "shakshuka" to listOf("shakshuka", "egg", "tomato", "skillet"),
        "egg" to listOf("egg", "omelette", "frittata", "shakshuka", "bhurji"),
        "pancake" to listOf("pancake", "chilla", "uttapam", "cheela", "french toast"),
        "waffle" to listOf("pancake", "french toast", "chilla"),
        "french toast" to listOf("french toast", "toast", "pancake"),
        "oatmeal" to listOf("oats", "oatmeal", "porridge", "overnight"),
        "porridge" to listOf("oats", "porridge", "khichdi", "upma"),

        // Sandwiches, Wraps & Mexican
        "sandwich" to listOf("sandwich", "melt", "grilled cheese", "toast", "bruschetta"),
        "burger" to listOf("sandwich", "cutlet", "patties", "wrap", "tikki"),
        "toast" to listOf("toast", "bruschetta", "sandwich", "avocado"),
        "taco" to listOf("taco", "fajita", "quesadilla", "burrito"),
        "burrito" to listOf("burrito", "wrap", "roll", "quesadilla", "bowl"),
        "quesadilla" to listOf("quesadilla", "taco", "flatbread", "cheese"),
        "wrap" to listOf("wrap", "roll", "burrito", "quesadilla", "paratha"),
        "fajita" to listOf("fajita", "taco", "pepper", "skillet"),
        "guacamole" to listOf("guacamole", "avocado", "toast", "taco"),

        // Proteins, Salads, Soups & Sides
        "soup" to listOf("soup", "broth", "chowder", "minestrone", "stew", "dal"),
        "stew" to listOf("stew", "curry", "soup", "chili", "dal"),
        "chili" to listOf("chili", "bean", "stew", "spicy"),
        "salad" to listOf("salad", "slaw", "chaat", "raita", "kosambari"),
        "chicken" to listOf("chicken", "tandoori", "butter chicken", "tikka", "fajita"),
        "salmon" to listOf("salmon", "fish", "seared", "garlic"),
        "fish" to listOf("fish", "salmon", "tuna"),
        "shrimp" to listOf("shrimp", "prawn", "garlic"),
        "prawn" to listOf("shrimp", "prawn", "garlic"),
        "tofu" to listOf("tofu", "paneer", "stir-fry"),
        "potato" to listOf("potato", "aloo", "fries", "wedges", "hash", "rosti"),
        "fries" to listOf("fries", "wedges", "potato", "aloo"),
        "hummus" to listOf("hummus", "chickpea", "bowl", "wrap"),
        "falafel" to listOf("chickpea", "wrap", "bowl", "salad"),

        // Sweets & Drinks
        "cake" to listOf("cake", "crisp", "mousse", "chocolate", "mug"),
        "brownie" to listOf("chocolate", "cocoa", "cake", "mousse", "bites"),
        "pie" to listOf("crisp", "apple", "cake", "dessert"),
        "pudding" to listOf("pudding", "chia", "mousse", "parfait", "kheer"),
        "chocolate" to listOf("chocolate", "cocoa", "mousse", "cake", "bark"),
        "ice cream" to listOf("nice cream", "sorbet", "bark", "smoothie"),
        "smoothie" to listOf("smoothie", "lassi", "shake", "parfait"),
        "yogurt" to listOf("yogurt", "parfait", "raita", "lassi"),
        "dessert" to listOf("cake", "crisp", "nice cream", "mousse", "parfait", "bark")
    )

    private val stopWords = setOf(
        "with", "style", "quick", "easy", "minute", "homestyle", "dish", "food",
        "fresh", "roasted", "grilled", "baked", "fried", "crispy", "creamy", "spicy",
        "classic", "traditional", "homemade", "sweet", "sour", "sauce", "cream"
    )

    val quickDishCategories: List<Pair<String, String>> = listOf(
        "Curry & Masala" to "curry",
        "Paneer Dish" to "paneer",
        "Biryani / Rice" to "biryani",
        "Pasta" to "pasta",
        "Noodles / Ramen" to "noodle",
        "Omelette / Eggs" to "omelette",
        "Salad" to "salad",
        "Soup / Dal" to "soup",
        "Wraps & Tacos" to "wrap",
        "Sandwich / Toast" to "sandwich",
        "Pancakes" to "pancake",
        "Dessert / Smoothie" to "dessert"
    )

    fun identifyDish(
        visualLabels: List<Pair<String, Float>>,
        ocrText: String,
        catalog: List<RecipeDetail>,
        allergies: Set<String> = emptySet(),
        maxResults: Int = 6
    ): DishRecognitionResult? {
        val safeCatalog = filterByAllergies(catalog, allergies)
        if (safeCatalog.isEmpty()) return null

        val cleanedOcr = ocrText.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
        val ocrTokens = cleanedOcr.split(Regex("\\s+")).filter { it.length >= 4 && it !in stopWords }.toSet()

        // Step 1: Collect clean visual candidates from Google food_v1 (2,024 classes)
        val cleanVisuals = visualLabels
            .filter { (label, conf) ->
                conf >= MIN_FOOD_V1_CONFIDENCE &&
                    label.isNotBlank() &&
                    !label.startsWith("/") &&
                    !label.equals("__background__", ignoreCase = true)
            }
            .sortedByDescending { it.second }
            .distinctBy { it.first.lowercase().trim() }

        // Step 2: Check strong Menu / Recipe Title OCR match directly against our 412 recipes
        val ocrBestRecipe = if (ocrTokens.isNotEmpty()) {
            safeCatalog.mapNotNull { recipe ->
                val titleWords = extractKeywords(recipe.name)
                val hits = titleWords.count { it in ocrTokens }
                when {
                    hits >= 2 -> recipe to (120.0 + hits * 25.0)
                    hits == 1 && titleWords.size == 1 -> recipe to 95.0
                    else -> null
                }
            }.maxByOrNull { it.second }
        } else null

        val ocrDishFamilyHit = if (cleanedOcr.isNotBlank()) {
            dishKeywordFamilies.keys
                .sortedByDescending { it.length }
                .firstOrNull { key ->
                    key.length >= 4 && Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(cleanedOcr)
                }
        } else null

        // Build honest Top-3 candidate list
        val candidates = mutableListOf<DishCandidate>()
        if (ocrBestRecipe != null) {
            candidates += DishCandidate(
                label = ocrBestRecipe.first.name,
                confidencePercent = 95,
                isFromOcr = true
            )
        } else if (ocrDishFamilyHit != null) {
            candidates += DishCandidate(
                label = ocrDishFamilyHit.split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
                confidencePercent = 88,
                isFromOcr = true
            )
        }

        cleanVisuals.take(3).forEach { (label, conf) ->
            val pct = (conf * 100f).toInt().coerceIn(18, 99)
            if (candidates.none { it.label.equals(label, ignoreCase = true) }) {
                candidates += DishCandidate(
                    label = formatDishName(label),
                    confidencePercent = pct,
                    isFromOcr = false
                )
            }
        }

        val topCandidates = candidates.take(3)
        if (topCandidates.isEmpty()) return null

        val primary = topCandidates.first()
        val matching = rankRecipesForDishName(
            dishQuery = primary.label,
            extraOcrTokens = ocrTokens,
            safeCatalog = safeCatalog,
            maxResults = maxResults
        )

        val isHigh = primary.isFromOcr || primary.confidencePercent >= (HIGH_FOOD_V1_CONFIDENCE * 100).toInt()
        val sourceHint = when {
            primary.isFromOcr -> "Matched from Menu / Text"
            isHigh -> "Food AI (2,024-Dish Model)"
            else -> "Best Match — Tap Below to Confirm"
        }

        return DishRecognitionResult(
            detectedLabel = primary.label,
            confidencePercent = primary.confidencePercent,
            isHighConfidence = isHigh,
            sourceHint = sourceHint,
            topCandidates = topCandidates,
            matchingRecipes = matching
        )
    }

    /**
     * Re-ranks recipes when the user taps an alternate Top-3 candidate chip or a Quick Dish Style.
     */
    fun selectCandidate(
        candidateLabel: String,
        confidencePercent: Int,
        existingCandidates: List<DishCandidate>,
        catalog: List<RecipeDetail>,
        allergies: Set<String> = emptySet(),
        maxResults: Int = 6
    ): DishRecognitionResult? {
        val safeCatalog = filterByAllergies(catalog, allergies)
        if (safeCatalog.isEmpty()) return null

        val matching = rankRecipesForDishName(
            dishQuery = candidateLabel,
            extraOcrTokens = emptySet(),
            safeCatalog = safeCatalog,
            maxResults = maxResults
        )
        return DishRecognitionResult(
            detectedLabel = candidateLabel,
            confidencePercent = confidencePercent,
            isHighConfidence = true,
            sourceHint = "Confirmed Dish Selection",
            topCandidates = existingCandidates,
            matchingRecipes = matching
        )
    }

    fun matchByCategoryKey(
        categoryKey: String,
        catalog: List<RecipeDetail>,
        allergies: Set<String> = emptySet(),
        maxResults: Int = 8
    ): DishRecognitionResult? {
        val label = quickDishCategories.firstOrNull { it.second == categoryKey }?.first
            ?: formatDishName(categoryKey)
        val safeCatalog = filterByAllergies(catalog, allergies)
        if (safeCatalog.isEmpty()) return null
        val matching = rankRecipesForDishName(
            dishQuery = categoryKey,
            extraOcrTokens = emptySet(),
            safeCatalog = safeCatalog,
            maxResults = maxResults
        )
        if (matching.isEmpty()) return null
        return DishRecognitionResult(
            detectedLabel = label,
            confidencePercent = 100,
            isHighConfidence = true,
            sourceHint = "Selected Dish Category",
            topCandidates = listOf(DishCandidate(label, 100, isFromOcr = false)),
            matchingRecipes = matching
        )
    }

    private fun rankRecipesForDishName(
        dishQuery: String,
        extraOcrTokens: Set<String>,
        safeCatalog: List<RecipeDetail>,
        maxResults: Int
    ): List<RecipeDetail> {
        val lowerQuery = dishQuery.lowercase().trim()
        val queryTokens = extractKeywords(lowerQuery)

        // Gather expanded culinary family keywords for any dish family present in the query
        val familyWeights = mutableMapOf<String, Double>()
        for ((_, regex, related) in compiledFamilyMatchers) {
            if (regex.containsMatchIn(lowerQuery)) {
                related.forEachIndexed { idx, kw ->
                    val w = if (idx == 0) 42.0 else 22.0
                    familyWeights[kw] = (familyWeights[kw] ?: 0.0) + w
                }
            }
        }

        val scored = safeCatalog.mapNotNull { recipe ->
            val titleLower = recipe.name.lowercase()
            val descLower = recipe.description.lowercase()
            val cuisineLower = recipe.cuisine.lowercase()
            val titleTokens = extractKeywords(titleLower)
            var score = 0.0

            // Exact substring match of the full dish name
            if (lowerQuery.length >= 4 && titleLower.contains(lowerQuery)) {
                score += 140.0
            }

            // Direct token matches between food_v1 dish name and recipe title / ingredients
            for (token in queryTokens) {
                when {
                    token in titleTokens -> score += 55.0
                    titleLower.contains(token) -> score += 35.0
                    recipe.ingredients.any { it.normalizedName.contains(token) } -> score += 20.0
                    descLower.contains(token) -> score += 12.0
                }
            }

            // Bonus from OCR menu text tokens
            if (extraOcrTokens.isNotEmpty()) {
                val ocrHits = titleTokens.count { it in extraOcrTokens }
                if (ocrHits >= 2) score += 110.0 + ocrHits * 20.0
                else if (ocrHits == 1) score += 28.0
            }

            // Culinary family weights (e.g. "Hyderabadi biryani" -> biryani/pulao/rice)
            for ((kw, weight) in familyWeights) {
                when {
                    titleLower.contains(kw) -> score += weight * 1.35
                    descLower.contains(kw) || cuisineLower.contains(kw) -> score += weight * 0.55
                    recipe.ingredients.any { it.normalizedName.contains(kw) } -> score += weight * 0.35
                }
            }

            if (score >= 18.0) recipe to score else null
        }
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }

        return scored
    }

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val compiledFamilyMatchers: List<Triple<String, Regex, List<String>>> by lazy {
        dishKeywordFamilies.entries
            .sortedByDescending { it.key.length }
            .map { (k, related) -> Triple(k, Regex("\\b${Regex.escape(k)}"), related) }
    }

    private fun extractKeywords(text: String): Set<String> =
        text.lowercase()
            .replace(NON_ALNUM_REGEX, " ")
            .split(MULTI_SPACE_REGEX)
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()

    private fun formatDishName(raw: String): String =
        raw.trim()
            .split(MULTI_SPACE_REGEX)
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

    private fun filterByAllergies(catalog: List<RecipeDetail>, allergies: Set<String>): List<RecipeDetail> {
        val cleaned = allergies.map { it.lowercase().trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleaned.isEmpty()) return catalog
        val patterns = cleaned.associateWith { Regex("\\b${Regex.escape(it)}s?\\b") }
        return catalog.filter { recipe ->
            val recipeAllergens = recipe.allergens.map { it.lowercase() }.toSet()
            cleaned.none { allergy ->
                recipeAllergens.contains(allergy) ||
                    recipe.ingredients.any { patterns.getValue(allergy).containsMatchIn(it.normalizedName.lowercase()) }
            }
        }
    }
}

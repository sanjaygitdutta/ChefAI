package com.chefai.app.domain.scanner

import com.chefai.app.domain.engine.IngredientNormalizer

enum class DetectionSource(val badge: String) {
    MANUAL("Typed"),
    BARCODE_MEMORY("Saved Barcode"),
    LABEL_OCR("Label OCR"),
    VISUAL_AI("Produce AI"),
    BARCODE_NEW("New Barcode")
}

data class DetectedGrocery(
    val name: String,
    val source: DetectionSource,
    val confidence: Float = 1.0f,
    val barcode: String? = null
) {
    val confidencePercent: Int
        get() = (confidence * 100f).toInt().coerceIn(1, 100)
}

/**
 * Two-tier honest scan result designed to protect user trust:
 * - [confidentItems]: high-certainty matches (OCR printed labels or >= 68% exact visual produce)
 *   that are safe to pre-select.
 * - [possibleMatches]: medium-certainty visual matches (35%..67%) shown unchecked as
 *   "Not 100% sure — tap if this is right" so the app never pretends to know.
 * - [sawUnreadablePackage]: true when the camera saw a box/carton/bottle/packet with no readable text,
 *   prompting the user to turn the printed label toward the lens instead of making a fake guess.
 */
data class VisualScanOutcome(
    val confidentItems: List<DetectedGrocery>,
    val possibleMatches: List<DetectedGrocery>,
    val sawUnreadablePackage: Boolean = false
)

/**
 * High-trust multimodal on-device grocery mapper combining:
 * 1. ML Kit Offline Text Recognition (OCR) for cartons, jars, spice packets & grocery receipts
 * 2. Google EfficientNet-Lite0 INT8 (produce_v1.tflite) for EXACT unambiguous produce classes only
 * 3. ML Kit Offline Barcode Scanning + Room persistent barcode memory
 *
 * Trust rule: NEVER map vague broad categories ("meat", "dairy", "citrus", "leafy vegetable",
 * "baked goods", "seafood") to specific ingredients. Accuracy and honesty come first.
 */
object OfflineVisionMapper {

    const val HIGH_VISUAL_CONFIDENCE = 0.68f
    const val POSSIBLE_VISUAL_CONFIDENCE = 0.35f

    // Longest-match-first dictionary for OCR package/label/receipt scanning
    private val ocrKeywordToIngredient: List<Pair<String, String>> = listOf(
        // Multi-word terms first so they win over substrings
        "peanut butter" to "Peanut Butter",
        "coconut milk" to "Coconut Milk",
        "greek yogurt" to "Yogurt",
        "cottage cheese" to "Paneer",
        "sweet potato" to "Sweet Potato",
        "bell pepper" to "Bell Pepper",
        "green peas" to "Green Peas",
        "sweet corn" to "Sweet Corn",
        "chickpea flour" to "Chickpea Flour",
        "gram flour" to "Chickpea Flour",
        "flattened rice" to "Poha",
        "rolled oats" to "Oats",
        "instant oats" to "Oats",
        "steel cut oats" to "Oats",
        "chia seeds" to "Chia Seeds",
        "black beans" to "Black Beans",
        "kidney beans" to "Black Beans",
        "garbanzo beans" to "Chickpeas",
        "soy sauce" to "Soy Sauce",
        "olive oil" to "Olive Oil",
        "cocoa powder" to "Cocoa",
        "dark chocolate" to "Cocoa",
        "garam masala" to "Garam Masala",
        "basmati rice" to "Rice",
        "brown rice" to "Rice",
        "jasmine rice" to "Rice",
        "whole wheat" to "Flour",
        "wheat flour" to "Flour",
        "all purpose flour" to "Flour",
        "chicken breast" to "Chicken",
        "chicken thigh" to "Chicken",
        "firm tofu" to "Tofu",
        "silken tofu" to "Tofu",
        "malai paneer" to "Paneer",
        "fresh paneer" to "Paneer",
        "cheddar cheese" to "Cheese",
        "mozzarella cheese" to "Cheese",
        "parmesan cheese" to "Cheese",
        "feta cheese" to "Cheese",
        "almond milk" to "Milk",
        "oat milk" to "Milk",
        "whole milk" to "Milk",
        "toned milk" to "Milk",
        "skimmed milk" to "Milk",
        "hakka noodles" to "Noodles",
        "egg noodles" to "Noodles",
        "ramen noodles" to "Noodles",
        "mixed berries" to "Berries",

        // Single-word grocery labels (global + Indian pantry)
        "paneer" to "Paneer",
        "dahi" to "Yogurt",
        "curd" to "Yogurt",
        "yogurt" to "Yogurt",
        "yoghurt" to "Yogurt",
        "tofu" to "Tofu",
        "milk" to "Milk",
        "cheese" to "Cheese",
        "cheddar" to "Cheese",
        "mozzarella" to "Cheese",
        "parmesan" to "Cheese",
        "butter" to "Butter",
        "ghee" to "Butter",
        "eggs" to "Eggs",
        "egg" to "Eggs",
        "chicken" to "Chicken",
        "salmon" to "Salmon",
        "tuna" to "Tuna",
        "shrimp" to "Shrimp",
        "prawns" to "Shrimp",
        "fish" to "Fish",
        "chickpeas" to "Chickpeas",
        "chole" to "Chickpeas",
        "chana" to "Chickpeas",
        "rajma" to "Black Beans",
        "lentils" to "Lentils",
        "masoor" to "Lentils",
        "moong" to "Lentils",
        "toor" to "Lentils",
        "dal" to "Lentils",
        "besan" to "Chickpea Flour",
        "poha" to "Poha",
        "rava" to "Semolina",
        "suji" to "Semolina",
        "sooji" to "Semolina",
        "semolina" to "Semolina",
        "quinoa" to "Quinoa",
        "oats" to "Oats",
        "oatmeal" to "Oats",
        "spaghetti" to "Pasta",
        "penne" to "Pasta",
        "macaroni" to "Pasta",
        "fusilli" to "Pasta",
        "pasta" to "Pasta",
        "noodles" to "Noodles",
        "ramen" to "Noodles",
        "basmati" to "Rice",
        "rice" to "Rice",
        "bread" to "Bread",
        "sourdough" to "Bread",
        "tortilla" to "Tortilla",
        "tortillas" to "Tortilla",
        "wraps" to "Tortilla",
        "roti" to "Tortilla",
        "atta" to "Flour",
        "maida" to "Flour",
        "flour" to "Flour",
        "tomato" to "Tomato",
        "tomatoes" to "Tomato",
        "onion" to "Onion",
        "onions" to "Onion",
        "garlic" to "Garlic",
        "potato" to "Potato",
        "potatoes" to "Potato",
        "spinach" to "Spinach",
        "palak" to "Spinach",
        "broccoli" to "Broccoli",
        "cauliflower" to "Cauliflower",
        "gobhi" to "Cauliflower",
        "carrot" to "Carrot",
        "carrots" to "Carrot",
        "mushroom" to "Mushroom",
        "mushrooms" to "Mushroom",
        "cabbage" to "Cabbage",
        "cucumber" to "Cucumber",
        "zucchini" to "Zucchini",
        "okra" to "Okra",
        "bhindi" to "Okra",
        "eggplant" to "Eggplant",
        "brinjal" to "Eggplant",
        "beetroot" to "Beetroot",
        "avocado" to "Avocado",
        "capsicum" to "Bell Pepper",
        "peas" to "Green Peas",
        "matar" to "Green Peas",
        "corn" to "Sweet Corn",
        "banana" to "Banana",
        "apple" to "Apple",
        "orange" to "Orange",
        "mango" to "Mango",
        "lemon" to "Lemon",
        "lime" to "Lemon",
        "pineapple" to "Pineapple",
        "pomegranate" to "Pomegranate",
        "strawberry" to "Berries",
        "blueberry" to "Berries",
        "berries" to "Berries",
        "peanuts" to "Peanuts",
        "honey" to "Honey",
        "cocoa" to "Cocoa",
        "turmeric" to "Turmeric",
        "haldi" to "Turmeric",
        "cumin" to "Cumin",
        "jeera" to "Cumin",
        "coriander" to "Coriander",
        "cilantro" to "Coriander",
        "cinnamon" to "Cinnamon",
        "paprika" to "Paprika",
        "oregano" to "Oregano"
    )

    // Lines containing allergen disclaimers, nutrition tables, or storage blurbs must NOT create detections
    private val noiseLinePatterns = listOf(
        "may contain",
        "traces of",
        "allergen",
        "contains milk",
        "contains soy",
        "contains wheat",
        "contains egg",
        "contains nuts",
        "contains peanut",
        "contains gluten",
        "processed in a facility",
        "manufactured in a",
        "nutrition facts",
        "nutritional information",
        "daily value",
        "serving size",
        "emulsifier",
        "preservative",
        "acidity regulator",
        "best before",
        "use by",
        "keep refrigerated",
        "store in a cool"
    )

    /**
     * Exact-match-only map for Google EfficientNet-Lite0 (produce_v1.tflite) & exact food labels.
     *
     * STRICT TRUST POLICY:
     * - Exact key equality ONLY (never substring matching, so "sea cucumber" never becomes "Cucumber"
     *   and "cabbage butterfly" never becomes "Cabbage").
     * - ZERO vague broad guesses ("meat", "dairy", "citrus", "leafy vegetable", "baked goods",
     *   "poultry", "seafood", "legume", "vegetable", "fruit") are mapped here.
     */
    private val exactVisualToIngredient: Map<String, String> = mapOf(
        // Exact Google EfficientNet-Lite0 ImageNet produce & grocery classes
        "broccoli" to "Broccoli",
        "cauliflower" to "Cauliflower",
        "head cabbage" to "Cabbage",
        "cabbage" to "Cabbage",
        "zucchini" to "Zucchini",
        "cucumber" to "Cucumber",
        "bell pepper" to "Bell Pepper",
        "mushroom" to "Mushroom",
        "hen-of-the-woods" to "Mushroom",
        "granny smith" to "Apple",
        "apple" to "Apple",
        "strawberry" to "Berries",
        "orange" to "Orange",
        "lemon" to "Lemon",
        "banana" to "Banana",
        "pineapple" to "Pineapple",
        "pomegranate" to "Pomegranate",
        "fig" to "Fig",
        "jackfruit" to "Jackfruit",
        "corn" to "Sweet Corn",
        "french loaf" to "Bread",
        "bagel" to "Bread",
        "bread" to "Bread",
        "guacamole" to "Avocado",
        "avocado" to "Avocado",
        "mashed potato" to "Potato",
        "potato" to "Potato",
        "sweet potato" to "Sweet Potato",
        "butternut squash" to "Squash",
        "acorn squash" to "Squash",
        "spaghetti squash" to "Squash",
        "artichoke" to "Artichoke",

        // Exact unambiguous produce labels (never broad categories)
        "tomato" to "Tomato",
        "cherry tomato" to "Tomato",
        "onion" to "Onion",
        "red onion" to "Onion",
        "garlic" to "Garlic",
        "carrot" to "Carrot",
        "spinach" to "Spinach",
        "eggplant" to "Eggplant",
        "okra" to "Okra",
        "beetroot" to "Beetroot",
        "mango" to "Mango",
        "lime" to "Lemon",
        "blueberry" to "Berries",
        "egg" to "Eggs",
        "eggs" to "Eggs",
        "paneer" to "Paneer",
        "tofu" to "Tofu",
        "cheese" to "Cheese",
        "butter" to "Butter",
        "yogurt" to "Yogurt",
        "milk" to "Milk",
        "chicken" to "Chicken",
        "salmon" to "Salmon",
        "shrimp" to "Shrimp",
        "pasta" to "Pasta",
        "spaghetti" to "Pasta",
        "noodles" to "Noodles",
        "rice" to "Rice",
        "oats" to "Oats",
        "peanuts" to "Peanuts",
        "honey" to "Honey"
    )

    // Container classes from EfficientNet-Lite0 that indicate a packaged product needing front-label OCR
    private val packageContainerLabels = setOf(
        "carton", "packet", "water bottle", "pop bottle", "wine bottle", "beer bottle",
        "milk can", "pill bottle", "plastic bag", "grocery bag", "packaging", "box", "jar", "bottle"
    )

    // Pre-compiled OCR word-boundary matchers (zero per-scan Regex allocations)
    private val compiledOcrMatchers: List<Pair<Regex, String>> by lazy {
        ocrKeywordToIngredient.map { (kw, display) ->
            Regex("\\b${Regex.escape(kw)}\\b") to display
        }
    }

    /**
     * Extracts real grocery ingredients from on-device OCR text printed on packages, bottles, or receipts.
     */
    fun extractIngredientsFromOcrText(rawOcrText: String): List<DetectedGrocery> {
        if (rawOcrText.isBlank()) return emptyList()

        val cleanedLines = rawOcrText
            .lines()
            .map { it.lowercase().trim() }
            .filter { line ->
                line.length >= 3 && noiseLinePatterns.none { noise -> line.contains(noise) }
            }

        if (cleanedLines.isEmpty()) return emptyList()
        val combinedText = cleanedLines.joinToString(" | ")

        val found = linkedMapOf<String, DetectedGrocery>()
        for ((regex, displayName) in compiledOcrMatchers) {
            if (regex.containsMatchIn(combinedText)) {
                val norm = IngredientNormalizer.normalize(displayName)
                if (norm !in found) {
                    found[norm] = DetectedGrocery(
                        name = displayName,
                        source = DetectionSource.LABEL_OCR,
                        confidence = 0.94f
                    )
                }
            }
        }
        return found.values.toList()
    }

    /**
     * Backward-compatible high-confidence visual mapper returning plain ingredient names.
     */
    fun mapImageLabels(
        labels: List<Pair<String, Float>>,
        minConfidence: Float = HIGH_VISUAL_CONFIDENCE
    ): List<String> = mapVisualDetections(labels, minConfidence).map { it.name }

    /**
     * Maps ONLY exact unambiguous visual produce labels above [minConfidence].
     */
    fun mapVisualDetections(
        labels: List<Pair<String, Float>>,
        minConfidence: Float = HIGH_VISUAL_CONFIDENCE
    ): List<DetectedGrocery> {
        val detected = linkedMapOf<String, DetectedGrocery>()
        for ((rawLabel, confidence) in labels) {
            if (confidence < minConfidence) continue
            val lower = rawLabel.lowercase().trim()
            val mapped = exactVisualToIngredient[lower] ?: continue

            val norm = IngredientNormalizer.normalize(mapped)
            val existing = detected[norm]
            if (existing == null || confidence > existing.confidence) {
                detected[norm] = DetectedGrocery(
                    name = mapped,
                    source = DetectionSource.VISUAL_AI,
                    confidence = confidence
                )
            }
        }
        return detected.values.sortedByDescending { it.confidence }
    }

    /**
     * Runs our full two-tier trust-first evaluation combining OCR + exact visual produce AI.
     */
    fun analyzeFridgeScan(
        rawOcrText: String,
        visualLabels: List<Pair<String, Float>>
    ): VisualScanOutcome {
        val ocrItems = extractIngredientsFromOcrText(rawOcrText)
        val highVisual = mapVisualDetections(visualLabels, HIGH_VISUAL_CONFIDENCE)
        val confident = mergeDetections(ocrItems, highVisual)
        val confidentKeys = confident.map { IngredientNormalizer.normalize(it.name) }.toSet()

        val possible = mapVisualDetections(visualLabels, POSSIBLE_VISUAL_CONFIDENCE)
            .filter { item ->
                item.confidence < HIGH_VISUAL_CONFIDENCE &&
                    IngredientNormalizer.normalize(item.name) !in confidentKeys
            }
            .take(3)

        val sawContainer = visualLabels.any { (label, conf) ->
            conf >= 0.30f && label.lowercase().trim() in packageContainerLabels
        }

        return VisualScanOutcome(
            confidentItems = confident,
            possibleMatches = possible,
            sawUnreadablePackage = confident.isEmpty() && possible.isEmpty() && sawContainer
        )
    }

    /**
     * Merges OCR, Visual AI, and Barcode results, preferring highest-reliability source per ingredient.
     */
    fun mergeDetections(vararg groups: List<DetectedGrocery>): List<DetectedGrocery> {
        val priority = mapOf(
            DetectionSource.MANUAL to 5,
            DetectionSource.BARCODE_MEMORY to 4,
            DetectionSource.LABEL_OCR to 3,
            DetectionSource.VISUAL_AI to 2,
            DetectionSource.BARCODE_NEW to 1
        )
        val merged = linkedMapOf<String, DetectedGrocery>()
        for (group in groups) {
            for (item in group) {
                val key = item.barcode ?: IngredientNormalizer.normalize(item.name)
                val existing = merged[key]
                if (existing == null || (priority[item.source] ?: 0) > (priority[existing.source] ?: 0)) {
                    merged[key] = item
                }
            }
        }
        return merged.values.toList()
    }

    fun describeBarcode(rawValue: String): String {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) return "Packaged Item"
        return when {
            trimmed.startsWith("890") -> "Pantry Pack ($trimmed)"
            else -> "Scanned Item ($trimmed)"
        }
    }

    fun deduplicateWithPantry(candidates: List<String>): List<String> =
        candidates.distinctBy { IngredientNormalizer.normalize(it) }
}

package com.chefai.app.domain.scanner

import com.chefai.app.domain.engine.IngredientNormalizer

enum class DetectionSource(val badge: String) {
    MANUAL("Typed"),
    VISION_AI("Chef Aika AI"),
    BARCODE_MEMORY("Saved Barcode"),
    LABEL_OCR("Offline OCR"),
    BARCODE_NEW("New Barcode")
}

data class DetectedGrocery(
    val name: String,
    val source: DetectionSource,
    val confidence: Float = 1.0f,
    val quantityHint: String = "",
    val barcode: String? = null
) {
    val confidencePercent: Int
        get() = (confidence * 100f).toInt().coerceIn(1, 100)
}

/**
 * High-trust grocery mapper combining:
 * 1. QuantumRho Vision AI (Gemini 3.1 Flash-Lite) for raw produce, open fridges & cooked dishes
 * 2. ML Kit Offline Text Recognition (OCR) for cartons, jars, spice packets & grocery receipts (100% free & offline)
 * 3. ML Kit Offline Barcode Scanning + Room persistent barcode memory (100% free & offline)
 *
 * Trust rule: NEVER guess raw produce with tiny ImageNet classifiers. Only report high-confidence detections.
 */
object OfflineVisionMapper {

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
     * Merges Manual, Vision AI, Offline Label/Receipt OCR, and Barcode results,
     * preferring highest-reliability source per normalized ingredient.
     */
    fun mergeDetections(vararg groups: List<DetectedGrocery>): List<DetectedGrocery> {
        val priority = mapOf(
            DetectionSource.MANUAL to 5,
            DetectionSource.VISION_AI to 4,
            DetectionSource.BARCODE_MEMORY to 4,
            DetectionSource.LABEL_OCR to 3,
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

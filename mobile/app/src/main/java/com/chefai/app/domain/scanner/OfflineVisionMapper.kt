package com.chefai.app.domain.scanner

import com.chefai.app.domain.engine.IngredientNormalizer

/**
 * Maps on-device ML Kit image labels and barcode detections into clean pantry ingredient names.
 * Runs 100% offline with zero cloud API calls.
 */
object OfflineVisionMapper {

    private val labelToIngredient: Map<String, String> = mapOf(
        "vegetable" to "Mixed Vegetables",
        "tomato" to "Tomato",
        "onion" to "Onion",
        "garlic" to "Garlic",
        "potato" to "Potato",
        "carrot" to "Carrot",
        "broccoli" to "Broccoli",
        "spinach" to "Spinach",
        "pepper" to "Bell Pepper",
        "bell pepper" to "Bell Pepper",
        "capsicum" to "Bell Pepper",
        "mushroom" to "Mushroom",
        "cabbage" to "Cabbage",
        "cucumber" to "Cucumber",
        "avocado" to "Avocado",
        "egg" to "Eggs",
        "dairy" to "Milk",
        "milk" to "Milk",
        "cheese" to "Cheese",
        "butter" to "Butter",
        "yogurt" to "Yogurt",
        "poultry" to "Chicken",
        "chicken" to "Chicken",
        "meat" to "Chicken",
        "fish" to "Salmon",
        "seafood" to "Shrimp",
        "shrimp" to "Shrimp",
        "bread" to "Bread",
        "baked goods" to "Bread",
        "pasta" to "Pasta",
        "noodle" to "Noodles",
        "rice" to "Rice",
        "grain" to "Oats",
        "cereal" to "Oats",
        "fruit" to "Apple",
        "apple" to "Apple",
        "banana" to "Banana",
        "lemon" to "Lemon",
        "citrus" to "Lemon",
        "orange" to "Lemon",
        "bean" to "Black Beans",
        "legume" to "Chickpeas",
        "tofu" to "Tofu",
        "herb" to "Coriander",
        "leafy vegetable" to "Spinach",
        "condiment" to "Soy Sauce",
        "bottle" to "Milk",
        "jar" to "Peanut Butter"
    )

    private val ignoredGenericLabels = setOf(
        "food", "dish", "cuisine", "tableware", "plate", "bowl", "kitchen", "table",
        "ingredient", "produce", "natural foods", "whole food", "superfood",
        "indoor", "room", "furniture", "wood", "plastic", "metal", "hand", "finger"
    )

    fun mapImageLabels(labels: List<Pair<String, Float>>, minConfidence: Float = 0.55f): List<String> {
        val detected = linkedSetOf<String>()
        for ((rawLabel, confidence) in labels) {
            if (confidence < minConfidence) continue
            val lower = rawLabel.lowercase().trim()
            if (lower in ignoredGenericLabels) continue

            val exact = labelToIngredient[lower]
            if (exact != null) {
                detected += exact
                continue
            }

            for ((keyword, mapped) in labelToIngredient) {
                if (lower.contains(keyword)) {
                    detected += mapped
                    break
                }
            }
        }
        return detected.toList()
    }

    /**
     * Converts a scanned EAN/UPC barcode into a friendly editable pantry label.
     * In v1.0 (100% offline), known sample/prefix items map directly and unknown barcodes
     * prompt quick one-tap naming so the user builds their own local barcode cache.
     */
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

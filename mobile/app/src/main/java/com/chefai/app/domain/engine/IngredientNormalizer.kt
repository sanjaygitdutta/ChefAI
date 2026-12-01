package com.chefai.app.domain.engine

import com.chefai.app.data.model.IngredientCategory

object IngredientNormalizer {

    private val synonymMap = mapOf(
        "capsicum" to "bell pepper",
        "pepper" to "bell pepper",
        "sweet pepper" to "bell pepper",
        "curd" to "yogurt",
        "dahi" to "yogurt",
        "greek yogurt" to "yogurt",
        "cilantro" to "coriander",
        "dhania" to "coriander",
        "scallion" to "onion",
        "green onion" to "onion",
        "spring onion" to "onion",
        "shallot" to "onion",
        "prawn" to "shrimp",
        "chana" to "chickpea",
        "garbanzo" to "chickpea",
        "garbanzo bean" to "chickpea",
        "dal" to "lentil",
        "moong" to "lentil",
        "masoor" to "lentil",
        "toor" to "lentil",
        "spaghetti" to "pasta",
        "penne" to "pasta",
        "macaroni" to "pasta",
        "fusilli" to "pasta",
        "ramen" to "noodle",
        "hakka noodle" to "noodle",
        "cheddar" to "cheese",
        "mozzarella" to "cheese",
        "parmesan" to "cheese",
        "feta" to "cheese",
        "cottage cheese" to "paneer",
        "aloo" to "potato",
        "palak" to "spinach",
        "chicken breast" to "chicken",
        "chicken thigh" to "chicken",
        "flatbread" to "tortilla",
        "wrap" to "tortilla",
        "roti" to "tortilla",
        "chapati" to "tortilla",
        "rolled oat" to "oats",
        "oat" to "oats",
        "oatmeal" to "oats",
        "lime" to "lemon",
        "ghee" to "butter",
        "cream" to "milk",
        "kidney bean" to "bean",
        "black bean" to "bean",
        "rajma" to "bean",
        "basmati" to "rice",
        "brown rice" to "rice",
        "white rice" to "rice",
        "sourdough" to "bread",
        "toast" to "bread",
        "cocoa powder" to "cocoa",
        "all purpose flour" to "flour",
        "wheat flour" to "flour",
        "maida" to "flour",
        "jeera" to "cumin",
        "haldi" to "turmeric"
    )

    private val categoryKeywords: Map<IngredientCategory, Set<String>> = mapOf(
        IngredientCategory.PROTEIN to setOf(
            "egg", "chicken", "tofu", "paneer", "salmon", "tuna", "shrimp",
            "fish", "beef", "turkey", "pork", "lamb", "chickpea", "lentil", "bean"
        ),
        IngredientCategory.DAIRY to setOf(
            "milk", "cheese", "butter", "yogurt", "cream", "ghee"
        ),
        IngredientCategory.VEGETABLE to setOf(
            "onion", "tomato", "garlic", "ginger", "potato", "carrot", "broccoli",
            "spinach", "bell pepper", "mushroom", "cabbage", "cucumber", "zucchini",
            "cauliflower", "peas", "corn", "lettuce", "eggplant", "celery", "avocado"
        ),
        IngredientCategory.FRUIT to setOf(
            "banana", "apple", "lemon", "orange", "berry", "strawberry", "blueberry", "mango", "grape"
        ),
        IngredientCategory.GRAIN to setOf(
            "rice", "pasta", "noodle", "bread", "tortilla", "oats", "flour", "quinoa"
        ),
        IngredientCategory.SPICE to setOf(
            "cumin", "turmeric", "garam masala", "cinnamon", "paprika", "chili", "oregano", "basil", "coriander"
        ),
        IngredientCategory.CONDIMENT to setOf(
            "soy sauce", "olive oil", "oil", "honey", "peanut butter", "vinegar", "ketchup", "mustard", "salt", "sugar", "cocoa"
        )
    )

    fun normalize(raw: String): String {
        val cleaned = raw
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        synonymMap[cleaned]?.let { return it }

        val singular = toSingular(cleaned)
        synonymMap[singular]?.let { return it }

        for ((alias, canonical) in synonymMap) {
            if (cleaned.contains(alias) && alias.length >= 4) {
                return canonical
            }
        }
        return singular
    }

    private fun toSingular(word: String): String {
        if (word in setOf("oats", "peas", "hummus", "couscous", "lentils")) {
            return if (word == "lentils") "lentil" else word
        }
        return when {
            word.endsWith("ies") && word.length > 4 -> word.dropLast(3) + "y"
            word.endsWith("oes") && word.length > 4 -> word.dropLast(2)
            word.endsWith("es") && (word.endsWith("ches") || word.endsWith("shes") || word.endsWith("xes")) -> word.dropLast(2)
            word.endsWith("s") && !word.endsWith("ss") && word.length > 3 -> word.dropLast(1)
            else -> word
        }
    }

    fun inferCategory(normalizedName: String): IngredientCategory {
        for ((cat, words) in categoryKeywords) {
            if (words.any { normalizedName == it || normalizedName.contains(it) }) {
                return cat
            }
        }
        return IngredientCategory.OTHER
    }

    val quickAddSuggestions: Map<IngredientCategory, List<String>> = linkedMapOf(
        IngredientCategory.PROTEIN to listOf("Eggs", "Chicken", "Paneer", "Tofu", "Chickpeas", "Lentils", "Salmon", "Shrimp", "Tuna", "Black Beans"),
        IngredientCategory.VEGETABLE to listOf("Onion", "Tomato", "Garlic", "Potato", "Spinach", "Bell Pepper", "Carrot", "Broccoli", "Mushroom", "Cucumber", "Cabbage", "Avocado"),
        IngredientCategory.DAIRY to listOf("Milk", "Cheese", "Butter", "Yogurt"),
        IngredientCategory.GRAIN to listOf("Rice", "Pasta", "Noodles", "Bread", "Tortilla", "Oats", "Flour"),
        IngredientCategory.FRUIT to listOf("Lemon", "Banana", "Apple"),
        IngredientCategory.CONDIMENT to listOf("Soy Sauce", "Honey", "Peanut Butter", "Cocoa", "Coriander")
    )
}

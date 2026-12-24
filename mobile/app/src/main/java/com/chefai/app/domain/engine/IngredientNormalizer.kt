package com.chefai.app.domain.engine

import com.chefai.app.data.model.IngredientCategory
import java.util.concurrent.ConcurrentHashMap

object IngredientNormalizer {

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val normalizeCache = ConcurrentHashMap<String, String>(512)
    private const val MAX_CACHE_SIZE = 4_000

    private val synonymMap = mapOf(
        // Vegetables & Produce
        "capsicum" to "bell pepper",
        "pepper" to "bell pepper",
        "sweet pepper" to "bell pepper",
        "shimla mirch" to "bell pepper",
        "cilantro" to "coriander",
        "dhania" to "coriander",
        "scallion" to "onion",
        "green onion" to "onion",
        "spring onion" to "onion",
        "shallot" to "onion",
        "pyaz" to "onion",
        "aloo" to "potato",
        "palak" to "spinach",
        "bhindi" to "okra",
        "ladyfinger" to "okra",
        "lady finger" to "okra",
        "baingan" to "eggplant",
        "brinjal" to "eggplant",
        "aubergine" to "eggplant",
        "gobhi" to "cauliflower",
        "gobi" to "cauliflower",
        "matar" to "peas",
        "green pea" to "peas",
        "green peas" to "peas",
        "courgette" to "zucchini",
        "sweet corn" to "corn",
        "makai" to "corn",
        "beet" to "beetroot",
        "chukandar" to "beetroot",
        "shakarkandi" to "sweet potato",
        "gajar" to "carrot",
        "tamatar" to "tomato",
        "kheera" to "cucumber",
        "lahsun" to "garlic",
        "adrak" to "ginger",

        // Dairy & Plant Milks
        "curd" to "yogurt",
        "dahi" to "yogurt",
        "greek yogurt" to "yogurt",
        "cheddar" to "cheese",
        "mozzarella" to "cheese",
        "parmesan" to "cheese",
        "feta" to "cheese",
        "cottage cheese" to "paneer",
        "ghee" to "butter",
        "cream" to "milk",
        "whole milk" to "milk",
        "skim milk" to "milk",
        "almond milk" to "milk",
        "oat milk" to "milk",

        // Proteins & Legumes
        "prawn" to "shrimp",
        "jhinga" to "shrimp",
        "chana" to "chickpea",
        "chole" to "chickpea",
        "garbanzo" to "chickpea",
        "garbanzo bean" to "chickpea",
        "dal" to "lentil",
        "daal" to "lentil",
        "moong" to "lentil",
        "masoor" to "lentil",
        "toor" to "lentil",
        "red lentil" to "lentil",
        "yellow lentil" to "lentil",
        "kidney bean" to "bean",
        "black bean" to "bean",
        "rajma" to "bean",
        "white bean" to "bean",
        "chicken breast" to "chicken",
        "chicken thigh" to "chicken",
        "anda" to "egg",
        "white fish" to "fish",
        "cod" to "fish",
        "tilapia" to "fish",

        // Grains & Flours
        "spaghetti" to "pasta",
        "penne" to "pasta",
        "macaroni" to "pasta",
        "fusilli" to "pasta",
        "linguine" to "pasta",
        "ramen" to "noodle",
        "hakka noodle" to "noodle",
        "flatbread" to "tortilla",
        "wrap" to "tortilla",
        "roti" to "tortilla",
        "chapati" to "tortilla",
        "rolled oat" to "oats",
        "oat" to "oats",
        "oatmeal" to "oats",
        "basmati" to "rice",
        "brown rice" to "rice",
        "white rice" to "rice",
        "chawal" to "rice",
        "sourdough" to "bread",
        "toast" to "bread",
        "pav" to "bread",
        "bun" to "bread",
        "all purpose flour" to "flour",
        "wheat flour" to "flour",
        "atta" to "flour",
        "maida" to "flour",
        "besan" to "chickpea flour",
        "gram flour" to "chickpea flour",
        "flattened rice" to "poha",
        "beaten rice" to "poha",
        "rava" to "semolina",
        "suji" to "semolina",
        "sooji" to "semolina",
        "chia seed" to "chia",
        "chia seeds" to "chia",

        // Fruits, Nuts, Spices & Condiments
        "lime" to "lemon",
        "nimbu" to "lemon",
        "strawberry" to "berry",
        "blueberry" to "berry",
        "raspberry" to "berry",
        "mixed berries" to "berry",
        "aam" to "mango",
        "kela" to "banana",
        "seb" to "apple",
        "groundnut" to "peanut",
        "moongfali" to "peanut",
        "cocoa powder" to "cocoa",
        "dark chocolate" to "cocoa",
        "jeera" to "cumin",
        "haldi" to "turmeric",
        "mirchi" to "chili"
    )

    private val categoryKeywords: Map<IngredientCategory, Set<String>> = mapOf(
        IngredientCategory.PROTEIN to setOf(
            "egg", "chicken", "tofu", "paneer", "salmon", "tuna", "shrimp",
            "fish", "beef", "turkey", "pork", "lamb", "chickpea", "lentil", "bean", "peanut"
        ),
        IngredientCategory.DAIRY to setOf(
            "milk", "cheese", "butter", "yogurt", "cream", "ghee", "coconut milk"
        ),
        IngredientCategory.VEGETABLE to setOf(
            "onion", "tomato", "garlic", "ginger", "potato", "sweet potato", "carrot", "broccoli",
            "spinach", "bell pepper", "mushroom", "cabbage", "cucumber", "zucchini",
            "cauliflower", "peas", "corn", "lettuce", "eggplant", "okra", "beetroot", "celery", "avocado"
        ),
        IngredientCategory.FRUIT to setOf(
            "banana", "apple", "lemon", "orange", "berry", "mango", "grape"
        ),
        IngredientCategory.GRAIN to setOf(
            "rice", "pasta", "noodle", "bread", "tortilla", "oats", "flour",
            "chickpea flour", "poha", "semolina", "quinoa", "chia"
        ),
        IngredientCategory.SPICE to setOf(
            "cumin", "turmeric", "garam masala", "cinnamon", "paprika", "chili", "oregano", "basil", "coriander"
        ),
        IngredientCategory.CONDIMENT to setOf(
            "soy sauce", "olive oil", "oil", "honey", "peanut butter", "vinegar", "ketchup", "mustard", "salt", "sugar", "cocoa"
        )
    )

    // Pre-compiled ONCE at startup (longest phrase first) — zero per-call Regex allocations!
    private val compiledAliasMatchers: List<Pair<Regex, String>> by lazy {
        synonymMap.entries
            .filter { it.key.length >= 4 }
            .sortedByDescending { it.key.length }
            .map { (alias, canonical) ->
                Regex("\\b${Regex.escape(alias)}\\b") to canonical
            }
    }

    private val singularExceptions = setOf("oats", "peas", "hummus", "couscous", "lentils")

    fun normalize(raw: String): String {
        if (raw.isEmpty()) return ""
        normalizeCache[raw]?.let { return it }

        val result = computeNormalized(raw)
        if (normalizeCache.size >= MAX_CACHE_SIZE) {
            normalizeCache.clear()
        }
        normalizeCache[raw] = result
        return result
    }

    private fun computeNormalized(raw: String): String {
        val cleaned = raw
            .lowercase()
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        synonymMap[cleaned]?.let { return it }

        val singular = toSingular(cleaned)
        synonymMap[singular]?.let { return it }

        // Only run multi-word alias regexes when input has a space or is long enough to contain an alias
        if (cleaned.length >= 4) {
            for ((regex, canonical) in compiledAliasMatchers) {
                if (regex.containsMatchIn(cleaned)) {
                    return canonical
                }
            }
        }
        return singular
    }

    private fun toSingular(word: String): String {
        if (word in singularExceptions) {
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
        // Check multi-word exact keys first (e.g. "peanut butter" -> CONDIMENT, "coconut milk" -> DAIRY)
        for ((cat, words) in categoryKeywords) {
            if (normalizedName in words) return cat
        }
        for ((cat, words) in categoryKeywords) {
            if (words.any { normalizedName.contains(it) }) {
                return cat
            }
        }
        return IngredientCategory.OTHER
    }

    val quickAddSuggestions: Map<IngredientCategory, List<String>> = linkedMapOf(
        IngredientCategory.PROTEIN to listOf(
            "Eggs", "Chicken", "Paneer", "Tofu", "Chickpeas", "Lentils",
            "Black Beans", "Salmon", "Shrimp", "Tuna", "Fish", "Peanuts"
        ),
        IngredientCategory.VEGETABLE to listOf(
            "Onion", "Tomato", "Garlic", "Potato", "Sweet Potato", "Spinach",
            "Bell Pepper", "Carrot", "Broccoli", "Cauliflower", "Green Peas",
            "Mushroom", "Cabbage", "Cucumber", "Zucchini", "Okra", "Eggplant",
            "Sweet Corn", "Beetroot", "Avocado"
        ),
        IngredientCategory.DAIRY to listOf("Milk", "Cheese", "Butter", "Yogurt", "Coconut Milk"),
        IngredientCategory.GRAIN to listOf(
            "Rice", "Pasta", "Noodles", "Bread", "Tortilla", "Oats",
            "Quinoa", "Poha", "Semolina", "Flour", "Chickpea Flour", "Chia Seeds"
        ),
        IngredientCategory.FRUIT to listOf("Lemon", "Banana", "Apple", "Mango", "Berries"),
        IngredientCategory.CONDIMENT to listOf("Soy Sauce", "Honey", "Peanut Butter", "Cocoa", "Coriander")
    )
}

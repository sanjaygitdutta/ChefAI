package com.chefai.app.domain.engine

data class SubstitutionAdvice(
    val ingredient: String,
    val alternatives: List<String>,
    val note: String
)

object IngredientSubstitutionEngine {

    private val knowledgeBase: Map<String, SubstitutionAdvice> = mapOf(
        "egg" to SubstitutionAdvice(
            ingredient = "Eggs",
            alternatives = listOf("¼ cup mashed banana (baking)", "1 tbsp flaxseed + 3 tbsp water", "¼ cup thick yogurt (baking)", "Crumbled tofu (for scrambles)"),
            note = "Match the swap to the job: yogurt or flax binds baked goods; tofu mimics scrambled texture."
        ),
        "milk" to SubstitutionAdvice(
            ingredient = "Milk",
            alternatives = listOf("Oat, soy, or almond milk (1:1)", "Yogurt thinned with equal water", "Coconut milk for curries and soups"),
            note = "Unsweetened plant milk works 1-to-1 in almost every savory and sweet dish."
        ),
        "butter" to SubstitutionAdvice(
            ingredient = "Butter",
            alternatives = listOf("Olive oil or neutral oil (¾ amount)", "Ghee (1:1)", "Avocado oil for high-heat searing"),
            note = "When swapping oil for butter in sautéing, add a pinch of salt to match salted butter."
        ),
        "yogurt" to SubstitutionAdvice(
            ingredient = "Yogurt / Curd",
            alternatives = listOf("Sour cream (1:1)", "Milk + 1 tsp lemon juice rested 5 min", "Blended silken tofu + lemon"),
            note = "Acidified milk works great for marinades and tender batters."
        ),
        "cheese" to SubstitutionAdvice(
            ingredient = "Cheese",
            alternatives = listOf("Nutritional yeast (dairy-free nutty flavor)", "Crumbled paneer or tofu with salt", "Any melting cheese you have on hand"),
            note = "Mozzarella, cheddar, and gouda can freely stand in for each other in melts and pastas."
        ),
        "paneer" to SubstitutionAdvice(
            ingredient = "Paneer",
            alternatives = listOf("Extra-firm pressed tofu (1:1)", "Halloumi cheese (reduce added salt)", "Boiled chickpeas for plant protein"),
            note = "Press tofu for 10 minutes so it absorbs curry and tikka spices cleanly."
        ),
        "tofu" to SubstitutionAdvice(
            ingredient = "Tofu",
            alternatives = listOf("Paneer cubes", "Chickpeas or black beans", "Sliced mushrooms for savory chew"),
            note = "Dry the substitute well before pan-frying for crisp golden edges."
        ),
        "lemon" to SubstitutionAdvice(
            ingredient = "Lemon Juice",
            alternatives = listOf("Lime juice (1:1)", "Apple cider or white vinegar (½ amount)", "Tamarind or amchur powder in Indian dishes"),
            note = "Acidity lifts heavy flavors — use half as much vinegar since it is sharper."
        ),
        "soy sauce" to SubstitutionAdvice(
            ingredient = "Soy Sauce",
            alternatives = listOf("Tamari (gluten-free 1:1)", "Coconut aminos (slightly sweeter)", "Worcestershire sauce + pinch of salt"),
            note = "Start with slightly less and taste before salting further."
        ),
        "garlic" to SubstitutionAdvice(
            ingredient = "Fresh Garlic",
            alternatives = listOf("¼ tsp garlic powder per clove", "Finely minced ginger + onion", "Chives or green onion whites"),
            note = "Add garlic powder with spices rather than hot oil so it never scorches."
        ),
        "onion" to SubstitutionAdvice(
            ingredient = "Onion",
            alternatives = listOf("Shallots or green onion whites", "Leek (sliced thin & washed well)", "½ tsp onion powder"),
            note = "Green onion whites cook much faster than yellow onions — watch the heat."
        ),
        "spinach" to SubstitutionAdvice(
            ingredient = "Spinach",
            alternatives = listOf("Kale (strip tough stems, cook 2 min longer)", "Shredded cabbage", "Swiss chard or fenugreek leaves"),
            note = "Heartier greens just need an extra splash of water and 2 minutes to turn tender."
        ),
        "honey" to SubstitutionAdvice(
            ingredient = "Honey",
            alternatives = listOf("Maple syrup (1:1)", "Brown sugar or jaggery (¾ amount)", "Date syrup"),
            note = "Great vegan swap whenever a recipe calls for honey."
        ),
        "rice" to SubstitutionAdvice(
            ingredient = "Rice",
            alternatives = listOf("Quinoa (higher protein)", "Riced cauliflower (low carb)", "Couscous or cooked pasta"),
            note = "For stir-fries, chill cooked grains first so they stay distinct."
        ),
        "pasta" to SubstitutionAdvice(
            ingredient = "Pasta",
            alternatives = listOf("Egg noodles or ramen noodles", "Rice noodles (gluten-free)", "Spiralized zucchini (low carb)"),
            note = "Always reserve a splash of cooking water to help your sauce cling."
        ),
        "chicken" to SubstitutionAdvice(
            ingredient = "Chicken",
            alternatives = listOf("Firm tofu or paneer cubes", "Chickpeas", "Turkey breast or shrimp (cooks faster)"),
            note = "Shrimp cooks in 3 minutes total; chickpeas only need warming through."
        ),
        "tomato" to SubstitutionAdvice(
            ingredient = "Fresh Tomatoes",
            alternatives = listOf("Canned crushed tomatoes", "2 tbsp tomato paste + ½ cup water", "Roasted red bell pepper + splash of vinegar"),
            note = "Tomato paste is concentrated — sauté it for 1 minute to deepen sweetness."
        ),
        "flour" to SubstitutionAdvice(
            ingredient = "All-Purpose Flour",
            alternatives = listOf("Blended rolled oats (oat flour)", "Whole wheat flour (add 1 tbsp extra liquid)", "Chickpea flour (besan) for savory batters"),
            note = "Oat flour is naturally gluten-free when made from certified oats."
        ),
        "peanut butter" to SubstitutionAdvice(
            ingredient = "Peanut Butter",
            alternatives = listOf("Almond or cashew butter (1:1)", "Tahini (sesame paste — nut-free!)", "Sunflower seed butter (allergy-safe)"),
            note = "Tahini makes an incredible creamy noodle sauce for nut-free kitchens."
        )
    )

    fun findSubstitution(rawIngredient: String): SubstitutionAdvice {
        val normalized = IngredientNormalizer.normalize(rawIngredient)
        knowledgeBase[normalized]?.let { return it }

        for ((key, advice) in knowledgeBase) {
            if (normalized.contains(key) || key.contains(normalized)) {
                return advice
            }
        }

        return SubstitutionAdvice(
            ingredient = rawIngredient.replaceFirstChar { it.uppercase() },
            alternatives = listOf(
                "Use another item from the same food group (${IngredientNormalizer.inferCategory(normalized).label})",
                "Omit if it is a garnish or secondary vegetable",
                "Balance flavor at the end with salt, acid (lemon/vinegar), and fat (oil/butter)"
            ),
            note = "Cooking is flexible — focus on matching texture (crunchy, creamy, or aromatic)."
        )
    }

    fun allKnownKeys(): List<String> = knowledgeBase.keys.sorted()
}

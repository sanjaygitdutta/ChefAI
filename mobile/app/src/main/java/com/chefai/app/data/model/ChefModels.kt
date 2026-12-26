package com.chefai.app.data.model

import kotlinx.serialization.Serializable

enum class StockStatus(val dbValue: String, val label: String) {
    PLENTY("FULL", "In Stock"),
    LOW("LOW", "Running Low"),
    OUT("OUT", "Used Up");

    companion object {
        fun fromDb(raw: String?): StockStatus =
            if (raw.equals("LOW", ignoreCase = true)) LOW else PLENTY
    }
}

enum class IngredientCategory(val label: String, val emoji: String) {
    PROTEIN("Protein", "🥩"),
    DAIRY("Dairy", "🧀"),
    VEGETABLE("Vegetable", "🥦"),
    FRUIT("Fruit", "🍎"),
    GRAIN("Grain", "🌾"),
    SPICE("Spice", "🌶️"),
    CONDIMENT("Condiment", "🫙"),
    BEVERAGE("Beverage", "🥛"),
    OTHER("Other", "🧺");

    companion object {
        fun fromString(raw: String?): IngredientCategory =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: OTHER
    }
}

enum class DietaryTag(val id: String, val label: String) {
    VEGETARIAN("vegetarian", "Vegetarian"),
    VEGAN("vegan", "Vegan"),
    GLUTEN_FREE("gluten-free", "Gluten-Free"),
    DAIRY_FREE("dairy-free", "Dairy-Free"),
    HIGH_PROTEIN("high-protein", "High Protein"),
    KETO("keto", "Low Carb / Keto"),
    HALAL("halal", "Halal"),
    QUICK("quick", "Under 20m");

    companion object {
        fun fromId(id: String): DietaryTag? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
    }
}

enum class KitchenAppliance(val id: String, val label: String) {
    STOVETOP("stovetop", "Stovetop"),
    OVEN("oven", "Oven"),
    AIR_FRYER("air-fryer", "Air Fryer"),
    MICROWAVE("microwave", "Microwave"),
    NO_COOK("no-cook", "No Cook");

    companion object {
        fun fromId(id: String): KitchenAppliance? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
    }
}

enum class CookingSkill(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Home Cook"),
    ADVANCED("Confident Chef")
}

enum class ChefPersona(val label: String, val subtitle: String, val emoji: String) {
    WARM("Warm Chef Aika", "Encouraging, friendly, and supportive", "👩‍🍳"),
    PRO_CHEF("Focused Pro", "Crisp, fast, restaurant-style guidance", "🔪"),
    RAMSAY_PLAYFUL("Fiery Mode", "Playfully dramatic kitchen tough love!", "🔥")
}

@Serializable
data class RecipeIngredient(
    val name: String,
    val normalizedName: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val isStaple: Boolean = false
) {
    fun formatScaled(scale: Double): String {
        if (quantity == null) return name
        val scaled = quantity * scale
        val formattedQty = formatQuantity(scaled)
        return buildString {
            append(formattedQty)
            if (!unit.isNullOrBlank()) {
                append(" ")
                append(unit)
            }
            append(" ")
            append(name)
        }
    }

    companion object {
        fun formatQuantity(value: Double): String {
            val rounded = kotlin.math.round(value * 4.0) / 4.0
            val whole = rounded.toInt()
            val frac = rounded - whole
            val fracStr = when {
                frac < 0.12 -> ""
                frac < 0.37 -> "¼"
                frac < 0.62 -> "½"
                frac < 0.87 -> "¾"
                else -> ""
            }
            val adjustedWhole = if (frac >= 0.87) whole + 1 else whole
            return when {
                adjustedWhole == 0 && fracStr.isNotEmpty() -> fracStr
                fracStr.isEmpty() -> adjustedWhole.toString()
                else -> "$adjustedWhole$fracStr"
            }
        }
    }
}

@Serializable
data class RecipeStep(
    val text: String,
    val suggestedTimerSeconds: Int? = null,
    val timerLabel: String? = null
)

@Serializable
data class SeedRecipe(
    val id: String,
    val name: String,
    val description: String,
    val cuisine: String,
    val difficulty: String,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Int,
    val caloriesPerServing: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val dietaryTags: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val appliances: List<String> = listOf("stovetop"),
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val chefTip: String
)

data class RecipeDetail(
    val id: String,
    val name: String,
    val description: String,
    val cuisine: String,
    val difficulty: String,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Int,
    val caloriesPerServing: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val dietaryTags: List<String>,
    val allergens: List<String>,
    val appliances: List<String>,
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val chefTip: String,
    val isFavorite: Boolean = false,
    val isCustomGenerated: Boolean = false,
    val timesCooked: Int = 0
) {
    val totalMinutes: Int get() = prepMinutes + cookMinutes
}

data class MatchedRecipe(
    val recipe: RecipeDetail,
    val matchPercent: Int,
    val matchedIngredients: List<String>,
    val missingIngredients: List<String>,
    val usesExpiringItems: List<String>
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val dietaryTags: Set<String> = emptySet(),
    val allergies: Set<String> = emptySet(),
    val skillLevel: CookingSkill = CookingSkill.BEGINNER,
    val defaultServings: Int = 2,
    val appliances: Set<String> = setOf("stovetop", "oven", "microwave", "no-cook"),
    val persona: ChefPersona = ChefPersona.WARM,
    val autoReadSteps: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val dailyCalorieGoal: Int = 2000,
    val dailyProteinGoal: Int = 90,
    val lastGroceryCheckEpochDay: Long = 0L,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 19,
    val anonymousDeviceId: String = "",
    val aiScanEpochDay: Long = 0L,
    val aiFreeScansUsed: Int = 0,
    val aiBonusScansRemaining: Int = 0,
    val aiAdRewardsClaimed: Int = 0,
    val aiQuotaToken: String = "",
    val isProCached: Boolean = false,
    val proPurchaseTokenCached: String = ""
)

data class DailyNutritionSummary(
    val calories: Int = 0,
    val proteinGrams: Int = 0,
    val carbsGrams: Int = 0,
    val fatGrams: Int = 0,
    val mealsCount: Int = 0
)

enum class DeviceAiTier(val title: String, val summary: String) {
    TIER_1_LITE(
        "Tier 1 — Fast Offline Core",
        "Curated offline recipe engine, ML Kit scanner, instant voice commands & creative recipe composer. Works on all phones with zero extra download."
    ),
    TIER_2_AICORE(
        "Tier 2 — On-Device Ready (6–8 GB RAM)",
        "Eligible for compact on-device LLM packs (Gemma 3 1B via LiteRT-LM / Play On-Device AI) plus full offline engine."
    ),
    TIER_3_FLAGSHIP(
        "Tier 3 — Multimodal Flagship (8 GB+ RAM)",
        "Eligible for multimodal Gemma 3n / Gemini Nano on-device AI packs via Google Play Asset Delivery."
    )
}

package com.chefai.app.data.repository

import android.content.Context
import com.chefai.app.data.local.BarcodeCacheEntity
import com.chefai.app.data.local.ChefDatabase
import com.chefai.app.data.local.MealLogEntity
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.local.RecipeEntity
import com.chefai.app.data.local.ShoppingItemEntity
import com.chefai.app.data.model.IngredientCategory
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.RecipeIngredient
import com.chefai.app.data.model.RecipeStep
import com.chefai.app.data.model.SeedRecipe
import com.chefai.app.data.model.StockStatus
import com.chefai.app.domain.engine.IngredientNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ChefRepository(
    private val context: Context,
    private val db: ChefDatabase
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val pantryItems: Flow<List<PantryItemEntity>> = db.pantryDao().observeAll()

    val allRecipes: Flow<List<RecipeDetail>> = db.recipeDao().observeAll()
        .map { list -> list.map { it.toDetail() } }
        .flowOn(Dispatchers.Default)

    val cookbookRecipes: Flow<List<RecipeDetail>> = db.recipeDao().observeCookbook()
        .map { list -> list.map { it.toDetail() } }
        .flowOn(Dispatchers.Default)

    val shoppingItems: Flow<List<ShoppingItemEntity>> = db.shoppingDao().observeAll()

    suspend fun seedRecipesIfEmpty() = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.assets.open("recipes_seed.json").bufferedReader().use { it.readText() }
            val seedList = json.decodeFromString<List<SeedRecipe>>(raw)
            // Skip only if database already holds at least the full bundled catalog (excluding custom recipes)
            if (db.recipeDao().countSeeded() >= seedList.size) return@runCatching
            val entities = seedList.map { seed ->
                RecipeEntity(
                    id = seed.id,
                    name = seed.name,
                    description = seed.description,
                    cuisine = seed.cuisine,
                    difficulty = seed.difficulty,
                    prepMinutes = seed.prepMinutes,
                    cookMinutes = seed.cookMinutes,
                    servings = seed.servings,
                    caloriesPerServing = seed.caloriesPerServing,
                    proteinGrams = seed.proteinGrams,
                    carbsGrams = seed.carbsGrams,
                    fatGrams = seed.fatGrams,
                    dietaryTagsCsv = seed.dietaryTags.joinToString(","),
                    allergensCsv = seed.allergens.joinToString(","),
                    appliancesCsv = seed.appliances.joinToString(","),
                    ingredientsJson = json.encodeToString(seed.ingredients),
                    stepsJson = json.encodeToString(seed.steps),
                    chefTip = seed.chefTip
                )
            }
            // OnConflictStrategy.IGNORE preserves existing favorites, cooked counts & custom recipes
            db.recipeDao().insertAllIgnore(entities)
        }
    }

    suspend fun lookupSavedBarcode(barcode: String): String? = withContext(Dispatchers.IO) {
        db.barcodeCacheDao().findByBarcode(barcode.trim())?.ingredientName
    }

    suspend fun rememberBarcode(barcode: String, ingredientName: String) = withContext(Dispatchers.IO) {
        val code = barcode.trim()
        val label = ingredientName.trim()
        if (code.isBlank() || label.isBlank()) return@withContext
        db.barcodeCacheDao().upsert(
            BarcodeCacheEntity(
                barcode = code,
                ingredientName = label.replaceFirstChar { it.uppercase() }
            )
        )
    }

    fun observeMealLogsForDay(epochDay: Long): Flow<List<MealLogEntity>> =
        db.mealLogDao().observeForDay(epochDay)

    suspend fun logMeal(recipe: RecipeDetail, servings: Int = 1, epochDay: Long) = withContext(Dispatchers.IO) {
        val safeServings = servings.coerceIn(1, 10)
        db.mealLogDao().insert(
            MealLogEntity(
                recipeId = recipe.id,
                recipeName = recipe.name,
                epochDay = epochDay,
                servings = safeServings,
                calories = recipe.caloriesPerServing * safeServings,
                proteinGrams = recipe.proteinGrams * safeServings,
                carbsGrams = recipe.carbsGrams * safeServings,
                fatGrams = recipe.fatGrams * safeServings
            )
        )
    }

    suspend fun deleteMealLog(id: Long) = withContext(Dispatchers.IO) {
        db.mealLogDao().deleteById(id)
    }

    suspend fun addPantryItem(
        name: String,
        quantity: String? = null,
        unit: String? = null,
        category: IngredientCategory? = null,
        expiryEpochDay: Long? = null
    ) = withContext(Dispatchers.IO) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return@withContext
        val normalized = IngredientNormalizer.normalize(cleaned)
        val resolvedCategory = category ?: IngredientNormalizer.inferCategory(normalized)
        db.pantryDao().upsert(
            PantryItemEntity(
                name = cleaned.replaceFirstChar { it.uppercase() },
                normalizedName = normalized,
                quantity = quantity?.trim()?.takeIf { it.isNotEmpty() },
                unit = unit?.trim()?.takeIf { it.isNotEmpty() },
                category = resolvedCategory.name,
                expiryEpochDay = expiryEpochDay
            )
        )
    }

    suspend fun addPantryItemsBulk(names: List<String>) = withContext(Dispatchers.IO) {
        val entities = names
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { IngredientNormalizer.normalize(it) }
            .map { cleaned ->
                val normalized = IngredientNormalizer.normalize(cleaned)
                PantryItemEntity(
                    name = cleaned.replaceFirstChar { it.uppercase() },
                    normalizedName = normalized,
                    category = IngredientNormalizer.inferCategory(normalized).name
                )
            }
        if (entities.isNotEmpty()) {
            db.pantryDao().upsertAll(entities)
        }
    }

    suspend fun removePantryItem(id: Long) = withContext(Dispatchers.IO) {
        db.pantryDao().deleteById(id)
    }

    suspend fun updatePantryStockLevel(id: Long, status: StockStatus) = withContext(Dispatchers.IO) {
        if (status == StockStatus.OUT) {
            db.pantryDao().deleteById(id)
        } else {
            db.pantryDao().updateStockLevel(id, status.dbValue)
        }
    }

    /**
     * Applies a 1-click post-cook or daily grocery check-in atomically:
     * - PLENTY -> marks FULL in pantry
     * - LOW -> marks LOW in pantry (and adds to Shopping List if requested)
     * - OUT -> removes from pantry and adds to Shopping List ("Need to Buy")
     * Returns (lowCount, addedToShoppingCount).
     */
    suspend fun applyGroceryCheckIn(
        updates: Map<PantryItemEntity, StockStatus>,
        addLowToShopping: Boolean = true,
        sourceLabel: String = "Kitchen Check-In"
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var lowCount = 0
        var addedToBuy = 0
        for ((item, status) in updates) {
            when (status) {
                StockStatus.PLENTY -> {
                    if (!item.stockLevel.equals("FULL", ignoreCase = true)) {
                        db.pantryDao().updateStockLevel(item.id, StockStatus.PLENTY.dbValue)
                    }
                }
                StockStatus.LOW -> {
                    lowCount += 1
                    db.pantryDao().updateStockLevel(item.id, StockStatus.LOW.dbValue)
                    if (addLowToShopping && db.shoppingDao().findActiveByName(item.normalizedName) == null) {
                        addShoppingItem(name = item.name, recipeSource = "$sourceLabel (Low)")
                        addedToBuy += 1
                    }
                }
                StockStatus.OUT -> {
                    db.pantryDao().deleteById(item.id)
                    if (db.shoppingDao().findActiveByName(item.normalizedName) == null) {
                        addShoppingItem(name = item.name, recipeSource = "$sourceLabel (Out)")
                        addedToBuy += 1
                    }
                }
            }
        }
        lowCount to addedToBuy
    }

    suspend fun addLowStockToShoppingList(lowItems: List<PantryItemEntity>): Int = withContext(Dispatchers.IO) {
        var added = 0
        lowItems.forEach { item ->
            if (db.shoppingDao().findActiveByName(item.normalizedName) == null) {
                addShoppingItem(name = item.name, recipeSource = "Running Low")
                added += 1
            }
        }
        added
    }

    suspend fun getPantrySnapshotOnce(): List<PantryItemEntity> = withContext(Dispatchers.IO) {
        db.pantryDao().getAllOnce()
    }

    suspend fun getActiveShoppingSnapshotOnce(): List<ShoppingItemEntity> = withContext(Dispatchers.IO) {
        db.shoppingDao().getActiveOnce()
    }

    suspend fun getAllRecipesOnce(): List<RecipeDetail> = withContext(Dispatchers.IO) {
        db.recipeDao().getAllOnce().map { it.toDetail() }
    }

    suspend fun clearPantry() = withContext(Dispatchers.IO) {
        db.pantryDao().clearAll()
    }

    fun observeRecipeById(id: String): Flow<RecipeDetail?> =
        db.recipeDao().observeById(id)
            .map { it?.toDetail() }
            .flowOn(Dispatchers.Default)

    suspend fun getRecipeById(id: String): RecipeDetail? = withContext(Dispatchers.IO) {
        db.recipeDao().getById(id)?.toDetail()
    }

    suspend fun saveCustomRecipe(recipe: RecipeDetail) = withContext(Dispatchers.IO) {
        db.recipeDao().upsert(recipe.toEntity())
    }

    suspend fun toggleFavorite(recipeId: String) = withContext(Dispatchers.IO) {
        db.recipeDao().toggleFavorite(recipeId)
    }

    suspend fun markRecipeCooked(recipeId: String) = withContext(Dispatchers.IO) {
        db.recipeDao().markCooked(recipeId)
    }

    suspend fun deleteCustomRecipe(recipeId: String) = withContext(Dispatchers.IO) {
        db.recipeDao().deleteCustom(recipeId)
    }

    suspend fun addShoppingItem(
        name: String,
        quantity: String? = null,
        recipeSource: String? = null
    ) = withContext(Dispatchers.IO) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return@withContext
        val normalized = IngredientNormalizer.normalize(cleaned)
        if (db.shoppingDao().findActiveByName(normalized) != null) return@withContext
        val category = IngredientNormalizer.inferCategory(normalized)
        db.shoppingDao().insert(
            ShoppingItemEntity(
                name = cleaned.replaceFirstChar { it.uppercase() },
                normalizedName = normalized,
                quantity = quantity,
                category = category.name,
                recipeSource = recipeSource
            )
        )
    }

    suspend fun addMissingToShoppingList(missing: List<String>, recipeName: String) =
        withContext(Dispatchers.IO) {
            missing.forEach { item ->
                addShoppingItem(name = item, recipeSource = recipeName)
            }
        }

    suspend fun toggleShoppingItem(id: Long) = withContext(Dispatchers.IO) {
        db.shoppingDao().toggleChecked(id)
    }

    suspend fun deleteShoppingItem(id: Long) = withContext(Dispatchers.IO) {
        db.shoppingDao().deleteById(id)
    }

    suspend fun clearCheckedShoppingItems() = withContext(Dispatchers.IO) {
        db.shoppingDao().clearChecked()
    }

    suspend fun moveCheckedShoppingToPantry(items: List<ShoppingItemEntity>) =
        withContext(Dispatchers.IO) {
            val checked = items.filter { it.isChecked }
            addPantryItemsBulk(checked.map { it.name })
            db.shoppingDao().clearChecked()
        }

    private fun RecipeEntity.toDetail(): RecipeDetail = RecipeDetail(
        id = id,
        name = name,
        description = description,
        cuisine = cuisine,
        difficulty = difficulty,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        servings = servings,
        caloriesPerServing = caloriesPerServing,
        proteinGrams = proteinGrams,
        carbsGrams = carbsGrams,
        fatGrams = fatGrams,
        dietaryTags = dietaryTagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        allergens = allergensCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        appliances = appliancesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        ingredients = runCatching {
            json.decodeFromString<List<RecipeIngredient>>(ingredientsJson)
        }.getOrDefault(emptyList()),
        steps = runCatching {
            json.decodeFromString<List<RecipeStep>>(stepsJson)
        }.getOrDefault(emptyList()),
        chefTip = chefTip,
        isFavorite = isFavorite,
        isCustomGenerated = isCustomGenerated,
        timesCooked = timesCooked
    )

    private fun RecipeDetail.toEntity(): RecipeEntity = RecipeEntity(
        id = id,
        name = name,
        description = description,
        cuisine = cuisine,
        difficulty = difficulty,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        servings = servings,
        caloriesPerServing = caloriesPerServing,
        proteinGrams = proteinGrams,
        carbsGrams = carbsGrams,
        fatGrams = fatGrams,
        dietaryTagsCsv = dietaryTags.joinToString(","),
        allergensCsv = allergens.joinToString(","),
        appliancesCsv = appliances.joinToString(","),
        ingredientsJson = json.encodeToString(ingredients),
        stepsJson = json.encodeToString(steps),
        chefTip = chefTip,
        isFavorite = isFavorite,
        isCustomGenerated = isCustomGenerated,
        timesCooked = timesCooked
    )
}

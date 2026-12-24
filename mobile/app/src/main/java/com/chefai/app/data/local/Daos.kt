package com.chefai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PantryDao {
    @Query("SELECT * FROM pantry_items ORDER BY CASE WHEN expiryEpochDay IS NULL THEN 1 ELSE 0 END, expiryEpochDay ASC, name ASC")
    fun observeAll(): Flow<List<PantryItemEntity>>

    @Query("SELECT * FROM pantry_items")
    suspend fun getAllOnce(): List<PantryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PantryItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PantryItemEntity>)

    @Query("UPDATE pantry_items SET stockLevel = :stockLevel WHERE id = :id")
    suspend fun updateStockLevel(id: Long, stockLevel: String)

    @Query("DELETE FROM pantry_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pantry_items")
    suspend fun clearAll()
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY isCustomGenerated DESC, isFavorite DESC, name ASC")
    fun observeAll(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes")
    suspend fun getAllOnce(): List<RecipeEntity>

    @Query("SELECT * FROM recipes WHERE isFavorite = 1 OR isCustomGenerated = 1 ORDER BY createdAtMillis DESC")
    fun observeCookbook(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RecipeEntity?>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM recipes WHERE isCustomGenerated = 0")
    suspend fun countSeeded(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(recipes: List<RecipeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: RecipeEntity)

    @Query("UPDATE recipes SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("UPDATE recipes SET timesCooked = timesCooked + 1, lastCookedAtMillis = :timestamp WHERE id = :id")
    suspend fun markCooked(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM recipes WHERE id = :id AND isCustomGenerated = 1")
    suspend fun deleteCustom(id: String)
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_items ORDER BY isChecked ASC, addedAtMillis DESC")
    fun observeAll(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items WHERE isChecked = 0")
    suspend fun getActiveOnce(): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE normalizedName = :normalizedName AND isChecked = 0 LIMIT 1")
    suspend fun findActiveByName(normalizedName: String): ShoppingItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ShoppingItemEntity): Long

    @Query("UPDATE shopping_items SET isChecked = NOT isChecked WHERE id = :id")
    suspend fun toggleChecked(id: Long)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shopping_items WHERE isChecked = 1")
    suspend fun clearChecked()

    @Query("DELETE FROM shopping_items")
    suspend fun clearAll()
}

@Dao
interface BarcodeCacheDao {
    @Query("SELECT * FROM barcode_cache WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): BarcodeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BarcodeCacheEntity)

    @Query("SELECT COUNT(*) FROM barcode_cache")
    fun observeCount(): Flow<Int>
}

@Dao
interface MealLogDao {
    @Query("SELECT * FROM meal_logs WHERE epochDay = :epochDay ORDER BY loggedAtMillis DESC")
    fun observeForDay(epochDay: Long): Flow<List<MealLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MealLogEntity): Long

    @Query("DELETE FROM meal_logs WHERE id = :id")
    suspend fun deleteById(id: Long)
}

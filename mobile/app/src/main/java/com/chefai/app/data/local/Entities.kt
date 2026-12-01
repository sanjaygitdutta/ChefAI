package com.chefai.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pantry_items",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class PantryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val quantity: String? = null,
    val unit: String? = null,
    val category: String = "OTHER",
    val expiryEpochDay: Long? = null,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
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
    val dietaryTagsCsv: String,
    val allergensCsv: String,
    val appliancesCsv: String,
    val ingredientsJson: String,
    val stepsJson: String,
    val chefTip: String,
    val isFavorite: Boolean = false,
    val isCustomGenerated: Boolean = false,
    val timesCooked: Int = 0,
    val lastCookedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val quantity: String? = null,
    val category: String = "OTHER",
    val recipeSource: String? = null,
    val isChecked: Boolean = false,
    val addedAtMillis: Long = System.currentTimeMillis()
)

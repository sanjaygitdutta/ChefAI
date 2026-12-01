package com.chefai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PantryItemEntity::class,
        RecipeEntity::class,
        ShoppingItemEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ChefDatabase : RoomDatabase() {
    abstract fun pantryDao(): PantryDao
    abstract fun recipeDao(): RecipeDao
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        private const val DB_NAME = "chef_ai_offline.db"

        fun create(context: Context): ChefDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ChefDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}

package com.chefai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PantryItemEntity::class,
        RecipeEntity::class,
        ShoppingItemEntity::class,
        BarcodeCacheEntity::class,
        MealLogEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class ChefDatabase : RoomDatabase() {
    abstract fun pantryDao(): PantryDao
    abstract fun recipeDao(): RecipeDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun barcodeCacheDao(): BarcodeCacheDao
    abstract fun mealLogDao(): MealLogDao

    companion object {
        private const val DB_NAME = "chef_ai_offline.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `barcode_cache` (
                        `barcode` TEXT NOT NULL,
                        `ingredientName` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`barcode`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recipeId` TEXT NOT NULL,
                        `recipeName` TEXT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `servings` INTEGER NOT NULL,
                        `calories` INTEGER NOT NULL,
                        `proteinGrams` INTEGER NOT NULL,
                        `carbsGrams` INTEGER NOT NULL,
                        `fatGrams` INTEGER NOT NULL,
                        `loggedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_logs_epochDay` ON `meal_logs` (`epochDay`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pantry_items` ADD COLUMN `stockLevel` TEXT NOT NULL DEFAULT 'FULL'"
                )
            }
        }

        fun create(context: Context): ChefDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ChefDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigration()
                .build()
    }
}

package com.vitalpulse.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vitalpulse.app.data.local.dao.FoodDao
import com.vitalpulse.app.data.local.dao.GoalDao
import com.vitalpulse.app.data.local.dao.PlannerDao
import com.vitalpulse.app.data.local.dao.ProfileDao
import com.vitalpulse.app.data.local.dao.ShoppingDao
import com.vitalpulse.app.data.local.entity.DailyTaskInstanceEntity
import com.vitalpulse.app.data.local.entity.DayBlueprintEntity
import com.vitalpulse.app.data.local.entity.DayOverrideEntity
import com.vitalpulse.app.data.local.entity.FoodItemEntity
import com.vitalpulse.app.data.local.entity.FoodLogEntryEntity
import com.vitalpulse.app.data.local.entity.GoalItemEntity
import com.vitalpulse.app.data.local.entity.GoalMilestoneLogEntity
import com.vitalpulse.app.data.local.entity.MealComboEntity
import com.vitalpulse.app.data.local.entity.ShoppingItemEntity
import com.vitalpulse.app.data.local.entity.TaskTemplateEntity
import com.vitalpulse.app.data.local.entity.UserProfileEntity
import com.vitalpulse.app.data.local.entity.WeightEntryEntity

@Database(
    entities = [
        UserProfileEntity::class,
        FoodItemEntity::class,
        FoodLogEntryEntity::class,
        TaskTemplateEntity::class,
        DailyTaskInstanceEntity::class,
        DayOverrideEntity::class,
        DayBlueprintEntity::class,
        GoalItemEntity::class,
        GoalMilestoneLogEntity::class,
        WeightEntryEntity::class,
        MealComboEntity::class,
        ShoppingItemEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class VitalPulseDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun foodDao(): FoodDao
    abstract fun plannerDao(): PlannerDao
    abstract fun goalDao(): GoalDao
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `biometricLockEnabled` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `autoRecalculateNeedsOnWeightLog` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weight_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weight_entries_dateEpochDay` ON `weight_entries` (`dateEpochDay`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_combos` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `defaultMealSlot` TEXT NOT NULL,
                        `ingredientsJson` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `restDayCalorieCyclingEnabled` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `restDayKcalDeltaPct` INTEGER NOT NULL DEFAULT -12"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `trainingDayKcalDeltaPct` INTEGER NOT NULL DEFAULT 8"
                )
                db.execSQL(
                    "ALTER TABLE `user_profile` ADD COLUMN `healthConnectStepsBonusEnabled` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `food_log_entries` ADD COLUMN `isPlanned` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `daily_task_instances` ADD COLUMN `setLogsJson` TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shopping_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `totalQuantityText` TEXT NOT NULL,
                        `totalGramsOrMl` REAL NOT NULL,
                        `mealSlotsSummary` TEXT NOT NULL,
                        `isChecked` INTEGER NOT NULL,
                        `weekStartEpochDay` INTEGER NOT NULL,
                        `isManual` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE `user_profile` SET `darkThemePreferred` = 0")
            }
        }
    }
}

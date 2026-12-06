package com.vitalpulse.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val displayName: String,
    val sex: String,
    val age: Int,
    val heightCm: Int,
    val weightKg: Double,
    val targetWeightKg: Double,
    val activityLevel: String,
    val goalType: String,
    val customCaloriesKcal: Int?,
    val customProteinG: Double?,
    val customCarbsG: Double?,
    val customFatsG: Double?,
    val customWaterMl: Int?,
    val onboardingCompleted: Boolean,
    val darkThemePreferred: Boolean,
    val dynamicColorEnabled: Boolean,
    val pinLockCode: String?,
    @ColumnInfo(defaultValue = "0")
    val biometricLockEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val autoRecalculateNeedsOnWeightLog: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val restDayCalorieCyclingEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "-12")
    val restDayKcalDeltaPct: Int = -12,
    @ColumnInfo(defaultValue = "8")
    val trainingDayKcalDeltaPct: Int = 8,
    @ColumnInfo(defaultValue = "1")
    val healthConnectStepsBonusEnabled: Boolean = true
)

@Entity(
    tableName = "weight_entries",
    indices = [Index(value = ["dateEpochDay"])]
)
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val weightKg: Double,
    val note: String,
    val recordedAtMillis: Long
)

@Entity(tableName = "meal_combos")
data class MealComboEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val defaultMealSlot: String,
    val ingredientsJson: String
)

@Entity(
    tableName = "food_items",
    indices = [
        Index(value = ["externalKey"], unique = true),
        Index(value = ["barcode"]),
        Index(value = ["name"])
    ]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val externalKey: String?,
    val name: String,
    val brand: String,
    val category: String,
    val barcode: String?,
    val isLiquid: Boolean,
    val defaultServingName: String,
    val defaultServingAmount: Double,
    val hydrationContributionFactor: Double,
    val kcalPer100: Double,
    val proteinPer100: Double,
    val carbsPer100: Double,
    val sugarsPer100: Double,
    val fatsPer100: Double,
    val saturatedFatsPer100: Double,
    val fiberPer100: Double,
    val saltPer100: Double,
    val calciumMgPer100: Double,
    val ironMgPer100: Double,
    val vitaminCMgPer100: Double,
    val potassiumMgPer100: Double,
    val isFavorite: Boolean,
    val source: String
)

@Entity(
    tableName = "food_log_entries",
    indices = [Index(value = ["dateEpochDay"])]
)
data class FoodLogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val mealSlot: String,
    val foodId: Long?,
    val foodNameSnapshot: String,
    val brandSnapshot: String,
    val quantityLabel: String,
    val amountGramsOrMl: Double,
    val isLiquid: Boolean,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val sugarsG: Double,
    val fatsG: Double,
    val saturatedFatsG: Double,
    val fiberG: Double,
    val saltG: Double,
    val waterMl: Int,
    val calciumMg: Double,
    val ironMg: Double,
    val vitaminCMg: Double,
    val potassiumMg: Double,
    val linkedTaskInstanceId: Long?,
    val loggedAtMillis: Long,
    @ColumnInfo(defaultValue = "0")
    val isPlanned: Boolean = false
)

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val brand: String,
    val totalQuantityText: String,
    val totalGramsOrMl: Double,
    val mealSlotsSummary: String,
    val isChecked: Boolean,
    val weekStartEpochDay: Long,
    val isManual: Boolean
)

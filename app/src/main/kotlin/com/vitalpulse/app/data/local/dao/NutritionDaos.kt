package com.vitalpulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vitalpulse.app.data.local.entity.FoodItemEntity
import com.vitalpulse.app.data.local.entity.FoodLogEntryEntity
import com.vitalpulse.app.data.local.entity.MealComboEntity
import com.vitalpulse.app.data.local.entity.ShoppingItemEntity
import com.vitalpulse.app.data.local.entity.UserProfileEntity
import com.vitalpulse.app.data.local.entity.WeightEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM weight_entries ORDER BY dateEpochDay ASC, recordedAtMillis ASC")
    fun observeWeightEntries(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries ORDER BY dateEpochDay ASC, recordedAtMillis ASC")
    suspend fun getAllWeightEntriesOnce(): List<WeightEntryEntity>

    @Query("SELECT COUNT(*) FROM weight_entries")
    suspend fun countWeightEntries(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeightEntry(entry: WeightEntryEntity): Long

    @Query("DELETE FROM weight_entries WHERE id = :id")
    suspend fun deleteWeightEntry(id: Long)

    @Query("DELETE FROM weight_entries")
    suspend fun deleteAllWeightEntries()
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_items ORDER BY isFavorite DESC, name ASC")
    fun observeAllFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY isFavorite DESC, name ASC")
    suspend fun getAllFoodsOnce(): List<FoodItemEntity>

    @Query("SELECT * FROM food_log_entries")
    suspend fun getAllLogsOnce(): List<FoodLogEntryEntity>

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getFoodById(id: Long): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE externalKey = :key LIMIT 1")
    suspend fun getFoodByExternalKey(key: String): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE barcode = :barcode LIMIT 1")
    suspend fun getFoodByBarcode(barcode: String): FoodItemEntity?

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countFoods(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFoodsIgnore(items: List<FoodItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFood(item: FoodItemEntity): Long

    @Update
    suspend fun updateFood(item: FoodItemEntity)

    @Query("UPDATE food_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("SELECT * FROM food_log_entries WHERE dateEpochDay = :epochDay ORDER BY loggedAtMillis DESC")
    fun observeLogsForDate(epochDay: Long): Flow<List<FoodLogEntryEntity>>

    @Query("SELECT * FROM food_log_entries WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    fun observeLogsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<FoodLogEntryEntity>>

    @Query("SELECT * FROM food_log_entries WHERE dateEpochDay = :epochDay")
    suspend fun getLogsForDateOnce(epochDay: Long): List<FoodLogEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogEntry(entry: FoodLogEntryEntity): Long

    @Update
    suspend fun updateLogEntry(entry: FoodLogEntryEntity)

    @Query("DELETE FROM food_log_entries WHERE id = :id")
    suspend fun deleteLogEntry(id: Long)

    @Query("DELETE FROM food_log_entries WHERE linkedTaskInstanceId = :taskInstanceId")
    suspend fun deleteByLinkedTask(taskInstanceId: Long)

    @Query("SELECT * FROM meal_combos ORDER BY id ASC")
    fun observeMealCombos(): Flow<List<MealComboEntity>>

    @Query("SELECT * FROM meal_combos ORDER BY id ASC")
    suspend fun getAllMealCombosOnce(): List<MealComboEntity>

    @Query("SELECT COUNT(*) FROM meal_combos")
    suspend fun countMealCombos(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMealCombo(combo: MealComboEntity): Long

    @Query("DELETE FROM meal_combos WHERE id = :id")
    suspend fun deleteMealCombo(id: Long)

    @Query("UPDATE food_log_entries SET isPlanned = 0, loggedAtMillis = :nowMillis WHERE id = :id")
    suspend fun markPlannedAsConsumed(id: Long, nowMillis: Long)

    @Query("SELECT * FROM food_log_entries WHERE isPlanned = 1 AND dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    suspend fun getPlannedLogsInRangeOnce(startEpochDay: Long, endEpochDay: Long): List<FoodLogEntryEntity>

    @Query("DELETE FROM food_items WHERE source != 'CURATED'")
    suspend fun deleteCustomFoods()

    @Query("DELETE FROM food_log_entries")
    suspend fun deleteAllFoodLogs()

    @Query("DELETE FROM meal_combos")
    suspend fun deleteAllMealCombos()
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_items ORDER BY isChecked ASC, isManual ASC, name ASC")
    fun observeShoppingItems(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items ORDER BY isChecked ASC, isManual ASC, name ASC")
    suspend fun getAllShoppingItemsOnce(): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShoppingItem(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingItems(items: List<ShoppingItemEntity>): List<Long>

    @Query("UPDATE shopping_items SET isChecked = :checked WHERE id = :id")
    suspend fun setShoppingItemChecked(id: Long, checked: Boolean)

    @Query("UPDATE shopping_items SET totalQuantityText = :qtyText WHERE id = :id")
    suspend fun updateShoppingQuantity(id: Long, qtyText: String)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteShoppingItem(id: Long)

    @Query("DELETE FROM shopping_items WHERE isManual = 0")
    suspend fun clearAutoShoppingItems()

    @Query("DELETE FROM shopping_items WHERE isChecked = 1")
    suspend fun clearCheckedShoppingItems()

    @Query("DELETE FROM shopping_items")
    suspend fun deleteAllShoppingItems()
}

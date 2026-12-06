package com.vitalpulse.app.data.repository

import androidx.room.withTransaction
import com.vitalpulse.app.data.local.VitalPulseDatabase
import com.vitalpulse.app.data.local.dao.FoodDao
import com.vitalpulse.app.data.local.dao.GoalDao
import com.vitalpulse.app.data.local.dao.PlannerDao
import com.vitalpulse.app.data.local.dao.ProfileDao
import com.vitalpulse.app.data.local.dao.ShoppingDao
import com.vitalpulse.app.data.local.mapper.toDomain
import com.vitalpulse.app.data.local.mapper.toEntity
import com.vitalpulse.app.data.local.seed.CuratedDataSeeder
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.ShoppingListGenerator
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WorkoutSetEntry
import com.vitalpulse.app.widget.NoOpWidgetRefresher
import com.vitalpulse.app.widget.WidgetRefresher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VitalPulseExtrasRepository @Inject constructor(
    private val database: VitalPulseDatabase,
    private val profileDao: ProfileDao,
    private val foodDao: FoodDao,
    private val plannerDao: PlannerDao,
    private val goalDao: GoalDao,
    private val shoppingDao: ShoppingDao,
    private val seeder: CuratedDataSeeder,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val widgetRefresher: WidgetRefresher = NoOpWidgetRefresher
) {
    fun observeAllOverrides(): Flow<List<DayOverride>> =
        plannerDao.observeAllOverrides()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    fun observeShoppingItems(): Flow<List<ShoppingItem>> =
        shoppingDao.observeShoppingItems()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    suspend fun confirmPlannedMealConsumed(
        entryId: Long,
        date: LocalDate,
        evaluateGoalsCallback: suspend (LocalDate) -> Unit
    ) = withContext(ioDispatcher) {
        foodDao.markPlannedAsConsumed(entryId, System.currentTimeMillis())
        evaluateGoalsCallback(date)
        widgetRefresher.refreshWidgets()
    }

    suspend fun addWorkoutSet(
        taskId: Long,
        value: Double,
        note: String = "",
        evaluateGoalsCallback: suspend (LocalDate) -> Unit
    ) = withContext(ioDispatcher) {
        if (value <= 0.0) return@withContext
        val task = plannerDao.getTaskById(taskId)?.toDomain() ?: return@withContext
        val nextSet = WorkoutSetEntry(
            setNumber = task.setLogs.size + 1,
            value = value,
            note = note.trim(),
            recordedAtMillis = System.currentTimeMillis()
        )
        val updatedSets = task.setLogs + nextSet
        val totalFromSets = updatedSets.sumOf { it.value }
        val newCurrent = maxOf(task.currentValue + value, totalFromSets)
        val completed = newCurrent >= task.targetValue
        plannerDao.updateTask(
            task.copy(
                setLogs = updatedSets,
                currentValue = newCurrent,
                isCompleted = completed,
                completedAtMillis = if (completed) (task.completedAtMillis ?: System.currentTimeMillis()) else null
            ).toEntity()
        )
        evaluateGoalsCallback(LocalDate.ofEpochDay(task.dateEpochDay))
        widgetRefresher.refreshWidgets()
    }

    suspend fun removeLastWorkoutSet(
        taskId: Long,
        evaluateGoalsCallback: suspend (LocalDate) -> Unit
    ) = withContext(ioDispatcher) {
        val task = plannerDao.getTaskById(taskId)?.toDomain() ?: return@withContext
        if (task.setLogs.isEmpty()) return@withContext
        val removed = task.setLogs.last()
        val remaining = task.setLogs.dropLast(1)
        val newCurrent = (task.currentValue - removed.value).coerceAtLeast(remaining.sumOf { it.value })
        val completed = newCurrent >= task.targetValue && task.targetValue > 0.0
        plannerDao.updateTask(
            task.copy(
                setLogs = remaining,
                currentValue = newCurrent,
                isCompleted = completed,
                completedAtMillis = if (completed) task.completedAtMillis else null
            ).toEntity()
        )
        evaluateGoalsCallback(LocalDate.ofEpochDay(task.dateEpochDay))
        widgetRefresher.refreshWidgets()
    }

    suspend fun generateShoppingListFromPlanning(
        startDate: LocalDate,
        daysAhead: Int = 7,
        exclusions: List<String> = emptyList(),
        variationSeed: Long = System.currentTimeMillis()
    ): Int =
        withContext(ioDispatcher) {
            seeder.ensureSeeded()
            val startEpoch = startDate.toEpochDay()
            val endEpoch = startDate.plusDays((daysAhead - 1).coerceAtLeast(0).toLong()).toEpochDay()
            val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
            val targets = NutritionCalculator.calculateDailyTargets(profile)
            val allFoods = foodDao.getAllFoodsOnce().map { it.toDomain() }
            val plannedLogs = foodDao.getPlannedLogsInRangeOnce(startEpoch, endEpoch).map { it.toDomain() }
            val upcomingTasks = plannerDao.getTasksInRangeOnce(startEpoch, endEpoch).map { it.toDomain() }
            val recentLogs = foodDao.observeLogsInRange(startEpoch - 7L, startEpoch).let {
                foodDao.getLogsForDateOnce(startEpoch).map { e -> e.foodNameSnapshot.lowercase() }.toSet()
            }
            val generated = ShoppingListGenerator.generatePersonalizedShoppingList(
                weekStartEpochDay = startEpoch,
                daysAhead = daysAhead,
                profile = profile,
                targets = targets,
                allFoods = allFoods,
                plannedMeals = plannedLogs,
                upcomingTasks = upcomingTasks,
                recentConsumedNames = recentLogs,
                exclusions = exclusions,
                variationSeed = variationSeed
            )
            database.withTransaction {
                shoppingDao.clearAutoShoppingItems()
                if (generated.isNotEmpty()) {
                    shoppingDao.insertShoppingItems(generated.map { it.toEntity() })
                }
            }
            generated.size
        }

    suspend fun replaceShoppingItem(
        item: ShoppingItem,
        exclusions: List<String>,
        daysAhead: Int = 7
    ): ShoppingItem? = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val allFoods = foodDao.getAllFoodsOnce().map { it.toDomain() }
        val currentItems = shoppingDao.getAllShoppingItemsOnce().map { it.toDomain() }
        val replacement = ShoppingListGenerator.pickReplacementItem(
            itemToReplace = item,
            existingItems = currentItems,
            allFoods = allFoods,
            profile = profile,
            targets = targets,
            daysAhead = daysAhead,
            exclusions = exclusions,
            variationSeed = System.nanoTime()
        ) ?: return@withContext null

        database.withTransaction {
            shoppingDao.deleteShoppingItem(item.id)
            shoppingDao.upsertShoppingItem(replacement.toEntity())
        }
        replacement
    }

    suspend fun updateShoppingItemQuantity(id: Long, newQuantityText: String) = withContext(ioDispatcher) {
        val clean = newQuantityText.trim()
        if (clean.isNotBlank()) {
            shoppingDao.updateShoppingQuantity(id, clean)
        }
    }

    suspend fun addManualShoppingItem(name: String, quantityText: String) = withContext(ioDispatcher) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@withContext
        shoppingDao.upsertShoppingItem(
            ShoppingItem(
                name = cleanName,
                brand = "Manuel",
                totalQuantityText = quantityText.trim().ifBlank { "1 unité" },
                mealSlotsSummary = "Ajout personnel",
                weekStartEpochDay = LocalDate.now().toEpochDay(),
                isManual = true
            ).toEntity()
        )
    }

    suspend fun toggleShoppingItem(id: Long, checked: Boolean) = withContext(ioDispatcher) {
        shoppingDao.setShoppingItemChecked(id, checked)
    }

    suspend fun clearCheckedShoppingItems() = withContext(ioDispatcher) {
        shoppingDao.clearCheckedShoppingItems()
    }

    suspend fun deleteShoppingItem(id: Long) = withContext(ioDispatcher) {
        shoppingDao.deleteShoppingItem(id)
    }

    suspend fun exportFullBackupJson(): String = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        val customFoods = foodDao.getAllFoodsOnce().map { it.toDomain() }
            .filter { it.source != FoodSource.CURATED || it.isFavorite }
        val backup = VitalPulseBackup(
            exportedAtMillis = System.currentTimeMillis(),
            profile = profile,
            customFoods = customFoods,
            foodLogs = foodDao.getAllLogsOnce().map { it.toDomain() },
            templates = plannerDao.getActiveTemplatesOnce().map { it.toDomain() },
            tasks = plannerDao.getAllTasksOnce().map { it.toDomain() },
            dayOverrides = plannerDao.getAllOverridesOnce().map { it.toDomain() },
            blueprints = plannerDao.getAllBlueprintsOnce().map { it.toDomain() },
            goals = goalDao.getGoalsOnce().map { it.toDomain() },
            weightEntries = profileDao.getAllWeightEntriesOnce().map { it.toDomain() },
            mealCombos = foodDao.getAllMealCombosOnce().map { it.toDomain() },
            shoppingItems = shoppingDao.getAllShoppingItemsOnce().map { it.toDomain() }
        )
        json.encodeToString(backup)
    }

    suspend fun importFullBackupJson(rawJson: String, replaceExisting: Boolean): Result<Unit> =
        withContext(ioDispatcher) {
            runCatching {
                val backup = json.decodeFromString<VitalPulseBackup>(rawJson)
                database.withTransaction {
                    if (replaceExisting) {
                        foodDao.deleteAllFoodLogs()
                        foodDao.deleteCustomFoods()
                        foodDao.deleteAllMealCombos()
                        plannerDao.deleteAllTasks()
                        plannerDao.deleteAllTemplates()
                        plannerDao.deleteAllOverrides()
                        plannerDao.deleteAllBlueprints()
                        goalDao.deleteAllMilestoneLogs()
                        goalDao.deleteAllGoals()
                        profileDao.deleteAllWeightEntries()
                        shoppingDao.deleteAllShoppingItems()
                    }
                    profileDao.upsertProfile(backup.profile.toEntity())
                    backup.customFoods.forEach { food ->
                        if (food.source == FoodSource.CUSTOM) {
                            foodDao.upsertFood(food.copy(id = 0L).toEntity())
                        }
                    }
                    if (backup.templates.isNotEmpty()) {
                        plannerDao.insertTemplates(backup.templates.map { it.copy(id = 0L).toEntity() })
                    }
                    backup.dayOverrides.forEach { plannerDao.upsertDayOverride(it.toEntity()) }
                    backup.blueprints.forEach { plannerDao.insertBlueprint(it.copy(id = 0L).toEntity()) }
                    if (backup.goals.isNotEmpty()) {
                        goalDao.insertGoals(backup.goals.map { it.copy(id = 0L).toEntity() })
                    }
                    backup.foodLogs.forEach { foodDao.insertLogEntry(it.copy(id = 0L).toEntity()) }
                    if (backup.tasks.isNotEmpty()) {
                        plannerDao.insertTasks(backup.tasks.map { it.copy(id = 0L).toEntity() })
                    }
                    backup.weightEntries.forEach { profileDao.upsertWeightEntry(it.copy(id = 0L).toEntity()) }
                    backup.mealCombos.forEach { foodDao.upsertMealCombo(it.copy(id = 0L).toEntity()) }
                    if (backup.shoppingItems.isNotEmpty()) {
                        shoppingDao.insertShoppingItems(backup.shoppingItems.map { it.copy(id = 0L).toEntity() })
                    }
                }
                if (replaceExisting) {
                    seeder.ensureSeeded()
                }
                widgetRefresher.refreshWidgets()
            }
        }
}

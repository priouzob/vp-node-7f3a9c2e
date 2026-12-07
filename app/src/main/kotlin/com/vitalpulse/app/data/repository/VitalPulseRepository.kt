package com.vitalpulse.app.data.repository

import com.vitalpulse.app.data.local.dao.FoodDao
import com.vitalpulse.app.data.local.dao.GoalDao
import com.vitalpulse.app.data.local.dao.PlannerDao
import com.vitalpulse.app.data.local.dao.ProfileDao
import com.vitalpulse.app.data.local.mapper.toDomain
import com.vitalpulse.app.data.local.mapper.toEntity
import com.vitalpulse.app.data.local.seed.CuratedDataSeeder
import com.vitalpulse.app.data.remote.OpenFoodFactsClient
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.GoalProgressEvaluator
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.SchedulePlannerEngine
import com.vitalpulse.app.domain.calculator.pureWaterMl
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalMilestoneLog
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealComboIngredient
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeightEntry
import com.vitalpulse.app.widget.NoOpWidgetRefresher
import com.vitalpulse.app.widget.WidgetRefresher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class VitalPulseBackup(
    val exportedAtMillis: Long,
    val profile: UserProfile,
    val customFoods: List<FoodItem>,
    val foodLogs: List<FoodLogEntry>,
    val templates: List<TaskTemplate>,
    val tasks: List<DailyTaskInstance>,
    val dayOverrides: List<DayOverride>,
    val blueprints: List<DayBlueprint>,
    val goals: List<GoalItem>,
    val weightEntries: List<WeightEntry> = emptyList(),
    val mealCombos: List<MealCombo> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList()
)

data class WidgetTodaySnapshot(
    val kcalToday: Int,
    val targetKcal: Int,
    val waterMlToday: Int,
    val targetWaterMl: Int,
    val pendingTasks: List<DailyTaskInstance>,
    val completedTasksCount: Int,
    val totalTasksCount: Int
)

data class ReminderCheckSnapshot(
    val waterLoggedTodayMl: Int,
    val targetWaterMl: Int,
    val pendingActiveTasksCount: Int,
    val uncheckedDailyStreaksCount: Int
)

@Singleton
class VitalPulseRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val foodDao: FoodDao,
    private val plannerDao: PlannerDao,
    private val goalDao: GoalDao,
    private val seeder: CuratedDataSeeder,
    private val offClient: OpenFoodFactsClient,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val widgetRefresher: WidgetRefresher = NoOpWidgetRefresher
) {
    private val taskGenerationMutex = Mutex()
    private val cacheScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val sharedAllFoodsFlow: SharedFlow<List<FoodItem>> =
        foodDao.observeAllFoods()
            .onStart { seeder.ensureSeeded() }
            .map { list ->
                val domainList = list.map { it.toDomain() }
                FoodSearchMatcher.warmIndex(domainList)
                domainList
            }
            .flowOn(ioDispatcher)
            .shareIn(
                scope = cacheScope,
                started = SharingStarted.WhileSubscribed(
                    stopTimeoutMillis = 60_000L,
                    replayExpirationMillis = 120_000L
                ),
                replay = 1
            )

    fun observeProfile(): Flow<UserProfile> =
        profileDao.observeProfile()
            .onStart { seeder.ensureSeeded() }
            .map { it?.toDomain() ?: UserProfile() }

    suspend fun saveProfile(profile: UserProfile) = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        profileDao.upsertProfile(profile.toEntity())
    }

    fun observeAllFoods(): Flow<List<FoodItem>> = sharedAllFoodsFlow

    suspend fun toggleFoodFavorite(foodId: Long, favorite: Boolean) = withContext(ioDispatcher) {
        foodDao.setFavorite(foodId, favorite)
    }

    suspend fun saveCustomFood(food: FoodItem): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val withSource = food.copy(source = if (food.id == 0L) FoodSource.CUSTOM else food.source)
        foodDao.upsertFood(withSource.toEntity())
    }

    suspend fun searchOpenFoodFacts(query: String): Result<List<FoodItem>> {
        return offClient.searchProducts(query)
    }

    suspend fun lookupBarcodeOpenFoodFacts(barcode: String): Result<FoodItem?> = withContext(ioDispatcher) {
        val local = foodDao.getFoodByBarcode(barcode.trim())
        if (local != null) return@withContext Result.success(local.toDomain())
        offClient.lookupBarcode(barcode)
    }

    suspend fun cacheRemoteFood(food: FoodItem): FoodItem = withContext(ioDispatcher) {
        val existingByKey = food.externalKey?.let { foodDao.getFoodByExternalKey(it) }
        val existingByBarcode = food.barcode?.let { foodDao.getFoodByBarcode(it) }
        val existing = existingByKey ?: existingByBarcode
        if (existing != null) {
            return@withContext existing.toDomain()
        }
        val insertedId = foodDao.upsertFood(food.toEntity())
        food.copy(id = insertedId)
    }

    fun observeLogsForDate(date: LocalDate): Flow<List<FoodLogEntry>> =
        foodDao.observeLogsForDate(date.toEpochDay())
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    fun observeLogsInRange(start: LocalDate, end: LocalDate): Flow<List<FoodLogEntry>> =
        foodDao.observeLogsInRange(start.toEpochDay(), end.toEpochDay())
            .map { list -> list.map { it.toDomain() } }

    suspend fun logFoodIntake(
        date: LocalDate,
        mealSlot: MealSlot,
        food: FoodItem,
        amountGramsOrMl: Double,
        quantityLabel: String,
        linkedTaskInstanceId: Long? = null,
        isPlanned: Boolean = false
    ): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val savedFood = if (food.id == 0L) cacheRemoteFood(food) else food
        val resolvedSlot = FoodSearchMatcher.resolveDrinkTargetSlot(savedFood, mealSlot)
        val rawComputed = NutritionCalculator.computeFoodNutrition(savedFood, amountGramsOrMl)
        val computed = if (FoodSearchMatcher.isDrink(savedFood) && !FoodSearchMatcher.isPureWater(savedFood)) {
            rawComputed.copy(waterMl = 0)
        } else {
            rawComputed
        }
        val entry = FoodLogEntry(
            dateEpochDay = date.toEpochDay(),
            mealSlot = resolvedSlot,
            foodId = savedFood.id,
            foodNameSnapshot = savedFood.name,
            brandSnapshot = savedFood.brand,
            quantityLabel = quantityLabel,
            amountGramsOrMl = amountGramsOrMl,
            isLiquid = savedFood.isLiquid,
            nutrition = computed,
            linkedTaskInstanceId = linkedTaskInstanceId,
            loggedAtMillis = System.currentTimeMillis(),
            isPlanned = isPlanned
        )
        val id = foodDao.insertLogEntry(entry.toEntity())
        if (!isPlanned) {
            evaluateDailyLinkedGoals(date)
        }
        widgetRefresher.refreshWidgets()
        id
    }

    suspend fun deleteFoodLogEntry(entryId: Long, date: LocalDate) = withContext(ioDispatcher) {
        foodDao.deleteLogEntry(entryId)
        evaluateDailyLinkedGoals(date)
        widgetRefresher.refreshWidgets()
    }

    suspend fun addWaterIntake(
        date: LocalDate,
        deltaMl: Int,
        bottleName: String? = null
    ) = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        if (deltaMl == 0) return@withContext
        val epochDay = date.toEpochDay()
        ensureTasksGeneratedForDate(date)

        if (deltaMl > 0) {
            val cleanBottle = bottleName?.trim()?.takeIf { it.isNotBlank() }
            val waterFood = if (cleanBottle == null) {
                foodDao.getFoodByExternalKey("eau_robinet")?.toDomain()
            } else {
                null
            }
            val label = NumberFormatters.formatMlOrCl(deltaMl)
            val snapshotName = if (cleanBottle != null) {
                "Eau en bouteille · $cleanBottle ($label)"
            } else {
                "Eau du robinet ($label)"
            }
            val snapshotBrand = cleanBottle ?: "Eau du robinet"
            val entry = FoodLogEntry(
                dateEpochDay = epochDay,
                mealSlot = MealSlot.EAU,
                foodId = waterFood?.id,
                foodNameSnapshot = snapshotName,
                brandSnapshot = snapshotBrand,
                quantityLabel = label,
                amountGramsOrMl = deltaMl.toDouble(),
                isLiquid = true,
                nutrition = NutritionTotals(waterMl = deltaMl),
                loggedAtMillis = System.currentTimeMillis()
            )
            foodDao.insertLogEntry(entry.toEntity())
        } else {
            // Subtract from the most recent quick water log on that date
            val removeTarget = -deltaMl
            val waterLogs = foodDao.getLogsForDateOnce(epochDay)
                .filter { !it.isPlanned && it.waterMl > 0 && it.kcal == 0.0 }
                .sortedByDescending { it.loggedAtMillis }
            var remaining = removeTarget
            for (log in waterLogs) {
                if (remaining <= 0) break
                if (log.waterMl <= remaining) {
                    foodDao.deleteLogEntry(log.id)
                    remaining -= log.waterMl
                } else {
                    val left = log.waterMl - remaining
                    foodDao.updateLogEntry(
                        log.copy(
                            waterMl = left,
                            amountGramsOrMl = left.toDouble(),
                            quantityLabel = NumberFormatters.formatMlOrCl(left),
                            foodNameSnapshot = "Eau (${NumberFormatters.formatMlOrCl(left)})"
                        )
                    )
                    remaining = 0
                }
            }
        }

        // Sync any HYDRATION tasks on that date
        val hydrationTasks = plannerDao.getTasksForDateOnce(epochDay)
            .map { it.toDomain() }
            .filter { it.taskType == TaskType.HYDRATION }
        val totalWaterToday = foodDao.getLogsForDateOnce(epochDay)
            .filter { !it.isPlanned }
            .sumOf { it.toDomain().pureWaterMl() }
        for (task in hydrationTasks) {
            val newVal = totalWaterToday.toDouble().coerceAtLeast(0.0)
            val done = newVal >= task.targetValue
            plannerDao.updateTask(
                task.copy(
                    currentValue = newVal,
                    isCompleted = done,
                    completedAtMillis = if (done) (task.completedAtMillis ?: System.currentTimeMillis()) else null
                ).toEntity()
            )
        }
        evaluateDailyLinkedGoals(date)
        widgetRefresher.refreshWidgets()
    }

    fun observeTemplates(): Flow<List<TaskTemplate>> =
        plannerDao.observeTemplates()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    suspend fun saveTemplate(template: TaskTemplate): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val id = plannerDao.upsertTemplate(template.toEntity())
        // Regenerate today's pending tasks cleanly
        ensureTasksGeneratedForDate(LocalDate.now())
        id
    }

    suspend fun deleteTemplate(templateId: Long) = withContext(ioDispatcher) {
        plannerDao.deleteUncompletedByTemplateFromDate(templateId, LocalDate.now().toEpochDay())
        plannerDao.deleteTemplate(templateId)
    }

    fun observeTasksForDate(date: LocalDate): Flow<List<DailyTaskInstance>> =
        plannerDao.observeTasksForDate(date.toEpochDay())
            .onStart {
                seeder.ensureSeeded()
                ensureTasksGeneratedForDate(date)
            }
            .map { list -> list.map { it.toDomain() } }

    fun observeTasksInRange(start: LocalDate, end: LocalDate): Flow<List<DailyTaskInstance>> =
        plannerDao.observeTasksInRange(start.toEpochDay(), end.toEpochDay())
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    fun observeDayOverride(date: LocalDate): Flow<DayOverride?> =
        plannerDao.observeDayOverride(date.toEpochDay()).map { it?.toDomain() }

    fun observeOverridesInRange(start: LocalDate, end: LocalDate): Flow<List<DayOverride>> =
        plannerDao.observeOverridesInRange(start.toEpochDay(), end.toEpochDay())
            .map { list -> list.map { it.toDomain() } }

    fun observeBlueprints(): Flow<List<DayBlueprint>> =
        plannerDao.observeBlueprints()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    suspend fun ensureTasksGeneratedForDate(date: LocalDate) = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        taskGenerationMutex.withLock {
            val epochDay = date.toEpochDay()
            val templates = plannerDao.getActiveTemplatesOnce().map { it.toDomain() }
            var existing = plannerDao.getTasksForDateOnce(epochDay).map { it.toDomain() }
            val duplicateIds = SchedulePlannerEngine.findDuplicateTaskIdsToRemove(existing)
            if (duplicateIds.isNotEmpty()) {
                duplicateIds.chunked(200).forEach { chunk -> plannerDao.deleteTasksByIds(chunk) }
                existing = plannerDao.getTasksForDateOnce(epochDay).map { it.toDomain() }
            }
            val dayOverride = plannerDao.getDayOverrideOnce(epochDay)?.toDomain()

            val missing = SchedulePlannerEngine.computeNewInstancesForDate(
                date = date,
                templates = templates,
                existingForDate = existing,
                dayOverride = dayOverride
            )
            if (missing.isNotEmpty()) {
                val totalWater = foodDao.getLogsForDateOnce(epochDay)
                    .filter { !it.isPlanned }
                    .sumOf { it.toDomain().pureWaterMl() }
                val synced = missing.map { inst ->
                    if (inst.taskType == TaskType.HYDRATION && totalWater > 0) {
                        val done = totalWater >= inst.targetValue
                        inst.copy(
                            currentValue = totalWater.toDouble(),
                            isCompleted = done,
                            completedAtMillis = if (done) System.currentTimeMillis() else null
                        )
                    } else {
                        inst
                    }
                }
                plannerDao.insertTasks(synced.map { it.toEntity() })
            }
        }
    }

    suspend fun setDayRestOverride(date: LocalDate, isRestDay: Boolean) = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val epochDay = date.toEpochDay()
        plannerDao.upsertDayOverride(
            DayOverride(
                dateEpochDay = epochDay,
                isRestDay = isRestDay,
                label = if (isRestDay) "Jour de repos" else "Journée active"
            ).toEntity()
        )
        ensureTasksGeneratedForDate(date)
        val tasks = plannerDao.getTasksForDateOnce(epochDay).map { it.toDomain() }
        for (task in tasks) {
            if (task.skipOnRestDays) {
                plannerDao.updateTask(task.copy(isSkippedForRest = isRestDay).toEntity())
            }
        }
    }

    suspend fun addCustomTaskInstance(instance: DailyTaskInstance): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        plannerDao.upsertTask(instance.toEntity())
    }

    suspend fun updateTaskInstance(instance: DailyTaskInstance) = withContext(ioDispatcher) {
        plannerDao.updateTask(instance.toEntity())
    }

    suspend fun deleteTaskInstance(instanceId: Long) = withContext(ioDispatcher) {
        foodDao.deleteByLinkedTask(instanceId)
        plannerDao.deleteTask(instanceId)
        widgetRefresher.refreshWidgets()
    }

    suspend fun incrementTask(taskId: Long, delta: Double) = withContext(ioDispatcher) {
        val entity = plannerDao.getTaskById(taskId) ?: return@withContext
        val task = entity.toDomain()
        val date = LocalDate.ofEpochDay(task.dateEpochDay)

        if (task.taskType == TaskType.HYDRATION) {
            addWaterIntake(date, delta.toInt())
            return@withContext
        }

        val nextVal = (task.currentValue + delta).coerceAtLeast(0.0)
        val completed = nextVal >= task.targetValue
        var updated = task.copy(
            currentValue = nextVal,
            isCompleted = completed,
            completedAtMillis = if (completed) (task.completedAtMillis ?: System.currentTimeMillis()) else null
        )

        if (task.taskType == TaskType.NUTRITION && task.linkedFoodId != null) {
            updated = syncLinkedNutritionEntry(updated, date)
        }
        plannerDao.updateTask(updated.toEntity())
        evaluateDailyLinkedGoals(date)
        widgetRefresher.refreshWidgets()
    }

    suspend fun toggleTaskCompleted(taskId: Long) = withContext(ioDispatcher) {
        val entity = plannerDao.getTaskById(taskId) ?: return@withContext
        val task = entity.toDomain()
        val date = LocalDate.ofEpochDay(task.dateEpochDay)

        if (task.taskType == TaskType.HYDRATION) {
            val delta = if (task.isCompleted) {
                -task.currentValue.toInt()
            } else {
                (task.targetValue - task.currentValue).toInt().coerceAtLeast(0)
            }
            addWaterIntake(date, delta)
            return@withContext
        }

        val nowCompleted = !task.isCompleted
        var updated = task.copy(
            isCompleted = nowCompleted,
            currentValue = if (nowCompleted) task.targetValue else 0.0,
            completedAtMillis = if (nowCompleted) System.currentTimeMillis() else null
        )
        if (task.taskType == TaskType.NUTRITION && task.linkedFoodId != null) {
            updated = syncLinkedNutritionEntry(updated, date)
        }
        plannerDao.updateTask(updated.toEntity())
        evaluateDailyLinkedGoals(date)
        widgetRefresher.refreshWidgets()
    }

    private suspend fun syncLinkedNutritionEntry(
        task: DailyTaskInstance,
        date: LocalDate
    ): DailyTaskInstance {
        val foodEntity = task.linkedFoodId?.let { foodDao.getFoodById(it) } ?: return task
        val food = foodEntity.toDomain()
        val amount = task.linkedFoodAmountGramsOrMl ?: task.targetValue
        val mealSlot = FoodSearchMatcher.resolveDrinkTargetSlot(
            food = food,
            requestedSlot = task.linkedMealSlot ?: MealSlot.COLLATION
        )

        return if (task.isCompleted && task.linkedFoodEntryId == null) {
            val entryId = logFoodIntake(
                date = date,
                mealSlot = mealSlot,
                food = food,
                amountGramsOrMl = amount,
                quantityLabel = NumberFormatters.formatAmountWithUnit(amount, task.unit),
                linkedTaskInstanceId = task.id
            )
            task.copy(linkedFoodEntryId = entryId)
        } else if (!task.isCompleted && task.linkedFoodEntryId != null) {
            foodDao.deleteLogEntry(task.linkedFoodEntryId)
            task.copy(linkedFoodEntryId = null)
        } else {
            task
        }
    }

    suspend fun duplicateTaskToDates(
        source: DailyTaskInstance,
        targetDates: List<LocalDate>,
        newTitle: String?,
        newTargetValue: Double?,
        progressiveStepDeltaPerDay: Double
    ): Int = withContext(ioDispatcher) {
        val overrides = targetDates.associate { date ->
            val epoch = date.toEpochDay()
            epoch to (plannerDao.getDayOverrideOnce(epoch)?.toDomain() ?: DayOverride(epoch))
        }
        val duplicated = SchedulePlannerEngine.duplicateTaskToDates(
            source = source,
            targetDates = targetDates,
            newTitle = newTitle,
            newTargetValue = newTargetValue,
            progressiveStepDeltaPerDay = progressiveStepDeltaPerDay,
            skipRestDayOverrides = overrides
        )
        if (duplicated.isNotEmpty()) {
            plannerDao.insertTasks(duplicated.map { it.toEntity() })
        }
        duplicated.size
    }

    suspend fun duplicateDayToDates(
        sourceDate: LocalDate,
        targetDates: List<LocalDate>,
        includeSportTasks: Boolean,
        sportMultiplier: Double
    ): Int = withContext(ioDispatcher) {
        ensureTasksGeneratedForDate(sourceDate)
        val sourceTasks = plannerDao.getTasksForDateOnce(sourceDate.toEpochDay()).map { it.toDomain() }
        val overrides = targetDates.associate { date ->
            val epoch = date.toEpochDay()
            epoch to (plannerDao.getDayOverrideOnce(epoch)?.toDomain() ?: DayOverride(epoch))
        }
        val duplicated = SchedulePlannerEngine.duplicateDayToDates(
            sourceTasks = sourceTasks,
            targetDates = targetDates,
            dayOverrides = overrides,
            includeSportTasks = includeSportTasks,
            sportMultiplier = sportMultiplier
        )
        if (duplicated.isNotEmpty()) {
            plannerDao.insertTasks(duplicated.map { it.toEntity() })
        }
        duplicated.size
    }

    suspend fun saveDayAsBlueprint(date: LocalDate, name: String, description: String) = withContext(ioDispatcher) {
        ensureTasksGeneratedForDate(date)
        val tasks = plannerDao.getTasksForDateOnce(date.toEpochDay()).map { it.toDomain() }
        val dayOverride = plannerDao.getDayOverrideOnce(date.toEpochDay())?.toDomain()
        val blueprint = DayBlueprint(
            name = name.trim(),
            description = description.trim(),
            isRestDayBlueprint = dayOverride?.isRestDay == true,
            items = tasks.filter { !it.isSkippedForRest }.map {
                com.vitalpulse.app.domain.model.BlueprintItemSpec(
                    title = it.title,
                    notes = it.notes,
                    category = it.category,
                    taskType = it.taskType,
                    targetValue = it.targetValue,
                    unit = it.unit,
                    stepValue = it.stepValue,
                    quickPresets = it.quickPresets,
                    linkedFoodId = it.linkedFoodId,
                    linkedFoodName = it.linkedFoodName,
                    linkedFoodAmountGramsOrMl = it.linkedFoodAmountGramsOrMl,
                    linkedMealSlot = it.linkedMealSlot,
                    skipOnRestDays = it.skipOnRestDays,
                    scheduledTime = it.scheduledTime
                )
            }
        )
        plannerDao.insertBlueprint(blueprint.toEntity())
    }

    suspend fun applyBlueprintToDates(blueprint: DayBlueprint, dates: List<LocalDate>) = withContext(ioDispatcher) {
        for (date in dates) {
            val epochDay = date.toEpochDay()
            if (blueprint.isRestDayBlueprint) {
                setDayRestOverride(date, true)
            }
            val instances = blueprint.items.mapIndexed { idx, spec ->
                DailyTaskInstance(
                    dateEpochDay = epochDay,
                    templateId = null,
                    title = spec.title,
                    notes = spec.notes,
                    category = spec.category,
                    taskType = spec.taskType,
                    currentValue = 0.0,
                    targetValue = spec.targetValue,
                    unit = spec.unit,
                    stepValue = spec.stepValue,
                    quickPresets = spec.quickPresets,
                    linkedFoodId = spec.linkedFoodId,
                    linkedFoodName = spec.linkedFoodName,
                    linkedFoodAmountGramsOrMl = spec.linkedFoodAmountGramsOrMl,
                    linkedMealSlot = spec.linkedMealSlot,
                    skipOnRestDays = spec.skipOnRestDays,
                    scheduledTime = spec.scheduledTime,
                    isSkippedForRest = blueprint.isRestDayBlueprint && spec.skipOnRestDays,
                    sortOrder = idx
                )
            }
            plannerDao.insertTasks(instances.map { it.toEntity() })
        }
    }

    suspend fun deleteBlueprint(id: Long) = withContext(ioDispatcher) {
        plannerDao.deleteBlueprint(id)
    }

    fun observeGoals(): Flow<List<GoalItem>> =
        goalDao.observeGoals()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    fun observeGoalLogs(goalId: Long): Flow<List<GoalMilestoneLog>> =
        goalDao.observeMilestoneLogs(goalId).map { list -> list.map { it.toDomain() } }

    suspend fun saveGoal(goal: GoalItem): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val withTime = if (goal.createdAtMillis == 0L) {
            goal.copy(createdAtMillis = System.currentTimeMillis())
        } else {
            goal
        }
        goalDao.upsertGoal(withTime.toEntity())
    }

    suspend fun deleteGoal(goalId: Long) = withContext(ioDispatcher) {
        goalDao.deleteGoal(goalId)
    }

    suspend fun updateGoalProgress(
        goalId: Long,
        newValue: Double,
        note: String = "",
        markCompleted: Boolean? = null
    ) = withContext(ioDispatcher) {
        val existing = goalDao.getGoalById(goalId)?.toDomain() ?: return@withContext
        val now = System.currentTimeMillis()
        val clamped = newValue.coerceAtLeast(0.0)
        val completed = markCompleted ?: (clamped >= existing.targetValue)
        val updated = existing.copy(
            currentValue = clamped,
            isCompleted = completed,
            completedAtMillis = if (completed) (existing.completedAtMillis ?: now) else null,
            completionNote = if (note.isNotBlank()) note else existing.completionNote
        )
        goalDao.upsertGoal(updated.toEntity())
        goalDao.insertMilestoneLog(
            GoalMilestoneLog(
                goalId = goalId,
                valueReached = clamped,
                note = note.ifBlank { if (completed) "Objectif accompli !" else "Progression mise à jour" },
                loggedAtMillis = now
            ).toEntity()
        )
    }

    suspend fun toggleGoalDailyStreak(goalId: Long, date: LocalDate = LocalDate.now()) = withContext(ioDispatcher) {
        val existing = goalDao.getGoalById(goalId)?.toDomain() ?: return@withContext
        val updated = GoalProgressEvaluator.toggleManualStreakForDay(
            goal = existing,
            epochDay = date.toEpochDay(),
            nowMillis = System.currentTimeMillis()
        )
        goalDao.upsertGoal(updated.toEntity())
    }

    suspend fun evaluateDailyLinkedGoals(date: LocalDate = LocalDate.now()) = withContext(ioDispatcher) {
        val epochDay = date.toEpochDay()
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        val isRestDay = plannerDao.getDayOverrideOnce(epochDay)?.isRestDay == true
        val targets = NutritionCalculator.calculateDailyTargets(profile, isRestDay = isRestDay)
        val logs = foodDao.getLogsForDateOnce(epochDay).map { it.toDomain() }.filter { !it.isPlanned }
        val tasks = plannerDao.getTasksForDateOnce(epochDay).map { it.toDomain() }.filter { !it.isSkippedForRest }

        val waterToday = logs.sumOf { it.pureWaterMl() }
        val proteinToday = logs.sumOf { it.nutrition.proteinG }
        val kcalToday = logs.sumOf { it.nutrition.kcal }
        val completedTasks = tasks.count { it.isCompleted }
        val now = System.currentTimeMillis()

        val goals = goalDao.getGoalsOnce().map { it.toDomain() }
        for (goal in goals) {
            val evaluated = GoalProgressEvaluator.evaluateDailyCheckIn(
                goal = goal,
                todayEpochDay = epochDay,
                waterMlToday = waterToday,
                proteinGToday = proteinToday,
                targetProteinG = targets.proteinG,
                kcalToday = kcalToday,
                targetKcal = targets.targetKcal,
                completedTasksToday = completedTasks,
                totalTasksToday = tasks.size,
                nowMillis = now
            )
            if (evaluated != goal) {
                goalDao.upsertGoal(evaluated.toEntity())
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(ioDispatcher) {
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
            mealCombos = foodDao.getAllMealCombosOnce().map { it.toDomain() }
        )
        json.encodeToString(backup)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            val backup = json.decodeFromString<VitalPulseBackup>(rawJson)
            profileDao.upsertProfile(backup.profile.toEntity())
            backup.customFoods.forEach { food ->
                if (food.source == FoodSource.CUSTOM) {
                    foodDao.upsertFood(food.copy(id = 0L).toEntity())
                }
            }
            if (backup.templates.isNotEmpty()) {
                plannerDao.insertTemplates(backup.templates.map { it.copy(id = 0L).toEntity() })
            }
            if (backup.dayOverrides.isNotEmpty()) {
                backup.dayOverrides.forEach { plannerDao.upsertDayOverride(it.toEntity()) }
            }
            if (backup.blueprints.isNotEmpty()) {
                backup.blueprints.forEach { plannerDao.insertBlueprint(it.copy(id = 0L).toEntity()) }
            }
            if (backup.goals.isNotEmpty()) {
                goalDao.insertGoals(backup.goals.map { it.copy(id = 0L).toEntity() })
            }
            if (backup.foodLogs.isNotEmpty()) {
                backup.foodLogs.forEach { foodDao.insertLogEntry(it.copy(id = 0L).toEntity()) }
            }
            if (backup.tasks.isNotEmpty()) {
                plannerDao.insertTasks(backup.tasks.map { it.copy(id = 0L).toEntity() })
            }
            val dupTplMap = SchedulePlannerEngine.findDuplicateTemplateIdsToRemove(
                plannerDao.getAllTemplatesOnce().map { it.toDomain() }
            )
            if (dupTplMap.isNotEmpty()) {
                plannerDao.getAllTasksOnce().map { it.toDomain() }.forEach { task ->
                    val keepId = task.templateId?.let { dupTplMap[it] }
                    if (keepId != null) plannerDao.updateTask(task.copy(templateId = keepId).toEntity())
                }
                dupTplMap.keys.chunked(200).forEach { plannerDao.deleteTemplatesByIds(it) }
            }
            val dupTaskIds = SchedulePlannerEngine.findDuplicateTaskIdsToRemove(
                plannerDao.getAllTasksOnce().map { it.toDomain() }
            )
            if (dupTaskIds.isNotEmpty()) {
                dupTaskIds.chunked(200).forEach { plannerDao.deleteTasksByIds(it) }
            }
            if (backup.weightEntries.isNotEmpty()) {
                backup.weightEntries.forEach { profileDao.upsertWeightEntry(it.copy(id = 0L).toEntity()) }
            }
            if (backup.mealCombos.isNotEmpty()) {
                backup.mealCombos.forEach { foodDao.upsertMealCombo(it.copy(id = 0L).toEntity()) }
            }
            widgetRefresher.refreshWidgets()
        }
    }

    fun observeWeightEntries(): Flow<List<WeightEntry>> =
        profileDao.observeWeightEntries()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    suspend fun logWeightEntry(date: LocalDate, weightKg: Double, note: String = ""): Int? = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val cleanWeight = (Math.round(weightKg.coerceIn(30.0, 250.0) * 10.0) / 10.0)
        val epochDay = date.toEpochDay()
        profileDao.upsertWeightEntry(
            WeightEntry(
                dateEpochDay = epochDay,
                weightKg = cleanWeight,
                note = note.trim(),
                recordedAtMillis = System.currentTimeMillis()
            ).toEntity()
        )
        val existingLatestDay = profileDao.getAllWeightEntriesOnce().maxOfOrNull { it.dateEpochDay } ?: epochDay
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        if (profile.autoRecalculateNeedsOnWeightLog && epochDay >= existingLatestDay) {
            val updatedProfile = profile.copy(weightKg = cleanWeight)
            profileDao.upsertProfile(updatedProfile.toEntity())
            widgetRefresher.refreshWidgets()
            NutritionCalculator.calculateDailyTargets(updatedProfile).targetKcal
        } else {
            null
        }
    }

    suspend fun deleteWeightEntry(entryId: Long) = withContext(ioDispatcher) {
        profileDao.deleteWeightEntry(entryId)
    }

    fun observeMealCombos(): Flow<List<MealCombo>> =
        foodDao.observeMealCombos()
            .onStart { seeder.ensureSeeded() }
            .map { list -> list.map { it.toDomain() } }

    suspend fun saveMealCombo(combo: MealCombo): Long = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        foodDao.upsertMealCombo(combo.toEntity())
    }

    suspend fun deleteMealCombo(comboId: Long) = withContext(ioDispatcher) {
        foodDao.deleteMealCombo(comboId)
    }

    suspend fun logMealCombo(date: LocalDate, mealSlot: MealSlot, combo: MealCombo): Int = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val epochDay = date.toEpochDay()
        val now = System.currentTimeMillis()
        var loggedCount = 0
        for (ing in combo.ingredients) {
            val foodDomain = FoodItem(
                id = ing.foodId ?: 0L,
                externalKey = ing.externalKey,
                name = ing.foodName,
                brand = ing.brand,
                isLiquid = ing.isLiquid,
                hydrationContributionFactor = ing.hydrationContributionFactor,
                per100 = ing.per100,
                source = FoodSource.CUSTOM
            )
            val computed = NutritionCalculator.computeFoodNutrition(foodDomain, ing.amountGramsOrMl)
            val label = ing.quantityLabel.ifBlank {
                if (ing.isLiquid) NumberFormatters.formatMlOrCl(ing.amountGramsOrMl.toInt())
                else "${NumberFormatters.formatClean(ing.amountGramsOrMl)} g"
            }
            foodDao.insertLogEntry(
                FoodLogEntry(
                    dateEpochDay = epochDay,
                    mealSlot = mealSlot,
                    foodId = ing.foodId,
                    foodNameSnapshot = ing.foodName,
                    brandSnapshot = ing.brand,
                    quantityLabel = label,
                    amountGramsOrMl = ing.amountGramsOrMl,
                    isLiquid = ing.isLiquid,
                    nutrition = computed,
                    loggedAtMillis = now
                ).toEntity()
            )
            loggedCount++
        }
        evaluateDailyLinkedGoals(date)
        widgetRefresher.refreshWidgets()
        loggedCount
    }

    suspend fun saveDaySlotAsCombo(
        date: LocalDate,
        mealSlot: MealSlot,
        comboName: String
    ): Boolean = withContext(ioDispatcher) {
        val entries = foodDao.getLogsForDateOnce(date.toEpochDay())
            .map { it.toDomain() }
            .filter { it.mealSlot == mealSlot && it.amountGramsOrMl > 0.0 }
        if (entries.isEmpty()) return@withContext false

        val ingredients = entries.map { entry ->
            val factor = 100.0 / entry.amountGramsOrMl
            val per100 = NutritionPer100(
                kcal = entry.nutrition.kcal * factor,
                proteinG = entry.nutrition.proteinG * factor,
                carbsG = entry.nutrition.carbsG * factor,
                sugarsG = entry.nutrition.sugarsG * factor,
                fatsG = entry.nutrition.fatsG * factor,
                saturatedFatsG = entry.nutrition.saturatedFatsG * factor,
                fiberG = entry.nutrition.fiberG * factor,
                saltG = entry.nutrition.saltG * factor,
                calciumMg = entry.nutrition.calciumMg * factor,
                ironMg = entry.nutrition.ironMg * factor,
                vitaminCMg = entry.nutrition.vitaminCMg * factor,
                potassiumMg = entry.nutrition.potassiumMg * factor
            )
            val hydFactor = if (entry.isLiquid && entry.amountGramsOrMl > 0) {
                (entry.nutrition.waterMl / entry.amountGramsOrMl).coerceIn(0.0, 1.0)
            } else 0.0
            MealComboIngredient(
                foodId = entry.foodId,
                foodName = entry.foodNameSnapshot,
                brand = entry.brandSnapshot,
                amountGramsOrMl = entry.amountGramsOrMl,
                isLiquid = entry.isLiquid,
                hydrationContributionFactor = hydFactor,
                per100 = per100,
                quantityLabel = entry.quantityLabel
            )
        }
        foodDao.upsertMealCombo(
            MealCombo(
                name = comboName.trim(),
                description = "${entries.size} éléments · ${mealSlot.labelFr}",
                defaultMealSlot = mealSlot,
                ingredients = ingredients
            ).toEntity()
        )
        true
    }

    suspend fun copyMealsFromPreviousDay(
        sourceDate: LocalDate,
        targetDate: LocalDate,
        slotFilter: MealSlot? = null
    ): Int = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        val sourceEntries = foodDao.getLogsForDateOnce(sourceDate.toEpochDay())
            .map { it.toDomain() }
            .filter { slotFilter == null || it.mealSlot == slotFilter }
            .filter { !((it.mealSlot == MealSlot.EAU || it.mealSlot == MealSlot.BOISSON) && it.nutrition.kcal == 0.0) }
        if (sourceEntries.isEmpty()) return@withContext 0

        val now = System.currentTimeMillis()
        val targetEpoch = targetDate.toEpochDay()
        sourceEntries.forEach { src ->
            foodDao.insertLogEntry(
                src.copy(
                    id = 0L,
                    dateEpochDay = targetEpoch,
                    linkedTaskInstanceId = null,
                    loggedAtMillis = now
                ).toEntity()
            )
        }
        evaluateDailyLinkedGoals(targetDate)
        widgetRefresher.refreshWidgets()
        sourceEntries.size
    }

    suspend fun applyTaskProgressionSuggestion(
        task: DailyTaskInstance,
        suggestedTarget: Double
    ) = withContext(ioDispatcher) {
        val updatedTitle = Regex("\\d+(?:[.,]\\d+)?").find(task.title)?.let { match ->
            val cleanNew = NumberFormatters.formatClean(suggestedTarget)
            task.title.replaceRange(match.range, cleanNew)
        } ?: task.title
        plannerDao.updateTask(
            task.copy(
                targetValue = suggestedTarget,
                title = updatedTitle
            ).toEntity()
        )
        task.templateId?.let { tplId ->
            plannerDao.getTemplateById(tplId)?.toDomain()?.let { tpl ->
                val updatedTplTitle = Regex("\\d+(?:[.,]\\d+)?").find(tpl.title)?.let { m ->
                    tpl.title.replaceRange(m.range, NumberFormatters.formatClean(suggestedTarget))
                } ?: tpl.title
                plannerDao.upsertTemplate(
                    tpl.copy(
                        targetValue = suggestedTarget,
                        title = updatedTplTitle
                    ).toEntity()
                )
            }
        }
        widgetRefresher.refreshWidgets()
    }

    suspend fun getQuickWidgetSnapshot(today: LocalDate = LocalDate.now()): WidgetTodaySnapshot = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        ensureTasksGeneratedForDate(today)
        val epochDay = today.toEpochDay()
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        val isRestDay = plannerDao.getDayOverrideOnce(epochDay)?.isRestDay == true
        val targets = NutritionCalculator.calculateDailyTargets(profile, isRestDay = isRestDay)
        val logs = foodDao.getLogsForDateOnce(epochDay).map { it.toDomain() }.filter { !it.isPlanned }
        val tasks = plannerDao.getTasksForDateOnce(epochDay)
            .map { it.toDomain() }
            .filter { !it.isSkippedForRest }
        val kcalToday = logs.sumOf { it.nutrition.kcal }.toInt()
        val waterToday = logs.sumOf { it.pureWaterMl() }
        WidgetTodaySnapshot(
            kcalToday = kcalToday,
            targetKcal = targets.targetKcal,
            waterMlToday = waterToday,
            targetWaterMl = targets.waterMl,
            pendingTasks = tasks.filter { !it.isCompleted }.take(3),
            completedTasksCount = tasks.count { it.isCompleted },
            totalTasksCount = tasks.size
        )
    }

    suspend fun getReminderCheckSnapshot(today: LocalDate = LocalDate.now()): ReminderCheckSnapshot = withContext(ioDispatcher) {
        seeder.ensureSeeded()
        ensureTasksGeneratedForDate(today)
        val epochDay = today.toEpochDay()
        val profile = profileDao.getProfileOnce()?.toDomain() ?: UserProfile()
        val isRestDay = plannerDao.getDayOverrideOnce(epochDay)?.isRestDay == true
        val targets = NutritionCalculator.calculateDailyTargets(profile, isRestDay = isRestDay)
        val logs = foodDao.getLogsForDateOnce(epochDay).map { it.toDomain() }.filter { !it.isPlanned }
        val tasks = plannerDao.getTasksForDateOnce(epochDay)
            .map { it.toDomain() }
            .filter { !it.isSkippedForRest && !it.isCompleted }
        val goals = goalDao.getGoalsOnce().map { it.toDomain() }
        val uncheckedStreaks = goals.count {
            it.goalType == GoalType.DAILY_STREAK && !it.isCompleted && it.lastCheckedEpochDay != epochDay
        }
        ReminderCheckSnapshot(
            waterLoggedTodayMl = logs.sumOf { it.pureWaterMl() },
            targetWaterMl = targets.waterMl,
            pendingActiveTasksCount = tasks.size,
            uncheckedDailyStreaksCount = uncheckedStreaks
        )
    }
}

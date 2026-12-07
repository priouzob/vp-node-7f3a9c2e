package com.vitalpulse.app.data.local.seed

import android.content.Context
import com.vitalpulse.app.BuildConfig
import com.vitalpulse.app.data.local.dao.FoodDao
import com.vitalpulse.app.data.local.dao.GoalDao
import com.vitalpulse.app.data.local.dao.PlannerDao
import com.vitalpulse.app.data.local.dao.ProfileDao
import com.vitalpulse.app.data.local.mapper.toDomain
import com.vitalpulse.app.data.local.mapper.toEntity
import com.vitalpulse.app.domain.calculator.SchedulePlannerEngine
import com.vitalpulse.app.domain.model.BlueprintItemSpec
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalLinkedMetric
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealComboIngredient
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeekMask
import com.vitalpulse.app.domain.model.WeightEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SeedFoodDto(
    val externalKey: String,
    val name: String,
    val brand: String = "",
    val category: FoodCategory = FoodCategory.PLAT_PREPARE,
    val barcode: String? = null,
    val isLiquid: Boolean = false,
    val defaultServingName: String = "1 portion",
    val defaultServingAmount: Double = 100.0,
    val hydrationContributionFactor: Double = 0.0,
    val per100: NutritionPer100 = NutritionPer100()
)

@Singleton
class CuratedDataSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileDao: ProfileDao,
    private val foodDao: FoodDao,
    private val plannerDao: PlannerDao,
    private val goalDao: GoalDao,
    private val json: Json
) {
    private val mutex = Mutex()
    @Volatile
    private var initialized = false

    suspend fun ensureSeeded() {
        if (initialized) return
        mutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                seedProfileIfEmpty()
                syncCuratedFoodsFromAssets()
                seedStarterMealCombosIfEmpty()
                seedInitialWeightIfEmpty()
                seedStarterTemplatesAndBlueprints()
                cleanupDuplicateTemplatesAndTasks()
                seedStarterGoals()
            }
            initialized = true
        }
    }

    private suspend fun seedProfileIfEmpty() {
        if (profileDao.getProfileOnce() == null) {
            profileDao.upsertProfile(UserProfile().toEntity())
        }
    }

    private suspend fun syncCuratedFoodsFromAssets() {
        val prefs = context.getSharedPreferences("vitalpulse_seeder_meta", Context.MODE_PRIVATE)
        val cachedVersion = prefs.getInt("seeded_version_code", -1)
        val existingCount = foodDao.countFoods()
        if (cachedVersion == BuildConfig.VERSION_CODE && existingCount >= 15_000) {
            return
        }

        val raw = runCatching {
            context.assets.open("foods_catalog.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return
        val dtos = runCatching { json.decodeFromString<List<SeedFoodDto>>(raw) }.getOrDefault(emptyList())
        if (dtos.isEmpty()) return

        val existingKeys = foodDao.getAllFoodsOnce().mapNotNull { it.externalKey }.toHashSet()
        val missingEntities = dtos
            .asSequence()
            .filter { it.externalKey !in existingKeys }
            .map { dto ->
                FoodItem(
                    externalKey = dto.externalKey,
                    name = dto.name,
                    brand = dto.brand,
                    category = dto.category,
                    barcode = dto.barcode,
                    isLiquid = dto.isLiquid,
                    defaultServingName = dto.defaultServingName,
                    defaultServingAmount = dto.defaultServingAmount,
                    hydrationContributionFactor = dto.hydrationContributionFactor,
                    per100 = dto.per100,
                    isFavorite = dto.externalKey in DEFAULT_FAVORITE_KEYS,
                    source = FoodSource.CURATED
                ).toEntity()
            }
            .toList()
        if (missingEntities.isNotEmpty()) {
            missingEntities.chunked(500).forEach { chunk ->
                foodDao.insertFoodsIgnore(chunk)
            }
        }
        prefs.edit()
            .putInt("seeded_version_code", BuildConfig.VERSION_CODE)
            .apply()
    }

    suspend fun upsertRemoteFoodCatalog(rawJson: String): Int = withContext(Dispatchers.IO) {
        val dtos = json.decodeFromString<List<SeedFoodDto>>(rawJson)
        if (dtos.isEmpty()) return@withContext 0
        val existingByKey = foodDao.getAllFoodsOnce()
            .mapNotNull { entity -> entity.externalKey?.let { it to entity } }
            .toMap()

        val toInsert = ArrayList<com.vitalpulse.app.data.local.entity.FoodItemEntity>()
        var syncedCount = 0
        for (dto in dtos) {
            val existing = existingByKey[dto.externalKey]
            val entity = FoodItem(
                id = existing?.id ?: 0L,
                externalKey = dto.externalKey,
                name = dto.name,
                brand = dto.brand,
                category = dto.category,
                barcode = dto.barcode,
                isLiquid = dto.isLiquid,
                defaultServingName = dto.defaultServingName,
                defaultServingAmount = dto.defaultServingAmount,
                hydrationContributionFactor = dto.hydrationContributionFactor,
                per100 = dto.per100,
                isFavorite = existing?.isFavorite ?: (dto.externalKey in DEFAULT_FAVORITE_KEYS),
                source = FoodSource.CURATED
            ).toEntity()
            if (existing == null) {
                toInsert.add(entity)
                syncedCount++
            } else if (existing != entity) {
                foodDao.updateFood(entity)
                syncedCount++
            }
        }
        if (toInsert.isNotEmpty()) {
            toInsert.chunked(500).forEach { chunk ->
                foodDao.insertFoodsIgnore(chunk)
            }
        }
        syncedCount
    }

    private suspend fun seedStarterMealCombosIfEmpty() {
        if (foodDao.countMealCombos() > 0) return
        val milk = foodDao.getFoodByExternalKey("lait_demi_ecreme_lactel")?.toComboIngredient(300.0, "30 cl")
        val oats = foodDao.getFoodByExternalKey("flocons_avoine_quaker")?.toComboIngredient(60.0, "60 g")
        val banana = foodDao.getFoodByExternalKey("banane_fraiche")?.toComboIngredient(120.0, "1 banane (120 g)")
        val breakfastIngredients = listOfNotNull(milk, oats, banana)
        if (breakfastIngredients.isNotEmpty()) {
            foodDao.upsertMealCombo(
                MealCombo(
                    name = "Petit-déj Avoine & 30 cl Lait",
                    description = "Combo équilibré matin · protéines, calcium et énergie lente",
                    defaultMealSlot = MealSlot.PETIT_DEJEUNER,
                    ingredients = breakfastIngredients
                ).toEntity()
            )
        }

        val croque = foodDao.getFoodByExternalKey("croque_monsieur_herta")
            ?.let { it.toComboIngredient(it.defaultServingAmount * 2.0, "2 tranches") }
        val tomato = foodDao.getFoodByExternalKey("tomate_fraiche")?.toComboIngredient(120.0, "1 tomate")
        val quickLunchIngredients = listOfNotNull(croque, tomato)
        if (quickLunchIngredients.isNotEmpty()) {
            foodDao.upsertMealCombo(
                MealCombo(
                    name = "Déjeuner Express 2 Croques Herta",
                    description = "2 Croque-Monsieur Herta + tomate fraîche",
                    defaultMealSlot = MealSlot.DEJEUNER,
                    ingredients = quickLunchIngredients
                ).toEntity()
            )
        }
    }

    private fun com.vitalpulse.app.data.local.entity.FoodItemEntity.toComboIngredient(
        amountGramsOrMl: Double,
        quantityLabel: String
    ): MealComboIngredient = MealComboIngredient(
        foodId = id,
        externalKey = externalKey,
        foodName = name,
        brand = brand,
        amountGramsOrMl = amountGramsOrMl,
        isLiquid = isLiquid,
        hydrationContributionFactor = if (isLiquid) hydrationContributionFactor else 0.0,
        per100 = NutritionPer100(
            kcal = kcalPer100,
            proteinG = proteinPer100,
            carbsG = carbsPer100,
            sugarsG = sugarsPer100,
            fatsG = fatsPer100,
            saturatedFatsG = saturatedFatsPer100,
            fiberG = fiberPer100,
            saltG = saltPer100,
            calciumMg = calciumMgPer100,
            ironMg = ironMgPer100,
            vitaminCMg = vitaminCMgPer100,
            potassiumMg = potassiumMgPer100
        ),
        quantityLabel = quantityLabel
    )

    private suspend fun seedInitialWeightIfEmpty() {
        if (profileDao.countWeightEntries() > 0) return
        val profile = profileDao.getProfileOnce() ?: return
        profileDao.upsertWeightEntry(
            WeightEntry(
                dateEpochDay = LocalDate.now().toEpochDay(),
                weightKg = profile.weightKg,
                note = "Poids de départ",
                recordedAtMillis = System.currentTimeMillis()
            ).toEntity()
        )
    }

    private suspend fun seedStarterTemplatesAndBlueprints() {
        if (plannerDao.countTemplates() == 0) {
            val milkId = foodDao.getFoodByExternalKey("lait_demi_ecreme_lactel")?.id
            val trainingDaysWithoutWednesday = WeekMask.MON or WeekMask.TUE or WeekMask.THU or WeekMask.FRI or WeekMask.SAT

            val templates = listOf(
                TaskTemplate(
                    title = "Boire 2 L d'eau",
                    notes = "Hydratation répartie sur la journée — incrémente verre par verre",
                    category = TaskCategory.HYDRATATION,
                    taskType = TaskType.HYDRATION,
                    targetValue = 2000.0,
                    unit = "ml",
                    stepValue = 250.0,
                    quickPresets = listOf(200.0, 250.0, 330.0, 500.0),
                    daysOfWeekMask = WeekMask.ALL_DAYS,
                    skipOnRestDays = false,
                    scheduledTime = "08:00",
                    sortOrder = 0
                ),
                TaskTemplate(
                    title = "Boire 30 cl de lait",
                    notes = "Apport calcium & protéines (synchronisé avec Nutrition)",
                    category = TaskCategory.ALIMENTATION,
                    taskType = TaskType.NUTRITION,
                    targetValue = 300.0,
                    unit = "ml",
                    stepValue = 300.0,
                    quickPresets = listOf(150.0, 300.0),
                    linkedFoodId = milkId,
                    linkedFoodName = "Lait demi-écrémé UHT",
                    linkedFoodAmountGramsOrMl = 300.0,
                    linkedMealSlot = MealSlot.PETIT_DEJEUNER,
                    daysOfWeekMask = WeekMask.ALL_DAYS,
                    skipOnRestDays = false,
                    scheduledTime = "08:30",
                    sortOrder = 1
                ),
                TaskTemplate(
                    title = "Faire 20 pompes",
                    notes = "Automatiquement masqué les jours de repos (ex : mercredi)",
                    category = TaskCategory.SPORT,
                    taskType = TaskType.INCREMENTAL,
                    targetValue = 20.0,
                    unit = "pompes",
                    stepValue = 5.0,
                    quickPresets = listOf(1.0, 5.0, 10.0),
                    daysOfWeekMask = trainingDaysWithoutWednesday,
                    skipOnRestDays = true,
                    scheduledTime = "18:00",
                    sortOrder = 2
                ),
                TaskTemplate(
                    title = "Mobilité & étirements 10 min",
                    notes = "Récupération active dos & hanches",
                    category = TaskCategory.HABITUDE,
                    taskType = TaskType.CHECKBOX,
                    targetValue = 1.0,
                    unit = "séance",
                    stepValue = 1.0,
                    daysOfWeekMask = WeekMask.ALL_DAYS,
                    skipOnRestDays = false,
                    scheduledTime = "21:00",
                    sortOrder = 3
                )
            )
            plannerDao.insertTemplates(templates.map { it.toEntity() })

            // Pre-mark the upcoming Wednesday as a rest day as an immediate smart demo
            val today = LocalDate.now()
            val wednesdayOffset = ((DayOfWeek.WEDNESDAY.value - today.dayOfWeek.value) + 7) % 7
            val nextWednesday = today.plusDays(wednesdayOffset.toLong())
            if (plannerDao.getDayOverrideOnce(nextWednesday.toEpochDay()) == null) {
                plannerDao.upsertDayOverride(
                    DayOverride(
                        dateEpochDay = nextWednesday.toEpochDay(),
                        isRestDay = true,
                        label = "Jour de repos",
                        notes = "Récupération musculaire — sport mis en pause"
                    ).toEntity()
                )
            }
        }

        if (plannerDao.countBlueprints() == 0) {
            val milkId = foodDao.getFoodByExternalKey("lait_demi_ecreme_lactel")?.id
            val blueprints = listOf(
                DayBlueprint(
                    name = "Journée Entraînement",
                    description = "Hydratation 2 L + Lait 30 cl + 20 pompes + mobilité",
                    isRestDayBlueprint = false,
                    items = listOf(
                        BlueprintItemSpec(
                            title = "Boire 2 L d'eau",
                            category = TaskCategory.HYDRATATION,
                            taskType = TaskType.HYDRATION,
                            targetValue = 2000.0,
                            unit = "ml",
                            stepValue = 250.0,
                            quickPresets = listOf(200.0, 250.0, 500.0),
                            scheduledTime = "08:00"
                        ),
                        BlueprintItemSpec(
                            title = "Boire 30 cl de lait",
                            category = TaskCategory.ALIMENTATION,
                            taskType = TaskType.NUTRITION,
                            targetValue = 300.0,
                            unit = "ml",
                            stepValue = 300.0,
                            linkedFoodId = milkId,
                            linkedFoodName = "Lait demi-écrémé UHT",
                            linkedFoodAmountGramsOrMl = 300.0,
                            linkedMealSlot = MealSlot.PETIT_DEJEUNER,
                            scheduledTime = "08:30"
                        ),
                        BlueprintItemSpec(
                            title = "Faire 20 pompes",
                            category = TaskCategory.SPORT,
                            taskType = TaskType.INCREMENTAL,
                            targetValue = 20.0,
                            unit = "pompes",
                            stepValue = 5.0,
                            quickPresets = listOf(1.0, 5.0, 10.0),
                            skipOnRestDays = true,
                            scheduledTime = "18:00"
                        )
                    )
                ),
                DayBlueprint(
                    name = "Journée Repos",
                    description = "Hydratation & nutrition uniquement (sans sport)",
                    isRestDayBlueprint = true,
                    items = listOf(
                        BlueprintItemSpec(
                            title = "Boire 2 L d'eau",
                            category = TaskCategory.HYDRATATION,
                            taskType = TaskType.HYDRATION,
                            targetValue = 2000.0,
                            unit = "ml",
                            stepValue = 250.0,
                            quickPresets = listOf(200.0, 250.0, 500.0),
                            scheduledTime = "08:30"
                        ),
                        BlueprintItemSpec(
                            title = "Boire 30 cl de lait",
                            category = TaskCategory.ALIMENTATION,
                            taskType = TaskType.NUTRITION,
                            targetValue = 300.0,
                            unit = "ml",
                            stepValue = 300.0,
                            linkedFoodId = milkId,
                            linkedFoodName = "Lait demi-écrémé UHT",
                            linkedFoodAmountGramsOrMl = 300.0,
                            linkedMealSlot = MealSlot.PETIT_DEJEUNER,
                            scheduledTime = "09:00"
                        ),
                        BlueprintItemSpec(
                            title = "Marche calme & récupération",
                            category = TaskCategory.HABITUDE,
                            taskType = TaskType.CHECKBOX,
                            targetValue = 1.0,
                            unit = "séance",
                            stepValue = 1.0,
                            scheduledTime = "17:30"
                        )
                    )
                ),
                DayBlueprint(
                    name = "Progression Force (+30 pompes)",
                    description = "Montée en charge sur le bloc pompes & protéines",
                    isRestDayBlueprint = false,
                    items = listOf(
                        BlueprintItemSpec(
                            title = "Boire 2,5 L d'eau",
                            category = TaskCategory.HYDRATATION,
                            taskType = TaskType.HYDRATION,
                            targetValue = 2500.0,
                            unit = "ml",
                            stepValue = 250.0,
                            quickPresets = listOf(250.0, 500.0),
                            scheduledTime = "08:00"
                        ),
                        BlueprintItemSpec(
                            title = "Faire 30 pompes",
                            category = TaskCategory.SPORT,
                            taskType = TaskType.INCREMENTAL,
                            targetValue = 30.0,
                            unit = "pompes",
                            stepValue = 5.0,
                            quickPresets = listOf(1.0, 5.0, 10.0),
                            skipOnRestDays = true,
                            scheduledTime = "18:00"
                        )
                    )
                )
            )
            blueprints.forEach { plannerDao.insertBlueprint(it.toEntity()) }
        }
    }

    private suspend fun seedStarterGoals() {
        if (goalDao.countGoals() > 0) return
        val now = System.currentTimeMillis()
        val starters = listOf(
            GoalItem(
                title = "Faire 30 pompes de suite",
                description = "Palier de force haut du corps en une seule série propre",
                category = GoalCategory.SPORT,
                goalType = GoalType.MILESTONE,
                currentValue = 20.0,
                targetValue = 30.0,
                unit = "pompes",
                linkedMetric = GoalLinkedMetric.NONE,
                createdAtMillis = now
            ),
            GoalItem(
                title = "Boire 2 L d'eau tous les jours",
                description = "Régularité quotidienne synchronisée avec l'hydratation",
                category = GoalCategory.HYDRATATION,
                goalType = GoalType.DAILY_STREAK,
                currentValue = 0.0,
                targetValue = 2000.0,
                unit = "ml",
                linkedMetric = GoalLinkedMetric.WATER_ML,
                createdAtMillis = now - 1000L
            ),
            GoalItem(
                title = "Atteindre mon objectif protéines",
                description = "Couvrir 100% de mon apport protéique calculé",
                category = GoalCategory.NUTRITION,
                goalType = GoalType.DAILY_STREAK,
                currentValue = 0.0,
                targetValue = 120.0,
                unit = "g",
                linkedMetric = GoalLinkedMetric.PROTEIN_G,
                createdAtMillis = now - 2000L
            )
        )
        goalDao.insertGoals(starters.map { it.toEntity() })
    }

    private suspend fun cleanupDuplicateTemplatesAndTasks() {
        val allTemplates = plannerDao.getAllTemplatesOnce().map { it.toDomain() }
        val dupTplMap = SchedulePlannerEngine.findDuplicateTemplateIdsToRemove(allTemplates)
        if (dupTplMap.isNotEmpty()) {
            val allTasks = plannerDao.getAllTasksOnce().map { it.toDomain() }
            allTasks.forEach { task ->
                val keepId = task.templateId?.let { dupTplMap[it] }
                if (keepId != null) {
                    plannerDao.updateTask(task.copy(templateId = keepId).toEntity())
                }
            }
            dupTplMap.keys.chunked(200).forEach { chunk ->
                plannerDao.deleteTemplatesByIds(chunk)
            }
        }
        val allTasksAfter = plannerDao.getAllTasksOnce().map { it.toDomain() }
        val dupTaskIds = SchedulePlannerEngine.findDuplicateTaskIdsToRemove(allTasksAfter)
        if (dupTaskIds.isNotEmpty()) {
            dupTaskIds.chunked(200).forEach { chunk ->
                plannerDao.deleteTasksByIds(chunk)
            }
        }
    }

    companion object {
        private val DEFAULT_FAVORITE_KEYS = setOf(
            "eau_plate_cristaline",
            "lait_demi_ecreme_lactel",
            "croque_monsieur_herta",
            "poulet_blanc_grille",
            "oeuf_entier_m",
            "flocons_avoine_quaker"
        )
    }
}

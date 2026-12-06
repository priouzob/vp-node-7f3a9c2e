package com.vitalpulse.app.data.local.mapper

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
import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.BiologicalSex
import com.vitalpulse.app.domain.model.BlueprintItemSpec
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalLinkedMetric
import com.vitalpulse.app.domain.model.GoalMilestoneLog
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealComboIngredient
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeightEntry
import com.vitalpulse.app.domain.model.WorkoutSetEntry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val mapperJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

private inline fun <reified T : Enum<T>> safeEnum(name: String?, fallback: T): T {
    if (name.isNullOrBlank()) return fallback
    return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
}

fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    displayName = displayName,
    sex = safeEnum(sex, BiologicalSex.HOMME),
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    targetWeightKg = targetWeightKg,
    activityLevel = safeEnum(activityLevel, ActivityLevel.MODERE),
    goalType = safeEnum(goalType, NutritionGoalType.MAINTIEN),
    customCaloriesKcal = customCaloriesKcal,
    customProteinG = customProteinG,
    customCarbsG = customCarbsG,
    customFatsG = customFatsG,
    customWaterMl = customWaterMl,
    onboardingCompleted = onboardingCompleted,
    darkThemePreferred = darkThemePreferred,
    dynamicColorEnabled = dynamicColorEnabled,
    pinLockCode = pinLockCode,
    biometricLockEnabled = biometricLockEnabled,
    autoRecalculateNeedsOnWeightLog = autoRecalculateNeedsOnWeightLog,
    restDayCalorieCyclingEnabled = restDayCalorieCyclingEnabled,
    restDayKcalDeltaPct = restDayKcalDeltaPct,
    trainingDayKcalDeltaPct = trainingDayKcalDeltaPct,
    healthConnectStepsBonusEnabled = healthConnectStepsBonusEnabled
)

fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = id,
    displayName = displayName,
    sex = sex.name,
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    targetWeightKg = targetWeightKg,
    activityLevel = activityLevel.name,
    goalType = goalType.name,
    customCaloriesKcal = customCaloriesKcal,
    customProteinG = customProteinG,
    customCarbsG = customCarbsG,
    customFatsG = customFatsG,
    customWaterMl = customWaterMl,
    onboardingCompleted = onboardingCompleted,
    darkThemePreferred = darkThemePreferred,
    dynamicColorEnabled = dynamicColorEnabled,
    pinLockCode = pinLockCode,
    biometricLockEnabled = biometricLockEnabled,
    autoRecalculateNeedsOnWeightLog = autoRecalculateNeedsOnWeightLog,
    restDayCalorieCyclingEnabled = restDayCalorieCyclingEnabled,
    restDayKcalDeltaPct = restDayKcalDeltaPct,
    trainingDayKcalDeltaPct = trainingDayKcalDeltaPct,
    healthConnectStepsBonusEnabled = healthConnectStepsBonusEnabled
)

fun WeightEntryEntity.toDomain(): WeightEntry = WeightEntry(
    id = id,
    dateEpochDay = dateEpochDay,
    weightKg = weightKg,
    note = note,
    recordedAtMillis = recordedAtMillis
)

fun WeightEntry.toEntity(): WeightEntryEntity = WeightEntryEntity(
    id = id,
    dateEpochDay = dateEpochDay,
    weightKg = weightKg,
    note = note,
    recordedAtMillis = recordedAtMillis
)

fun MealComboEntity.toDomain(): MealCombo = MealCombo(
    id = id,
    name = name,
    description = description,
    defaultMealSlot = safeEnum(defaultMealSlot, MealSlot.DEJEUNER),
    ingredients = runCatching { mapperJson.decodeFromString<List<MealComboIngredient>>(ingredientsJson) }
        .getOrDefault(emptyList())
)

fun MealCombo.toEntity(): MealComboEntity = MealComboEntity(
    id = id,
    name = name,
    description = description,
    defaultMealSlot = defaultMealSlot.name,
    ingredientsJson = mapperJson.encodeToString(ingredients)
)

fun FoodItemEntity.toDomain(): FoodItem = FoodItem(
    id = id,
    externalKey = externalKey,
    name = name,
    brand = brand,
    category = safeEnum(category, FoodCategory.PLAT_PREPARE),
    barcode = barcode,
    isLiquid = isLiquid,
    defaultServingName = defaultServingName,
    defaultServingAmount = defaultServingAmount,
    hydrationContributionFactor = hydrationContributionFactor,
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
    isFavorite = isFavorite,
    source = safeEnum(source, FoodSource.CURATED)
)

fun FoodItem.toEntity(): FoodItemEntity = FoodItemEntity(
    id = id,
    externalKey = externalKey,
    name = name,
    brand = brand,
    category = category.name,
    barcode = barcode,
    isLiquid = isLiquid,
    defaultServingName = defaultServingName,
    defaultServingAmount = defaultServingAmount,
    hydrationContributionFactor = hydrationContributionFactor,
    kcalPer100 = per100.kcal,
    proteinPer100 = per100.proteinG,
    carbsPer100 = per100.carbsG,
    sugarsPer100 = per100.sugarsG,
    fatsPer100 = per100.fatsG,
    saturatedFatsPer100 = per100.saturatedFatsG,
    fiberPer100 = per100.fiberG,
    saltPer100 = per100.saltG,
    calciumMgPer100 = per100.calciumMg,
    ironMgPer100 = per100.ironMg,
    vitaminCMgPer100 = per100.vitaminCMg,
    potassiumMgPer100 = per100.potassiumMg,
    isFavorite = isFavorite,
    source = source.name
)

fun FoodLogEntryEntity.toDomain(): FoodLogEntry = FoodLogEntry(
    id = id,
    dateEpochDay = dateEpochDay,
    mealSlot = safeEnum(mealSlot, MealSlot.DEJEUNER),
    foodId = foodId,
    foodNameSnapshot = foodNameSnapshot,
    brandSnapshot = brandSnapshot,
    quantityLabel = quantityLabel,
    amountGramsOrMl = amountGramsOrMl,
    isLiquid = isLiquid,
    nutrition = NutritionTotals(
        kcal = kcal,
        proteinG = proteinG,
        carbsG = carbsG,
        sugarsG = sugarsG,
        fatsG = fatsG,
        saturatedFatsG = saturatedFatsG,
        fiberG = fiberG,
        saltG = saltG,
        waterMl = waterMl,
        calciumMg = calciumMg,
        ironMg = ironMg,
        vitaminCMg = vitaminCMg,
        potassiumMg = potassiumMg
    ),
    linkedTaskInstanceId = linkedTaskInstanceId,
    loggedAtMillis = loggedAtMillis,
    isPlanned = isPlanned
)

fun FoodLogEntry.toEntity(): FoodLogEntryEntity = FoodLogEntryEntity(
    id = id,
    dateEpochDay = dateEpochDay,
    mealSlot = mealSlot.name,
    foodId = foodId,
    foodNameSnapshot = foodNameSnapshot,
    brandSnapshot = brandSnapshot,
    quantityLabel = quantityLabel,
    amountGramsOrMl = amountGramsOrMl,
    isLiquid = isLiquid,
    kcal = nutrition.kcal,
    proteinG = nutrition.proteinG,
    carbsG = nutrition.carbsG,
    sugarsG = nutrition.sugarsG,
    fatsG = nutrition.fatsG,
    saturatedFatsG = nutrition.saturatedFatsG,
    fiberG = nutrition.fiberG,
    saltG = nutrition.saltG,
    waterMl = nutrition.waterMl,
    calciumMg = nutrition.calciumMg,
    ironMg = nutrition.ironMg,
    vitaminCMg = nutrition.vitaminCMg,
    potassiumMg = nutrition.potassiumMg,
    linkedTaskInstanceId = linkedTaskInstanceId,
    loggedAtMillis = loggedAtMillis,
    isPlanned = isPlanned
)

fun ShoppingItemEntity.toDomain(): ShoppingItem = ShoppingItem(
    id = id,
    name = name,
    brand = brand,
    totalQuantityText = totalQuantityText,
    totalGramsOrMl = totalGramsOrMl,
    mealSlotsSummary = mealSlotsSummary,
    isChecked = isChecked,
    weekStartEpochDay = weekStartEpochDay,
    isManual = isManual
)

fun ShoppingItem.toEntity(): ShoppingItemEntity = ShoppingItemEntity(
    id = id,
    name = name,
    brand = brand,
    totalQuantityText = totalQuantityText,
    totalGramsOrMl = totalGramsOrMl,
    mealSlotsSummary = mealSlotsSummary,
    isChecked = isChecked,
    weekStartEpochDay = weekStartEpochDay,
    isManual = isManual
)

fun TaskTemplateEntity.toDomain(): TaskTemplate = TaskTemplate(
    id = id,
    title = title,
    notes = notes,
    category = safeEnum(category, TaskCategory.HABITUDE),
    taskType = safeEnum(taskType, TaskType.CHECKBOX),
    targetValue = targetValue,
    unit = unit,
    stepValue = stepValue,
    quickPresets = runCatching { mapperJson.decodeFromString<List<Double>>(quickPresetsJson) }
        .getOrDefault(emptyList()),
    linkedFoodId = linkedFoodId,
    linkedFoodName = linkedFoodName,
    linkedFoodAmountGramsOrMl = linkedFoodAmountGramsOrMl,
    linkedMealSlot = linkedMealSlot?.let { safeEnum(it, MealSlot.COLLATION) },
    daysOfWeekMask = daysOfWeekMask,
    skipOnRestDays = skipOnRestDays,
    scheduledTime = scheduledTime,
    priority = priority,
    isActive = isActive,
    sortOrder = sortOrder
)

fun TaskTemplate.toEntity(): TaskTemplateEntity = TaskTemplateEntity(
    id = id,
    title = title,
    notes = notes,
    category = category.name,
    taskType = taskType.name,
    targetValue = targetValue,
    unit = unit,
    stepValue = stepValue,
    quickPresetsJson = mapperJson.encodeToString(quickPresets),
    linkedFoodId = linkedFoodId,
    linkedFoodName = linkedFoodName,
    linkedFoodAmountGramsOrMl = linkedFoodAmountGramsOrMl,
    linkedMealSlot = linkedMealSlot?.name,
    daysOfWeekMask = daysOfWeekMask,
    skipOnRestDays = skipOnRestDays,
    scheduledTime = scheduledTime,
    priority = priority,
    isActive = isActive,
    sortOrder = sortOrder
)

fun DailyTaskInstanceEntity.toDomain(): DailyTaskInstance = DailyTaskInstance(
    id = id,
    dateEpochDay = dateEpochDay,
    templateId = templateId,
    title = title,
    notes = notes,
    category = safeEnum(category, TaskCategory.HABITUDE),
    taskType = safeEnum(taskType, TaskType.CHECKBOX),
    currentValue = currentValue,
    targetValue = targetValue,
    unit = unit,
    stepValue = stepValue,
    quickPresets = runCatching { mapperJson.decodeFromString<List<Double>>(quickPresetsJson) }
        .getOrDefault(emptyList()),
    linkedFoodId = linkedFoodId,
    linkedFoodName = linkedFoodName,
    linkedFoodAmountGramsOrMl = linkedFoodAmountGramsOrMl,
    linkedMealSlot = linkedMealSlot?.let { safeEnum(it, MealSlot.COLLATION) },
    linkedFoodEntryId = linkedFoodEntryId,
    skipOnRestDays = skipOnRestDays,
    scheduledTime = scheduledTime,
    isSkippedForRest = isSkippedForRest,
    isCompleted = isCompleted,
    completedAtMillis = completedAtMillis,
    sortOrder = sortOrder,
    setLogs = runCatching { mapperJson.decodeFromString<List<WorkoutSetEntry>>(setLogsJson) }
        .getOrDefault(emptyList())
)

fun DailyTaskInstance.toEntity(): DailyTaskInstanceEntity = DailyTaskInstanceEntity(
    id = id,
    dateEpochDay = dateEpochDay,
    templateId = templateId,
    title = title,
    notes = notes,
    category = category.name,
    taskType = taskType.name,
    currentValue = currentValue,
    targetValue = targetValue,
    unit = unit,
    stepValue = stepValue,
    quickPresetsJson = mapperJson.encodeToString(quickPresets),
    linkedFoodId = linkedFoodId,
    linkedFoodName = linkedFoodName,
    linkedFoodAmountGramsOrMl = linkedFoodAmountGramsOrMl,
    linkedMealSlot = linkedMealSlot?.name,
    linkedFoodEntryId = linkedFoodEntryId,
    skipOnRestDays = skipOnRestDays,
    scheduledTime = scheduledTime,
    isSkippedForRest = isSkippedForRest,
    isCompleted = isCompleted,
    completedAtMillis = completedAtMillis,
    sortOrder = sortOrder,
    setLogsJson = mapperJson.encodeToString(setLogs)
)

fun DayOverrideEntity.toDomain(): DayOverride = DayOverride(
    dateEpochDay = dateEpochDay,
    isRestDay = isRestDay,
    label = label,
    notes = notes
)

fun DayOverride.toEntity(): DayOverrideEntity = DayOverrideEntity(
    dateEpochDay = dateEpochDay,
    isRestDay = isRestDay,
    label = label,
    notes = notes
)

fun DayBlueprintEntity.toDomain(): DayBlueprint = DayBlueprint(
    id = id,
    name = name,
    description = description,
    isRestDayBlueprint = isRestDayBlueprint,
    items = runCatching { mapperJson.decodeFromString<List<BlueprintItemSpec>>(itemsJson) }
        .getOrDefault(emptyList())
)

fun DayBlueprint.toEntity(): DayBlueprintEntity = DayBlueprintEntity(
    id = id,
    name = name,
    description = description,
    isRestDayBlueprint = isRestDayBlueprint,
    itemsJson = mapperJson.encodeToString(items)
)

fun GoalItemEntity.toDomain(): GoalItem = GoalItem(
    id = id,
    title = title,
    description = description,
    category = safeEnum(category, GoalCategory.SPORT),
    goalType = safeEnum(goalType, GoalType.MILESTONE),
    currentValue = currentValue,
    targetValue = targetValue,
    unit = unit,
    linkedMetric = safeEnum(linkedMetric, GoalLinkedMetric.NONE),
    isCompleted = isCompleted,
    completedAtMillis = completedAtMillis,
    completionNote = completionNote,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    lastCheckedEpochDay = lastCheckedEpochDay,
    weekCheckMask = weekCheckMask,
    createdAtMillis = createdAtMillis
)

fun GoalItem.toEntity(): GoalItemEntity = GoalItemEntity(
    id = id,
    title = title,
    description = description,
    category = category.name,
    goalType = goalType.name,
    currentValue = currentValue,
    targetValue = targetValue,
    unit = unit,
    linkedMetric = linkedMetric.name,
    isCompleted = isCompleted,
    completedAtMillis = completedAtMillis,
    completionNote = completionNote,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    lastCheckedEpochDay = lastCheckedEpochDay,
    weekCheckMask = weekCheckMask,
    createdAtMillis = createdAtMillis
)

fun GoalMilestoneLogEntity.toDomain(): GoalMilestoneLog = GoalMilestoneLog(
    id = id,
    goalId = goalId,
    valueReached = valueReached,
    note = note,
    loggedAtMillis = loggedAtMillis
)

fun GoalMilestoneLog.toEntity(): GoalMilestoneLogEntity = GoalMilestoneLogEntity(
    id = id,
    goalId = goalId,
    valueReached = valueReached,
    note = note,
    loggedAtMillis = loggedAtMillis
)

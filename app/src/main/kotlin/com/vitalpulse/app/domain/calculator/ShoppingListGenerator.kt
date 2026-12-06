package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import kotlin.math.roundToInt
import kotlin.random.Random

object ShoppingListGenerator {

    fun generateFromPlannedAndTasks(
        weekStartEpochDay: Long,
        plannedMeals: List<FoodLogEntry>,
        upcomingTasks: List<DailyTaskInstance>
    ): List<ShoppingItem> {
        val grouped = linkedMapOf<String, MutableAggregate>()

        plannedMeals.forEach { entry ->
            if (!entry.isPlanned) return@forEach
            val key = "${entry.foodNameSnapshot.trim().lowercase()}|${entry.brandSnapshot.trim().lowercase()}|${entry.isLiquid}"
            val agg = grouped.getOrPut(key) {
                MutableAggregate(
                    name = entry.foodNameSnapshot.trim(),
                    brand = entry.brandSnapshot.trim(),
                    isLiquid = entry.isLiquid
                )
            }
            agg.totalAmount += entry.amountGramsOrMl.coerceAtLeast(0.0)
            agg.slots += entry.mealSlot.labelFr
            agg.occurrences++
        }

        upcomingTasks.forEach { task ->
            if (task.isSkippedForRest || task.taskType != TaskType.NUTRITION || task.linkedFoodId == null) {
                return@forEach
            }
            val foodName = (task.linkedFoodName ?: task.title).trim()
            val amount = task.linkedFoodAmountGramsOrMl ?: task.targetValue
            val isLiquid = task.unit.equals("ml", ignoreCase = true) || task.unit.equals("cl", ignoreCase = true)
            val key = "${foodName.lowercase()}||$isLiquid"
            val agg = grouped.getOrPut(key) {
                MutableAggregate(
                    name = foodName,
                    brand = "To-do planifiée",
                    isLiquid = isLiquid
                )
            }
            agg.totalAmount += amount.coerceAtLeast(0.0)
            agg.slots += (task.linkedMealSlot ?: MealSlot.COLLATION).labelFr
            agg.occurrences++
        }

        return grouped.values.map { agg ->
            val qtyText = if (agg.isLiquid) {
                NumberFormatters.formatMlOrCl(agg.totalAmount.toInt())
            } else {
                val grams = NumberFormatters.formatClean(agg.totalAmount)
                if (agg.occurrences > 1) "$grams g (${agg.occurrences}x)" else "$grams g"
            }
            ShoppingItem(
                name = agg.name,
                brand = agg.brand,
                totalQuantityText = qtyText,
                totalGramsOrMl = agg.totalAmount,
                mealSlotsSummary = agg.slots.distinct().take(2).joinToString(" · "),
                isChecked = false,
                weekStartEpochDay = weekStartEpochDay,
                isManual = false
            )
        }
    }

    fun generatePersonalizedShoppingList(
        weekStartEpochDay: Long,
        daysAhead: Int,
        profile: UserProfile,
        targets: DailyTargets,
        allFoods: List<FoodItem>,
        plannedMeals: List<FoodLogEntry>,
        upcomingTasks: List<DailyTaskInstance>,
        recentConsumedNames: Set<String> = emptySet(),
        exclusions: List<String> = emptyList(),
        variationSeed: Long = 0L
    ): List<ShoppingItem> {
        val safeDays = daysAhead.coerceIn(1, 14)
        val result = mutableListOf<ShoppingItem>()
        val usedNamesNorm = hashSetOf<String>()

        // 1. Always preserve explicit planned meals and nutrition tasks (respecting allergies)
        val plannedItems = generateFromPlannedAndTasks(weekStartEpochDay, plannedMeals, upcomingTasks)
            .filterNot { FoodExclusionMatcher.isExcluded(it.name, it.brand, null, exclusions) }
        plannedItems.forEach { item ->
            result += item
            usedNamesNorm += FoodSearchMatcher.normalize(item.name)
        }

        if (allFoods.isEmpty()) return result

        // 2. Compute unique profile + variation seed so distinct people / regenerations get truly distinct selections
        val profileSeed = buildProfileSeed(profile, targets, safeDays) xor variationSeed
        val rng = Random(profileSeed)
        val shortMode = safeDays <= 4
        val scaleFactor = (targets.targetKcal / 2100.0).coerceIn(0.65, 1.85) * (safeDays / 7.0).coerceIn(0.4, 2.0)

        // 3. Multi-aisle supermarket selection: prepared dishes, proteins, carbs, veggies/fruits, dairy, snacks/fats, hydration
        val quotaPlan = listOf(
            AisleSpec(FoodCategory.PLAT_PREPARE, "Plats préparés & rapides", if (shortMode) 3 else 6),
            AisleSpec(FoodCategory.VIANDE_POISSON, "Viandes, poissons & œufs", if (shortMode) 3 else 5),
            AisleSpec(FoodCategory.FECULENT, "Féculents, pains & céréales", if (shortMode) 2 else 4),
            AisleSpec(FoodCategory.FRUIT_LEGUME, "Fruits & légumes (vitamines)", if (shortMode) 3 else 6),
            AisleSpec(FoodCategory.LAITIER, "Laitiers & calcium", if (shortMode) 2 else 3),
            AisleSpec(FoodCategory.LIPIDE_OLEAGINEUX, "Oléagineux & assaisonnements", if (shortMode) 1 else 2),
            AisleSpec(FoodCategory.SUPPLEMENT, "Collations & sport", if (profile.goalType == NutritionGoalType.PRISE_MASSE || profile.goalType == NutritionGoalType.PRISE_MASSE_SECHE) 2 else 1),
            AisleSpec(FoodCategory.BOISSON, "Boissons & hydratation", if (shortMode) 1 else 2)
        )

        val safeFoods = allFoods.asSequence()
            .filter { it.name.length in 3..72 }
            .filterNot { FoodExclusionMatcher.isFoodExcluded(it, exclusions) }
            .toList()

        for (aisle in quotaPlan) {
            val pool = buildAislePool(
                foods = safeFoods,
                category = aisle.category,
                profile = profile,
                targets = targets,
                recentConsumedNames = recentConsumedNames
            )
            if (pool.isEmpty()) continue

            // Take a diverse slice from top goal-aligned candidates and shuffle with profileSeed + variationSeed
            val candidateWindow = pool.take(pool.size.coerceAtMost(80)).toMutableList()
            candidateWindow.shuffle(rng)

            var picked = 0
            for (candidate in candidateWindow) {
                if (picked >= aisle.count) break
                val norm = FoodSearchMatcher.normalize(candidate.name)
                if (norm in usedNamesNorm) continue
                usedNamesNorm += norm
                result += toPersonalizedShoppingItem(
                    food = candidate,
                    aisleLabel = aisle.labelFr,
                    weekStartEpochDay = weekStartEpochDay,
                    daysAhead = safeDays,
                    scaleFactor = scaleFactor,
                    profile = profile,
                    targets = targets
                )
                picked++
            }
        }

        return result
    }

    fun pickReplacementItem(
        itemToReplace: ShoppingItem,
        existingItems: List<ShoppingItem>,
        allFoods: List<FoodItem>,
        profile: UserProfile,
        targets: DailyTargets,
        daysAhead: Int = 7,
        exclusions: List<String> = emptyList(),
        variationSeed: Long = System.currentTimeMillis()
    ): ShoppingItem? {
        val usedNames = existingItems.map { FoodSearchMatcher.normalize(it.name) }.toHashSet()
        val matchedOriginal = allFoods.firstOrNull { it.name.equals(itemToReplace.name, ignoreCase = true) }
        val targetCategory = matchedOriginal?.category ?: inferCategoryFromSummary(itemToReplace.mealSlotsSummary, itemToReplace.name)

        val safePool = allFoods.asSequence()
            .filter { it.name.length in 3..72 }
            .filterNot { FoodExclusionMatcher.isFoodExcluded(it, exclusions) }
            .filter { FoodSearchMatcher.normalize(it.name) !in usedNames }
            .toList()

        val catPool = buildAislePool(safePool, targetCategory, profile, targets, emptySet())
            .ifEmpty { safePool }
            .take(90)
            .toMutableList()
        if (catPool.isEmpty()) return null

        catPool.shuffle(Random(buildProfileSeed(profile, targets, daysAhead) xor variationSeed))
        val picked = catPool.first()
        val scaleFactor = (targets.targetKcal / 2100.0).coerceIn(0.65, 1.85) * (daysAhead.coerceIn(1, 14) / 7.0).coerceIn(0.4, 2.0)

        return toPersonalizedShoppingItem(
            food = picked,
            aisleLabel = targetCategory.labelFr,
            weekStartEpochDay = itemToReplace.weekStartEpochDay,
            daysAhead = daysAhead,
            scaleFactor = scaleFactor,
            profile = profile,
            targets = targets
        )
    }

    private fun buildAislePool(
        foods: List<FoodItem>,
        category: FoodCategory,
        profile: UserProfile,
        targets: DailyTargets,
        recentConsumedNames: Set<String>
    ): List<FoodItem> {
        val inCat = foods.filter { it.category == category }
        if (inCat.isEmpty()) return emptyList()

        return inCat.sortedByDescending { food ->
            scoreFoodForProfile(food, profile, targets, recentConsumedNames)
        }
    }

    private fun scoreFoodForProfile(
        food: FoodItem,
        profile: UserProfile,
        targets: DailyTargets,
        recentConsumedNames: Set<String>
    ): Double {
        var score = 0.0
        val p = food.per100
        if (food.isFavorite) score += 25.0
        if (food.name.lowercase() in recentConsumedNames) score += 12.0
        if (food.brand.isNotBlank() && !food.brand.equals("France", ignoreCase = true)) score += 6.0

        when (profile.goalType) {
            NutritionGoalType.SECHE -> {
                score += p.proteinG * 1.4
                score += p.fiberG * 1.2
                if (food.category == FoodCategory.PLAT_PREPARE && p.kcal > 220.0) score -= 22.0
                if (p.sugarsG > 18.0) score -= 12.0
                if (p.saturatedFatsG > 8.0) score -= 10.0
            }
            NutritionGoalType.PRISE_MASSE, NutritionGoalType.PRISE_MASSE_SECHE -> {
                score += p.proteinG * 1.2 + (p.kcal / 35.0)
                if (p.carbsG > 20.0) score += 6.0
                if (targets.targetKcal >= 2600 && p.kcal >= 180.0) score += 8.0
            }
            NutritionGoalType.PERFORMANCE -> {
                score += p.carbsG * 0.7 + p.proteinG * 0.9 + (p.potassiumMg / 120.0)
            }
            NutritionGoalType.MAINTIEN -> {
                score += p.proteinG * 0.9 + p.fiberG * 1.0 + (p.vitaminCMg / 15.0) + (p.calciumMg / 80.0)
                if (p.saturatedFatsG > 10.0) score -= 6.0
            }
        }
        return score
    }

    private fun toPersonalizedShoppingItem(
        food: FoodItem,
        aisleLabel: String,
        weekStartEpochDay: Long,
        daysAhead: Int,
        scaleFactor: Double,
        profile: UserProfile,
        targets: DailyTargets
    ): ShoppingItem {
        val baseServing = food.defaultServingAmount.coerceIn(25.0, 500.0)
        val rawUnits = when (food.category) {
            FoodCategory.PLAT_PREPARE -> if (daysAhead <= 4) 1 else 2
            FoodCategory.VIANDE_POISSON -> ((2.2 * scaleFactor).roundToInt()).coerceIn(2, 6)
            FoodCategory.FECULENT -> ((2.5 * scaleFactor).roundToInt()).coerceIn(1, 6)
            FoodCategory.FRUIT_LEGUME -> ((3.2 * scaleFactor).roundToInt()).coerceIn(2, 7)
            FoodCategory.LAITIER -> ((3.0 * scaleFactor).roundToInt()).coerceIn(2, 6)
            FoodCategory.LIPIDE_OLEAGINEUX -> 1
            FoodCategory.SUPPLEMENT -> if (profile.goalType == NutritionGoalType.SECHE) 1 else 2
            FoodCategory.BOISSON -> (((targets.waterMl / 500.0) * daysAhead * 0.45).roundToInt()).coerceIn(2, 10)
            FoodCategory.PERSO -> 2
        }

        val totalAmount = if (food.category == FoodCategory.FECULENT || food.category == FoodCategory.LIPIDE_OLEAGINEUX) {
            (baseServing * rawUnits).coerceIn(250.0, 2000.0)
        } else {
            (baseServing * rawUnits).coerceAtLeast(100.0)
        }

        val roundedAmount = ((totalAmount / 50.0).roundToInt() * 50.0).coerceAtLeast(100.0)
        val qtyText = if (food.isLiquid) {
            NumberFormatters.formatMlOrCl(roundedAmount.roundToInt())
        } else if (roundedAmount >= 1000.0) {
            val kg = NumberFormatters.formatClean(roundedAmount / 1000.0)
            "$kg kg"
        } else {
            "${NumberFormatters.formatClean(roundedAmount)} g"
        }

        val brandPart = food.brand.takeIf { it.isNotBlank() && !it.equals("France", ignoreCase = true) }
        val summary = if (brandPart != null) "$aisleLabel · $brandPart" else aisleLabel

        return ShoppingItem(
            name = food.name,
            brand = food.brand,
            totalQuantityText = qtyText,
            totalGramsOrMl = roundedAmount,
            mealSlotsSummary = summary,
            isChecked = false,
            weekStartEpochDay = weekStartEpochDay,
            isManual = false
        )
    }

    private fun inferCategoryFromSummary(summary: String, name: String): FoodCategory {
        val text = FoodSearchMatcher.normalize("$summary $name")
        return when {
            text.contains("boisson") || text.contains("eau") || text.contains("jus") -> FoodCategory.BOISSON
            text.contains("lait") || text.contains("yaourt") || text.contains("fromage") -> FoodCategory.LAITIER
            text.contains("viande") || text.contains("poisson") || text.contains("poulet") || text.contains("oeuf") -> FoodCategory.VIANDE_POISSON
            text.contains("feculent") || text.contains("pate") || text.contains("riz") || text.contains("pain") -> FoodCategory.FECULENT
            text.contains("fruit") || text.contains("legume") -> FoodCategory.FRUIT_LEGUME
            text.contains("sport") || text.contains("whey") -> FoodCategory.SUPPLEMENT
            else -> FoodCategory.PLAT_PREPARE
        }
    }

    private fun buildProfileSeed(profile: UserProfile, targets: DailyTargets, daysAhead: Int): Long {
        var h = 1125899906842597L
        h = h * 31L + profile.sex.ordinal
        h = h * 31L + profile.age
        h = h * 31L + profile.heightCm
        h = h * 31L + (profile.weightKg * 10.0).roundToInt()
        h = h * 31L + profile.goalType.ordinal
        h = h * 31L + profile.activityLevel.ordinal
        h = h * 31L + targets.targetKcal
        h = h * 31L + daysAhead
        return h
    }

    private data class AisleSpec(
        val category: FoodCategory,
        val labelFr: String,
        val count: Int
    )

    private data class MutableAggregate(
        val name: String,
        val brand: String,
        val isLiquid: Boolean,
        var totalAmount: Double = 0.0,
        var occurrences: Int = 0,
        val slots: MutableList<String> = mutableListOf()
    )
}

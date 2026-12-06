package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.NutrientFocus
import com.vitalpulse.app.domain.model.NutritionTotals
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.roundToInt

private data class ScoredFoodCandidate(
    val score: Double,
    val food: FoodItem,
    val servingAmount: Double
)

object MacroGapSuggester {

    private const val SUGGEST_OPTIONS_POOL = 90
    private const val SUGGEST_NUTRIENT_POOL = 140

    fun suggestOptions(
        targets: DailyTargets,
        currentTotals: NutritionTotals,
        foods: List<FoodItem>,
        combos: List<MealCombo>,
        limit: Int = 3,
        exclusions: List<String> = emptyList()
    ): List<MacroGapSuggestion> {
        val remKcal = (targets.targetKcal - currentTotals.kcal).coerceAtLeast(0.0)
        val remProtein = (targets.proteinG - currentTotals.proteinG).coerceAtLeast(0.0)
        val remCarbs = (targets.carbsG - currentTotals.carbsG).coerceAtLeast(0.0)
        val remFats = (targets.fatsG - currentTotals.fatsG).coerceAtLeast(0.0)

        if (remKcal < 60.0 && remProtein < 8.0) return emptyList()

        val candidates = mutableListOf<Pair<Double, MacroGapSuggestion>>()

        combos.forEach { combo ->
            val comboExcluded = exclusions.isNotEmpty() && combo.ingredients.any {
                FoodExclusionMatcher.isExcluded(it.foodName, it.brand, null, exclusions)
            }
            if (comboExcluded) return@forEach
            val totals = MealComboCalculator.computeComboTotals(combo)
            if (totals.kcal <= remKcal * 1.2 + 60.0 && totals.kcal > 20.0) {
                val score = scoreCandidate(totals, remKcal, remProtein, remCarbs, remFats, isFavorite = true)
                candidates += score to MacroGapSuggestion(
                    combo = combo,
                    title = combo.name,
                    subtitle = "Combo (${combo.ingredients.size} éléments)",
                    servingLabel = "1 combo",
                    amountGramsOrMl = 1.0,
                    nutrition = totals,
                    matchReason = buildReason(totals, remProtein, remKcal)
                )
            }
        }

        val maxKcalFilter = remKcal * 1.25 + 80.0
        val topFoods = PriorityQueue<ScoredFoodCandidate>(SUGGEST_OPTIONS_POOL + 1, compareBy { it.score })
        for (food in foods) {
            if (food.per100.kcal <= 5.0) continue
            if (food.category == FoodCategory.BOISSON && food.per100.proteinG < 2.0 && food.per100.kcal < 40.0) {
                continue
            }
            val baseAmount = food.defaultServingAmount.coerceIn(20.0, 400.0)
            val factor = baseAmount / 100.0
            val estKcal = food.per100.kcal * factor
            if (estKcal !in 35.0..maxKcalFilter) continue

            val score = scoreRawMacros(
                kcal = estKcal,
                proteinG = food.per100.proteinG * factor,
                carbsG = food.per100.carbsG * factor,
                fatsG = food.per100.fatsG * factor,
                remKcal = remKcal,
                remProtein = remProtein,
                remCarbs = remCarbs,
                remFats = remFats,
                isFavorite = food.isFavorite
            )
            val peekedScore = topFoods.peek()?.score ?: Double.NEGATIVE_INFINITY
            if (topFoods.size >= SUGGEST_OPTIONS_POOL && score <= peekedScore) continue
            if (exclusions.isNotEmpty() && FoodExclusionMatcher.isFoodExcluded(food, exclusions)) continue
            if (topFoods.size >= SUGGEST_OPTIONS_POOL) topFoods.poll()
            topFoods.offer(ScoredFoodCandidate(score, food, baseAmount))
        }

        while (topFoods.isNotEmpty()) {
            val winner = topFoods.poll() ?: break
            val totals = NutritionCalculator.computeFoodNutrition(winner.food, winner.servingAmount)
            candidates += winner.score to MacroGapSuggestion(
                food = winner.food,
                title = winner.food.name,
                subtitle = winner.food.brand.ifBlank { winner.food.category.labelFr },
                servingLabel = formatServingLabel(winner.food, winner.servingAmount),
                amountGramsOrMl = winner.servingAmount,
                nutrition = totals,
                matchReason = buildReason(totals, remProtein, remKcal)
            )
        }

        return candidates
            .sortedByDescending { it.first }
            .distinctBy { it.second.title.lowercase() }
            .take(limit)
            .map { it.second }
    }

    fun suggestForNutrient(
        focus: NutrientFocus,
        targets: DailyTargets,
        currentTotals: NutritionTotals,
        foods: List<FoodItem>,
        limit: Int = 15,
        exclusions: List<String> = emptyList()
    ): List<MacroGapSuggestion> {
        val remKcal = (targets.targetKcal - currentTotals.kcal).coerceAtLeast(0.0)
        val remainingTarget = remainingForFocus(focus, targets, currentTotals)
        val dailyGoal = targetForFocus(focus, targets).coerceAtLeast(1.0)
        val poolSize = maxOf(limit * 8, SUGGEST_NUTRIENT_POOL)
        val topPool = PriorityQueue<ScoredFoodCandidate>(poolSize + 1, compareBy { it.score })

        for (food in foods) {
            val rawPer100 = nutrientPer100(focus, food)
            if (rawPer100 <= 0.0) continue

            val servingAmt = pickAdaptedServingAmount(food, focus, rawPer100, remainingTarget, remKcal)
            val factor = servingAmt / 100.0
            val estDelivered = rawPer100 * factor
            if (estDelivered <= 0.0) continue

            val estKcal = food.per100.kcal * factor
            if (focus != NutrientFocus.WATER && remKcal in 0.0..260.0 && estKcal > remKcal + 160.0) {
                continue
            }

            val coverage = if (remainingTarget > 0.0) {
                (estDelivered / remainingTarget).coerceIn(0.0, 1.35)
            } else {
                (estDelivered / dailyGoal).coerceIn(0.0, 1.0)
            }
            val densityPerKcal = estDelivered / estKcal.coerceAtLeast(18.0)
            val kcalPenalty = if (focus != NutrientFocus.KCAL && estKcal > remKcal + 80.0) {
                ((estKcal - remKcal) / 100.0).coerceAtMost(2.5)
            } else {
                0.0
            }
            val favBonus = if (food.isFavorite) 0.15 else 0.0
            val curatedBonus = if (food.externalKey != null && !food.externalKey.startsWith("off_")) 0.2 else 0.0
            val score = (coverage * 4.5) + (densityPerKcal * 1.6) + favBonus + curatedBonus - kcalPenalty

            val peekPoolScore = topPool.peek()?.score ?: Double.NEGATIVE_INFINITY
            if (topPool.size >= poolSize && score <= peekPoolScore) continue
            if (exclusions.isNotEmpty() && FoodExclusionMatcher.isFoodExcluded(food, exclusions)) continue
            if (topPool.size >= poolSize) topPool.poll()
            topPool.offer(ScoredFoodCandidate(score, food, servingAmt))
        }

        val sortedWinners = topPool.sortedByDescending { it.score }
        val result = ArrayList<MacroGapSuggestion>(limit)
        val seenTitles = HashSet<String>(limit * 2)
        for (winner in sortedWinners) {
            val titleKey = winner.food.name.lowercase()
            if (!seenTitles.add(titleKey)) continue
            val totals = NutritionCalculator.computeFoodNutrition(winner.food, winner.servingAmount)
            val delivered = currentForFocus(focus, totals)
            if (delivered <= 0.0) continue
            val pctOfDay = ((delivered / dailyGoal) * 100.0).roundToInt().coerceAtLeast(1)
            val deliveredText = NumberFormatters.formatClean(delivered)
            val kcalText = if (totals.kcal > 0.0) " · +${totals.kcal.roundToInt()} kcal" else " · 0 kcal"
            val reason = "+$deliveredText ${focus.unit} ${focus.labelFr} ($pctOfDay % du jour)$kcalText"

            result += MacroGapSuggestion(
                food = winner.food,
                title = winner.food.name,
                subtitle = winner.food.brand.ifBlank { winner.food.category.labelFr },
                servingLabel = formatServingLabel(winner.food, winner.servingAmount),
                amountGramsOrMl = winner.servingAmount,
                nutrition = totals,
                matchReason = reason
            )
            if (result.size >= limit) break
        }
        return result
    }

    fun remainingForFocus(focus: NutrientFocus, targets: DailyTargets, totals: NutritionTotals): Double =
        (targetForFocus(focus, targets) - currentForFocus(focus, totals)).coerceAtLeast(0.0)

    fun targetForFocus(focus: NutrientFocus, targets: DailyTargets): Double = when (focus) {
        NutrientFocus.KCAL -> targets.targetKcal.toDouble()
        NutrientFocus.PROTEIN -> targets.proteinG
        NutrientFocus.CARBS -> targets.carbsG
        NutrientFocus.FATS -> targets.fatsG
        NutrientFocus.FIBER -> targets.fiberG
        NutrientFocus.WATER -> targets.waterMl.toDouble()
        NutrientFocus.CALCIUM -> targets.calciumMg
        NutrientFocus.IRON -> targets.ironMg
        NutrientFocus.VITAMIN_C -> targets.vitaminCMg
        NutrientFocus.POTASSIUM -> targets.potassiumMg
    }

    fun currentForFocus(focus: NutrientFocus, totals: NutritionTotals): Double = when (focus) {
        NutrientFocus.KCAL -> totals.kcal
        NutrientFocus.PROTEIN -> totals.proteinG
        NutrientFocus.CARBS -> totals.carbsG
        NutrientFocus.FATS -> totals.fatsG
        NutrientFocus.FIBER -> totals.fiberG
        NutrientFocus.WATER -> totals.waterMl.toDouble()
        NutrientFocus.CALCIUM -> totals.calciumMg
        NutrientFocus.IRON -> totals.ironMg
        NutrientFocus.VITAMIN_C -> totals.vitaminCMg
        NutrientFocus.POTASSIUM -> totals.potassiumMg
    }

    private fun scoreCandidate(
        totals: NutritionTotals,
        remKcal: Double,
        remProtein: Double,
        remCarbs: Double,
        remFats: Double,
        isFavorite: Boolean
    ): Double = scoreRawMacros(
        kcal = totals.kcal,
        proteinG = totals.proteinG,
        carbsG = totals.carbsG,
        fatsG = totals.fatsG,
        remKcal = remKcal,
        remProtein = remProtein,
        remCarbs = remCarbs,
        remFats = remFats,
        isFavorite = isFavorite
    )

    private fun scoreRawMacros(
        kcal: Double,
        proteinG: Double,
        carbsG: Double,
        fatsG: Double,
        remKcal: Double,
        remProtein: Double,
        remCarbs: Double,
        remFats: Double,
        isFavorite: Boolean
    ): Double {
        var score = 0.0
        if (remProtein >= 8.0) {
            val protCover = (proteinG / remProtein).coerceIn(0.0, 1.2)
            score += protCover * 55.0
        }
        val kcalFit = 1.0 - (abs(kcal - remKcal.coerceAtMost(600.0)) / 650.0).coerceIn(0.0, 1.0)
        score += kcalFit * 30.0
        if (remCarbs >= 15.0) {
            score += (carbsG / remCarbs).coerceIn(0.0, 1.0) * 10.0
        }
        if (fatsG > remFats + 10.0) {
            score -= (fatsG - remFats) * 1.5
        }
        if (isFavorite) score += 12.0
        return score
    }

    private fun buildReason(totals: NutritionTotals, remProtein: Double, remKcal: Double): String {
        val kcalPart = "+${totals.kcal.roundToInt()} kcal"
        return if (remProtein >= 8.0 && totals.proteinG >= 6.0) {
            "$kcalPart · +${NumberFormatters.formatClean(totals.proteinG)} g protéines"
        } else if (remKcal > 0.0) {
            val pctOfRest = ((totals.kcal / remKcal) * 100.0).roundToInt().coerceAtMost(150)
            "$kcalPart · couvre ~$pctOfRest % du reste"
        } else {
            kcalPart
        }
    }
}

private fun nutrientPer100(focus: NutrientFocus, food: FoodItem): Double = when (focus) {
    NutrientFocus.KCAL -> food.per100.kcal
    NutrientFocus.PROTEIN -> food.per100.proteinG
    NutrientFocus.CARBS -> food.per100.carbsG
    NutrientFocus.FATS -> food.per100.fatsG
    NutrientFocus.FIBER -> food.per100.fiberG
    NutrientFocus.WATER -> if (food.isLiquid && FoodSearchMatcher.isPureWater(food)) {
        food.hydrationContributionFactor.coerceAtLeast(1.0) * 100.0
    } else {
        0.0
    }
    NutrientFocus.CALCIUM -> food.per100.calciumMg
    NutrientFocus.IRON -> food.per100.ironMg
    NutrientFocus.VITAMIN_C -> food.per100.vitaminCMg
    NutrientFocus.POTASSIUM -> food.per100.potassiumMg
}

private fun pickAdaptedServingAmount(
    food: FoodItem,
    focus: NutrientFocus,
    per100: Double,
    remainingTarget: Double,
    remKcal: Double
): Double {
    val base = food.defaultServingAmount.coerceIn(15.0, 500.0)
    if (focus == NutrientFocus.WATER) return base.coerceIn(200.0, 500.0)
    if (remainingTarget <= 0.0) return base

    val neededGrams = ((remainingTarget / per100) * 100.0).coerceIn(base * 0.5, base * 2.0)
    var adapted = if (abs(neededGrams - base) <= base * 0.35) base else ((neededGrams / 10.0).roundToInt() * 10.0).coerceAtLeast(base * 0.5)
    if (focus != NutrientFocus.KCAL && remKcal in 40.0..300.0 && food.per100.kcal > 0.0) {
        val maxByKcal = ((remKcal * 1.1) / food.per100.kcal) * 100.0
        if (adapted > maxByKcal && maxByKcal >= base * 0.4) {
            adapted = ((maxByKcal / 10.0).roundToInt() * 10.0).coerceAtLeast(15.0)
        }
    }
    return adapted.coerceIn(15.0, 500.0)
}

private fun formatServingLabel(food: FoodItem, amountGramsOrMl: Double): String {
    val unit = if (food.isLiquid) "ml" else "g"
    val cleanAmount = "${NumberFormatters.formatClean(amountGramsOrMl)} $unit"
    return if (abs(amountGramsOrMl - food.defaultServingAmount) < 1.0) {
        if (food.defaultServingName.contains("(")) {
            food.defaultServingName
        } else {
            "${food.defaultServingName} ($cleanAmount)"
        }
    } else {
        cleanAmount
    }
}

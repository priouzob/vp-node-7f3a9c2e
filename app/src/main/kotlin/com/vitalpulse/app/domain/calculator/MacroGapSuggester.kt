package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.NutritionTotals
import kotlin.math.abs
import kotlin.math.roundToInt

object MacroGapSuggester {

    fun suggestOptions(
        targets: DailyTargets,
        currentTotals: NutritionTotals,
        foods: List<FoodItem>,
        combos: List<MealCombo>,
        limit: Int = 3
    ): List<MacroGapSuggestion> {
        val remKcal = (targets.targetKcal - currentTotals.kcal).coerceAtLeast(0.0)
        val remProtein = (targets.proteinG - currentTotals.proteinG).coerceAtLeast(0.0)
        val remCarbs = (targets.carbsG - currentTotals.carbsG).coerceAtLeast(0.0)
        val remFats = (targets.fatsG - currentTotals.fatsG).coerceAtLeast(0.0)

        if (remKcal < 60.0 && remProtein < 8.0) return emptyList()

        val candidates = mutableListOf<Pair<Double, MacroGapSuggestion>>()

        combos.forEach { combo ->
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

        foods.asSequence()
            .filter { it.category != FoodCategory.BOISSON || it.per100.proteinG >= 2.0 || it.per100.kcal >= 40.0 }
            .filter { it.per100.kcal > 5.0 }
            .forEach { food ->
                val baseAmount = food.defaultServingAmount.coerceIn(20.0, 400.0)
                val totals = NutritionCalculator.computeFoodNutrition(food, baseAmount)
                if (totals.kcal in 35.0..(remKcal * 1.25 + 80.0)) {
                    val label = "${food.defaultServingName} (${NumberFormatters.formatClean(baseAmount)} ${if (food.isLiquid) "ml" else "g"})"
                    val score = scoreCandidate(totals, remKcal, remProtein, remCarbs, remFats, food.isFavorite)
                    candidates += score to MacroGapSuggestion(
                        food = food,
                        title = food.name,
                        subtitle = food.brand.ifBlank { food.category.labelFr },
                        servingLabel = label,
                        amountGramsOrMl = baseAmount,
                        nutrition = totals,
                        matchReason = buildReason(totals, remProtein, remKcal)
                    )
                }
            }

        return candidates
            .sortedByDescending { it.first }
            .distinctBy { it.second.title.lowercase() }
            .take(limit)
            .map { it.second }
    }

    private fun scoreCandidate(
        totals: NutritionTotals,
        remKcal: Double,
        remProtein: Double,
        remCarbs: Double,
        remFats: Double,
        isFavorite: Boolean
    ): Double {
        var score = 0.0
        if (remProtein >= 8.0) {
            val protCover = (totals.proteinG / remProtein).coerceIn(0.0, 1.2)
            score += protCover * 55.0
        }
        val kcalFit = 1.0 - (abs(totals.kcal - remKcal.coerceAtMost(600.0)) / 650.0).coerceIn(0.0, 1.0)
        score += kcalFit * 30.0
        if (remCarbs >= 15.0) {
            score += (totals.carbsG / remCarbs).coerceIn(0.0, 1.0) * 10.0
        }
        if (totals.fatsG > remFats + 10.0) {
            score -= (totals.fatsG - remFats) * 1.5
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

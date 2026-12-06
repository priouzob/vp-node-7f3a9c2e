package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealComboIngredient
import com.vitalpulse.app.domain.model.NutritionTotals
import kotlin.math.roundToInt

object MealComboCalculator {

    fun computeIngredientNutrition(ingredient: MealComboIngredient): NutritionTotals {
        val safeAmount = ingredient.amountGramsOrMl.coerceAtLeast(0.0)
        val factor = safeAmount / 100.0
        val p = ingredient.per100
        val water = if (ingredient.isLiquid) {
            (safeAmount * ingredient.hydrationContributionFactor.coerceIn(0.0, 1.0)).roundToInt()
        } else {
            0
        }
        return NutritionTotals(
            kcal = Math.round(p.kcal * factor * 10.0) / 10.0,
            proteinG = Math.round(p.proteinG * factor * 10.0) / 10.0,
            carbsG = Math.round(p.carbsG * factor * 10.0) / 10.0,
            sugarsG = Math.round(p.sugarsG * factor * 10.0) / 10.0,
            fatsG = Math.round(p.fatsG * factor * 10.0) / 10.0,
            saturatedFatsG = Math.round(p.saturatedFatsG * factor * 10.0) / 10.0,
            fiberG = Math.round(p.fiberG * factor * 10.0) / 10.0,
            saltG = Math.round(p.saltG * factor * 100.0) / 100.0,
            waterMl = water,
            calciumMg = Math.round(p.calciumMg * factor * 10.0) / 10.0,
            ironMg = Math.round(p.ironMg * factor * 100.0) / 100.0,
            vitaminCMg = Math.round(p.vitaminCMg * factor * 10.0) / 10.0,
            potassiumMg = Math.round(p.potassiumMg * factor * 10.0) / 10.0
        )
    }

    fun computeComboTotals(combo: MealCombo): NutritionTotals =
        combo.ingredients.fold(NutritionTotals()) { acc, ing -> acc + computeIngredientNutrition(ing) }
}

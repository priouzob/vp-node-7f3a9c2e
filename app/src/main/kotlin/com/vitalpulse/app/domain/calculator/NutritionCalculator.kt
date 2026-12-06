package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.BiologicalSex
import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.NutrientImpactPreview
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.UserProfile
import kotlin.math.roundToInt

object NutritionCalculator {

    fun calculateDailyTargets(
        profile: UserProfile,
        isRestDay: Boolean = false,
        extraActiveKcal: Int = 0
    ): DailyTargets {
        val safeAge = profile.age.coerceIn(14, 100)
        val safeHeight = profile.heightCm.coerceIn(120, 230)
        val safeWeight = profile.weightKg.coerceIn(35.0, 250.0)

        val sexOffset = if (profile.sex == BiologicalSex.HOMME) 5.0 else -161.0
        val bmr = ((10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) + sexOffset)
            .roundToInt()
            .coerceAtLeast(1000)

        val tdee = (bmr * profile.activityLevel.factor).roundToInt()
        val baseTargetKcal = profile.customCaloriesKcal
            ?: (tdee + profile.goalType.calorieDelta).coerceAtLeast(1200)

        val cycleFactor = when {
            !profile.restDayCalorieCyclingEnabled || profile.customCaloriesKcal != null -> 1.0
            isRestDay -> (100.0 + profile.restDayKcalDeltaPct.coerceIn(-30, 0)) / 100.0
            else -> (100.0 + profile.trainingDayKcalDeltaPct.coerceIn(0, 25)) / 100.0
        }
        val activeBonus = if (profile.healthConnectStepsBonusEnabled && extraActiveKcal > 0) {
            extraActiveKcal.coerceAtMost(900)
        } else 0
        val targetKcal = ((baseTargetKcal * cycleFactor).roundToInt() + activeBonus).coerceAtLeast(1200)

        val proteinG = profile.customProteinG
            ?: roundTo1(safeWeight * profile.goalType.proteinPerKg)

        val minEssentialFats = (targetKcal * 0.22) / 9.0
        val rawFats = maxOf(safeWeight * profile.goalType.fatPerKg, minEssentialFats)
        val fatsG = profile.customFatsG ?: roundTo1(rawFats)

        val remainingKcalForCarbs = (targetKcal - (proteinG * 4.0) - (fatsG * 9.0)).coerceAtLeast(200.0)
        val carbsG = profile.customCarbsG ?: roundTo1(remainingKcalForCarbs / 4.0)

        val saturatedFatsMaxG = roundTo1((targetKcal * 0.10) / 9.0)
        val sugarsMaxG = roundTo1((targetKcal * 0.10) / 4.0)
        val fiberG = roundTo1(((targetKcal / 1000.0) * 14.0).coerceIn(22.0, 48.0))
        val saltMaxG = 5.0

        val waterBonusFromActivity = (activeBonus / 2).let { (it / 50) * 50 }
        val computedWater = ((safeWeight * 32.0).roundToInt() + profile.activityLevel.waterBonusMl + waterBonusFromActivity)
            .let { ((it + 25) / 50) * 50 }
            .coerceIn(1500, 5000)
        val waterMl = profile.customWaterMl ?: computedWater

        val calciumMg = if (safeAge <= 18 || safeAge >= 51) 1200.0 else 1000.0
        val ironMg = when {
            profile.sex == BiologicalSex.FEMME && safeAge <= 50 -> 18.0
            else -> 8.0
        }
        val vitaminCMg = if (profile.sex == BiologicalSex.HOMME) 90.0 else 75.0
        val potassiumMg = 3500.0

        return DailyTargets(
            bmrKcal = bmr,
            tdeeKcal = tdee,
            targetKcal = targetKcal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatsG = fatsG,
            saturatedFatsMaxG = saturatedFatsMaxG,
            sugarsMaxG = sugarsMaxG,
            fiberG = fiberG,
            saltMaxG = saltMaxG,
            waterMl = waterMl,
            calciumMg = calciumMg,
            ironMg = ironMg,
            vitaminCMg = vitaminCMg,
            potassiumMg = potassiumMg
        )
    }

    fun computeFoodNutrition(food: FoodItem, amountGramsOrMl: Double): NutritionTotals {
        val safeAmount = amountGramsOrMl.coerceAtLeast(0.0)
        val factor = safeAmount / 100.0
        val p = food.per100
        val water = if (food.isLiquid) {
            (safeAmount * food.hydrationContributionFactor.coerceIn(0.0, 1.0)).roundToInt()
        } else {
            0
        }
        return NutritionTotals(
            kcal = roundTo1(p.kcal * factor),
            proteinG = roundTo1(p.proteinG * factor),
            carbsG = roundTo1(p.carbsG * factor),
            sugarsG = roundTo1(p.sugarsG * factor),
            fatsG = roundTo1(p.fatsG * factor),
            saturatedFatsG = roundTo1(p.saturatedFatsG * factor),
            fiberG = roundTo1(p.fiberG * factor),
            saltG = roundTo2(p.saltG * factor),
            waterMl = water,
            calciumMg = roundTo1(p.calciumMg * factor),
            ironMg = roundTo2(p.ironMg * factor),
            vitaminCMg = roundTo1(p.vitaminCMg * factor),
            potassiumMg = roundTo1(p.potassiumMg * factor)
        )
    }

    fun computeDailyPercentages(intake: NutritionTotals, targets: DailyTargets): DailyPercentages {
        return DailyPercentages(
            kcalPct = pct(intake.kcal, targets.targetKcal.toDouble()),
            proteinPct = pct(intake.proteinG, targets.proteinG),
            carbsPct = pct(intake.carbsG, targets.carbsG),
            fatsPct = pct(intake.fatsG, targets.fatsG),
            saturatedFatsPct = pct(intake.saturatedFatsG, targets.saturatedFatsMaxG),
            sugarsPct = pct(intake.sugarsG, targets.sugarsMaxG),
            fiberPct = pct(intake.fiberG, targets.fiberG),
            saltPct = pct(intake.saltG, targets.saltMaxG),
            waterPct = pct(intake.waterMl.toDouble(), targets.waterMl.toDouble()),
            calciumPct = pct(intake.calciumMg, targets.calciumMg),
            ironPct = pct(intake.ironMg, targets.ironMg),
            vitaminCPct = pct(intake.vitaminCMg, targets.vitaminCMg),
            potassiumPct = pct(intake.potassiumMg, targets.potassiumMg)
        )
    }

    fun computeImpactPreview(
        currentToday: NutritionTotals,
        food: FoodItem,
        amountGramsOrMl: Double,
        targets: DailyTargets
    ): NutrientImpactPreview {
        val added = computeFoodNutrition(food, amountGramsOrMl)
        val projected = currentToday + added
        return NutrientImpactPreview(
            addedNutrition = added,
            addedPct = computeDailyPercentages(added, targets),
            projectedTotal = projected,
            projectedPct = computeDailyPercentages(projected, targets)
        )
    }

    private fun pct(value: Double, target: Double): Double {
        if (target <= 0.0 || !value.isFinite()) return 0.0
        return roundTo1((value / target) * 100.0)
    }

    private fun roundTo1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
    private fun roundTo2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

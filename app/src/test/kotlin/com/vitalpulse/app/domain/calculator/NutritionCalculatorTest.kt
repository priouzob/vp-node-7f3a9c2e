package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.BiologicalSex
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionCalculatorTest {

    @Test
    fun `calculates BMR TDEE macros and water intelligently from profile`() {
        val profile = UserProfile(
            sex = BiologicalSex.HOMME,
            age = 25,
            heightCm = 180,
            weightKg = 75.0,
            activityLevel = ActivityLevel.MODERE,
            goalType = NutritionGoalType.MAINTIEN
        )

        val targets = NutritionCalculator.calculateDailyTargets(profile)

        // Mifflin-St Jeor: 10*75 + 6.25*180 - 5*25 + 5 = 750 + 1125 - 125 + 5 = 1755
        assertEquals(1755, targets.bmrKcal)
        // TDEE: round(1755 * 1.55) = 2720
        assertEquals(2720, targets.tdeeKcal)
        assertEquals(2720, targets.targetKcal)
        assertEquals(120.0, targets.proteinG, 0.1)
        assertTrue(targets.waterMl >= 2500)
        assertEquals(1000.0, targets.calciumMg, 0.1)
    }

    @Test
    fun `30 cl of semi-skimmed milk computes exact macros calcium and daily percentage`() {
        val profile = UserProfile(
            sex = BiologicalSex.HOMME,
            age = 24,
            heightCm = 178,
            weightKg = 74.0,
            activityLevel = ActivityLevel.MODERE,
            goalType = NutritionGoalType.MAINTIEN
        )
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val milk = FoodItem(
            name = "Lait demi-écrémé UHT",
            brand = "Lactel",
            category = FoodCategory.LAITIER,
            isLiquid = true,
            defaultServingName = "1 verre (30 cl)",
            defaultServingAmount = 300.0,
            hydrationContributionFactor = 0.88,
            per100 = NutritionPer100(
                kcal = 47.0,
                proteinG = 3.3,
                carbsG = 4.8,
                sugarsG = 4.8,
                fatsG = 1.6,
                saturatedFatsG = 1.0,
                calciumMg = 120.0
            )
        )

        val impact = NutritionCalculator.computeImpactPreview(
            currentToday = NutritionTotals(),
            food = milk,
            amountGramsOrMl = 300.0, // 30 cl
            targets = targets
        )

        assertEquals(141.0, impact.addedNutrition.kcal, 0.1)
        assertEquals(9.9, impact.addedNutrition.proteinG, 0.1)
        assertEquals(14.4, impact.addedNutrition.carbsG, 0.1)
        assertEquals(4.8, impact.addedNutrition.fatsG, 0.1)
        assertEquals(360.0, impact.addedNutrition.calciumMg, 0.1)
        assertEquals(264, impact.addedNutrition.waterMl)
        assertEquals(36.0, impact.addedPct.calciumPct, 0.1)
        assertTrue(impact.addedPct.fatsPct > 0.0)
        assertTrue(impact.addedPct.carbsPct > 0.0)
    }

    @Test
    fun `two Herta Croque Monsieur calculate exact carbs fats protein and cumulative percentage`() {
        val profile = UserProfile(
            sex = BiologicalSex.HOMME,
            age = 24,
            heightCm = 178,
            weightKg = 74.0,
            activityLevel = ActivityLevel.MODERE,
            goalType = NutritionGoalType.MAINTIEN
        )
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val croque = FoodItem(
            name = "Croque-Monsieur Jambon & Emmental",
            brand = "Herta",
            category = FoodCategory.PLAT_PREPARE,
            isLiquid = false,
            defaultServingName = "1 croque-monsieur (95 g)",
            defaultServingAmount = 95.0,
            per100 = NutritionPer100(
                kcal = 264.0,
                proteinG = 14.2,
                carbsG = 19.0,
                sugarsG = 2.4,
                fatsG = 14.5,
                saturatedFatsG = 6.8,
                fiberG = 1.3,
                saltG = 1.25
            )
        )

        val alreadyEaten = NutritionTotals(kcal = 500.0, carbsG = 60.0, fatsG = 15.0, proteinG = 30.0)
        val impact = NutritionCalculator.computeImpactPreview(
            currentToday = alreadyEaten,
            food = croque,
            amountGramsOrMl = 190.0, // 2 x 95g
            targets = targets
        )

        assertEquals(501.6, impact.addedNutrition.kcal, 0.2)
        assertEquals(36.1, impact.addedNutrition.carbsG, 0.2)
        assertEquals(27.6, impact.addedNutrition.fatsG, 0.2)
        assertEquals(27.0, impact.addedNutrition.proteinG, 0.2)
        assertEquals(2.38, impact.addedNutrition.saltG, 0.05)
        assertTrue(impact.projectedPct.carbsPct > impact.addedPct.carbsPct)
    }

    @Test
    fun `calorie cycling lowers targets on rest days and applies active kcal bonus`() {
        val profile = UserProfile(
            sex = BiologicalSex.HOMME,
            age = 25,
            heightCm = 180,
            weightKg = 75.0,
            activityLevel = ActivityLevel.MODERE,
            goalType = NutritionGoalType.MAINTIEN,
            restDayCalorieCyclingEnabled = true,
            restDayKcalDeltaPct = -10,
            trainingDayKcalDeltaPct = 10,
            healthConnectStepsBonusEnabled = true
        )

        val training = NutritionCalculator.calculateDailyTargets(profile, isRestDay = false, extraActiveKcal = 0)
        val rest = NutritionCalculator.calculateDailyTargets(profile, isRestDay = true, extraActiveKcal = 0)
        val withSteps = NutritionCalculator.calculateDailyTargets(profile, isRestDay = true, extraActiveKcal = 300)

        assertTrue(training.targetKcal > rest.targetKcal)
        assertEquals(rest.targetKcal + 300, withSteps.targetKcal)
    }
}

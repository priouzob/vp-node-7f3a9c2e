package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealComboIngredient
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AnalyticsAndComboTest {

    @Test
    fun `computeComboTotals sums macros and liquid hydration cleanly`() {
        val combo = MealCombo(
            name = "Petit-déj",
            defaultMealSlot = MealSlot.PETIT_DEJEUNER,
            ingredients = listOf(
                MealComboIngredient(
                    foodName = "Lait",
                    amountGramsOrMl = 300.0,
                    isLiquid = true,
                    hydrationContributionFactor = 0.87,
                    per100 = NutritionPer100(kcal = 46.0, proteinG = 3.2, carbsG = 4.8, fatsG = 1.6)
                ),
                MealComboIngredient(
                    foodName = "Avoine",
                    amountGramsOrMl = 50.0,
                    isLiquid = false,
                    per100 = NutritionPer100(kcal = 370.0, proteinG = 13.0, carbsG = 60.0, fatsG = 7.0)
                )
            )
        )
        val totals = MealComboCalculator.computeComboTotals(combo)
        assertEquals(323.0, totals.kcal, 0.2)
        assertEquals(16.1, totals.proteinG, 0.2)
        assertEquals(261, totals.waterMl)
    }

    @Test
    fun `analytics calculator computes weight delta averages and hit rates`() {
        val end = LocalDate.of(2026, 12, 10)
        val profile = UserProfile(weightKg = 74.0)
        val targets = NutritionCalculator.calculateDailyTargets(profile).copy(targetKcal = 2200, waterMl = 2000)

        val logs = listOf(
            FoodLogEntry(
                dateEpochDay = end.minusDays(1).toEpochDay(),
                mealSlot = MealSlot.DEJEUNER,
                foodNameSnapshot = "Déj",
                quantityLabel = "1",
                amountGramsOrMl = 300.0,
                nutrition = NutritionTotals(kcal = 2000.0, proteinG = 140.0, waterMl = 2100)
            ),
            FoodLogEntry(
                dateEpochDay = end.toEpochDay(),
                mealSlot = MealSlot.DEJEUNER,
                foodNameSnapshot = "Déj",
                quantityLabel = "1",
                amountGramsOrMl = 300.0,
                nutrition = NutritionTotals(kcal = 2400.0, proteinG = 160.0, waterMl = 1500)
            )
        )
        val tasks = listOf(
            DailyTaskInstance(dateEpochDay = end.toEpochDay(), title = "Eau", isCompleted = true),
            DailyTaskInstance(dateEpochDay = end.toEpochDay(), title = "Pompes", isCompleted = false)
        )
        val weights = listOf(
            WeightEntry(dateEpochDay = end.minusDays(5).toEpochDay(), weightKg = 75.2),
            WeightEntry(dateEpochDay = end.toEpochDay(), weightKg = 74.0)
        )

        val summary = AnalyticsCalculator.computePeriodSummary(
            endDate = end,
            periodDays = 7,
            currentProfileWeightKg = 74.0,
            targets = targets,
            logs = logs,
            tasks = tasks,
            weightEntries = weights
        )

        assertEquals(2200, summary.avgKcal)
        assertEquals(150.0, summary.avgProteinG, 0.1)
        assertEquals(1800, summary.avgWaterMl)
        assertEquals(50, summary.waterGoalHitRatePct)
        assertEquals(50, summary.taskCompletionRatePct)
        assertEquals(74.0, summary.latestWeightKg, 0.01)
        assertEquals(-1.2, summary.weightDeltaKg ?: 0.0, 0.01)
    }

    @Test
    fun `analytics excludes planned meals and generates 112 day heatmap`() {
        val end = LocalDate.of(2026, 12, 10)
        val profile = UserProfile(weightKg = 74.0)
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val restDate = end.minusDays(2)

        val logs = listOf(
            FoodLogEntry(
                dateEpochDay = end.toEpochDay(),
                mealSlot = MealSlot.DEJEUNER,
                foodNameSnapshot = "Consommé",
                quantityLabel = "1",
                amountGramsOrMl = 200.0,
                nutrition = NutritionTotals(kcal = 600.0),
                isPlanned = false
            ),
            FoodLogEntry(
                dateEpochDay = end.toEpochDay(),
                mealSlot = MealSlot.DINER,
                foodNameSnapshot = "Planifié demain soir",
                quantityLabel = "1",
                amountGramsOrMl = 400.0,
                nutrition = NutritionTotals(kcal = 1200.0),
                isPlanned = true
            )
        )
        val tasks = listOf(
            DailyTaskInstance(dateEpochDay = end.toEpochDay(), title = "Sport", isCompleted = true)
        )
        val overrides = listOf(
            DayOverride(dateEpochDay = restDate.toEpochDay(), isRestDay = true)
        )

        val summary = AnalyticsCalculator.computePeriodSummary(
            endDate = end,
            periodDays = 7,
            currentProfileWeightKg = 74.0,
            targets = targets,
            logs = logs,
            tasks = tasks,
            weightEntries = emptyList(),
            dayOverrides = overrides
        )

        assertEquals(600, summary.avgKcal)
        assertEquals(112, summary.heatmapCells.size)
        val restCell = summary.heatmapCells.first { it.dateEpochDay == restDate.toEpochDay() }
        assertEquals(2, restCell.level)
        val todayCell = summary.heatmapCells.last()
        assertEquals(3, todayCell.level)
    }
}

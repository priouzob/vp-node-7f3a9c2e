package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MacroGapAndShoppingTest {

    @Test
    fun `macro gap suggester recommends high-protein food without blowing remaining budget`() {
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile(weightKg = 75.0))
        val current = NutritionTotals(
            kcal = targets.targetKcal - 320.0,
            proteinG = targets.proteinG - 32.0,
            carbsG = targets.carbsG - 20.0,
            fatsG = targets.fatsG - 6.0
        )
        val skyr = FoodItem(
            id = 1L,
            name = "Skyr 0%",
            category = FoodCategory.LAITIER,
            defaultServingName = "1 pot (150 g)",
            defaultServingAmount = 150.0,
            per100 = NutritionPer100(kcal = 62.0, proteinG = 10.5, carbsG = 4.0, fatsG = 0.2)
        )
        val burger = FoodItem(
            id = 2L,
            name = "Burger XXL",
            category = FoodCategory.PLAT_PREPARE,
            defaultServingName = "1 burger (350 g)",
            defaultServingAmount = 350.0,
            per100 = NutritionPer100(kcal = 290.0, proteinG = 12.0, carbsG = 25.0, fatsG = 18.0)
        )

        val suggestions = MacroGapSuggester.suggestOptions(
            targets = targets,
            currentTotals = current,
            foods = listOf(burger, skyr),
            combos = emptyList(),
            limit = 3
        )

        assertTrue(suggestions.isNotEmpty())
        assertEquals("Skyr 0%", suggestions.first().title)
    }

    @Test
    fun `shopping list generator aggregates planned meals and linked nutrition tasks`() {
        val planned = listOf(
            FoodLogEntry(
                dateEpochDay = 20_500L,
                mealSlot = MealSlot.PETIT_DEJEUNER,
                foodNameSnapshot = "Lait demi-écrémé",
                brandSnapshot = "Lactel",
                quantityLabel = "30 cl",
                amountGramsOrMl = 300.0,
                isLiquid = true,
                nutrition = NutritionTotals(kcal = 141.0),
                isPlanned = true
            ),
            FoodLogEntry(
                dateEpochDay = 20_501L,
                mealSlot = MealSlot.PETIT_DEJEUNER,
                foodNameSnapshot = "Lait demi-écrémé",
                brandSnapshot = "Lactel",
                quantityLabel = "25 cl",
                amountGramsOrMl = 250.0,
                isLiquid = true,
                nutrition = NutritionTotals(kcal = 117.0),
                isPlanned = true
            ),
            FoodLogEntry(
                dateEpochDay = 20_501L,
                mealSlot = MealSlot.DEJEUNER,
                foodNameSnapshot = "Yaourt consommé",
                quantityLabel = "125 g",
                amountGramsOrMl = 125.0,
                isLiquid = false,
                nutrition = NutritionTotals(kcal = 80.0),
                isPlanned = false
            )
        )
        val linkedTasks = listOf(
            DailyTaskInstance(
                dateEpochDay = 20_500L,
                title = "Boire 200 g Flocons",
                taskType = TaskType.NUTRITION,
                linkedFoodId = 12L,
                linkedFoodName = "Flocons d'avoine",
                linkedFoodAmountGramsOrMl = 60.0,
                unit = "g"
            )
        )

        val shopping = ShoppingListGenerator.generateFromPlannedAndTasks(
            weekStartEpochDay = 20_500L,
            plannedMeals = planned,
            upcomingTasks = linkedTasks
        )

        assertEquals(2, shopping.size)
        val milk = shopping.first { it.name == "Lait demi-écrémé" }
        assertEquals(550.0, milk.totalGramsOrMl, 0.1)
        val oats = shopping.first { it.name == "Flocons d'avoine" }
        assertEquals(60.0, oats.totalGramsOrMl, 0.1)
    }
}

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

    @Test
    fun `nutrient focus suggester finds best vitamin C foods and respects exclusions`() {
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile(weightKg = 72.0))
        val current = NutritionTotals(kcal = 1200.0, vitaminCMg = 5.0)
        val kiwi = FoodItem(
            id = 10L,
            name = "Kiwi vert frais",
            category = FoodCategory.FRUIT_LEGUME,
            defaultServingName = "1 kiwi (100 g)",
            defaultServingAmount = 100.0,
            per100 = NutritionPer100(kcal = 61.0, carbsG = 14.7, vitaminCMg = 85.0)
        )
        val pepper = FoodItem(
            id = 11L,
            name = "Poivron rouge",
            category = FoodCategory.FRUIT_LEGUME,
            defaultServingName = "1 poivron (150 g)",
            defaultServingAmount = 150.0,
            per100 = NutritionPer100(kcal = 31.0, carbsG = 6.0, vitaminCMg = 140.0)
        )
        val pasta = FoodItem(
            id = 12L,
            name = "Pâtes Spaghetti",
            category = FoodCategory.FECULENT,
            defaultServingName = "100 g",
            defaultServingAmount = 100.0,
            per100 = NutritionPer100(kcal = 350.0, carbsG = 72.0, vitaminCMg = 0.0)
        )

        val vitCList = MacroGapSuggester.suggestForNutrient(
            focus = com.vitalpulse.app.domain.model.NutrientFocus.VITAMIN_C,
            targets = targets,
            currentTotals = current,
            foods = listOf(pasta, kiwi, pepper),
            limit = 5,
            exclusions = listOf("poivron")
        )

        assertEquals(1, vitCList.size)
        assertEquals("Kiwi vert frais", vitCList.first().title)
        assertTrue(vitCList.first().servingLabel == "1 kiwi (100 g)")
    }

    @Test
    fun `personalized shopping list adapts to profile varies on seed and swaps excluded allergens`() {
        val catalog = FoodCategory.entries.flatMapIndexed { catIdx, cat ->
            (1..6).map { i ->
                FoodItem(
                    id = (catIdx * 10 + i).toLong(),
                    name = "${cat.labelFr} Produit $i",
                    brand = if (i % 2 == 0) "Carrefour" else "Lidl",
                    category = cat,
                    isLiquid = cat == FoodCategory.BOISSON,
                    defaultServingAmount = 150.0,
                    per100 = NutritionPer100(
                        kcal = 90.0 + i * 25.0,
                        proteinG = 5.0 + i * 3.0,
                        carbsG = 10.0 + i * 2.0,
                        fatsG = 2.0 + i * 1.5,
                        fiberG = 2.0,
                        vitaminCMg = if (cat == FoodCategory.FRUIT_LEGUME) 30.0 else 0.0
                    )
                )
            }
        }
        val profileCut = UserProfile(
            weightKg = 62.0,
            heightCm = 165,
            age = 24,
            goalType = com.vitalpulse.app.domain.model.NutritionGoalType.SECHE
        )
        val profileBulk = UserProfile(
            weightKg = 94.0,
            heightCm = 190,
            age = 30,
            goalType = com.vitalpulse.app.domain.model.NutritionGoalType.PRISE_MASSE
        )

        val listCut = ShoppingListGenerator.generatePersonalizedShoppingList(
            weekStartEpochDay = 20_500L,
            daysAhead = 7,
            profile = profileCut,
            targets = NutritionCalculator.calculateDailyTargets(profileCut),
            allFoods = catalog,
            plannedMeals = emptyList(),
            upcomingTasks = emptyList(),
            exclusions = listOf("Carrefour"),
            variationSeed = 101L
        )
        val listBulk = ShoppingListGenerator.generatePersonalizedShoppingList(
            weekStartEpochDay = 20_500L,
            daysAhead = 7,
            profile = profileBulk,
            targets = NutritionCalculator.calculateDailyTargets(profileBulk),
            allFoods = catalog,
            plannedMeals = emptyList(),
            upcomingTasks = emptyList(),
            exclusions = emptyList(),
            variationSeed = 202L
        )

        assertTrue("Expected rich multi-aisle list >= 15 items", listCut.size >= 15)
        assertTrue("Excluded term must not appear", listCut.none { it.brand.contains("Carrefour", ignoreCase = true) })
        assertTrue("Different profiles must generate varied lists", listCut.map { it.name } != listBulk.map { it.name })

        val toSwap = listCut.first()
        val replacement = ShoppingListGenerator.pickReplacementItem(
            itemToReplace = toSwap,
            existingItems = listCut,
            allFoods = catalog,
            profile = profileCut,
            targets = NutritionCalculator.calculateDailyTargets(profileCut),
            daysAhead = 7,
            exclusions = listOf("Carrefour", toSwap.name),
            variationSeed = 999L
        )
        assertTrue(replacement != null && replacement.name != toSwap.name)
    }

    @Test
    fun `nutrient focus suggester scales to 15k foods cleanly and water focus keeps only pure water`() {
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile(weightKg = 74.0))
        val crystal = FoodItem(
            id = 99990L,
            externalKey = "eau_plate_cristaline",
            name = "Eau de source naturelle",
            brand = "Cristaline",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            defaultServingName = "1 verre (25 cl)",
            defaultServingAmount = 250.0,
            hydrationContributionFactor = 1.0,
            per100 = NutritionPer100(kcal = 0.0)
        )
        val soda = FoodItem(
            id = 99991L,
            name = "Coca-Cola",
            brand = "Coca-Cola",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            defaultServingName = "1 canette (33 cl)",
            defaultServingAmount = 330.0,
            hydrationContributionFactor = 0.85,
            per100 = NutritionPer100(kcal = 42.0, carbsG = 10.6, sugarsG = 10.6)
        )
        val largeCatalog = (1..15_000).map { idx ->
            FoodItem(
                id = idx.toLong(),
                name = "Aliment test $idx",
                category = FoodCategory.FECULENT,
                defaultServingAmount = 100.0,
                per100 = NutritionPer100(
                    kcal = 120.0 + (idx % 200),
                    proteinG = (idx % 30).toDouble(),
                    carbsG = 20.0,
                    vitaminCMg = if (idx % 500 == 0) 90.0 else 0.0
                )
            )
        } + listOf(crystal, soda)

        val t0 = System.nanoTime()
        val waterSugs = MacroGapSuggester.suggestForNutrient(
            focus = com.vitalpulse.app.domain.model.NutrientFocus.WATER,
            targets = targets,
            currentTotals = NutritionTotals(waterMl = 500),
            foods = largeCatalog,
            limit = 10
        )
        val proteinSugs = MacroGapSuggester.suggestForNutrient(
            focus = com.vitalpulse.app.domain.model.NutrientFocus.PROTEIN,
            targets = targets,
            currentTotals = NutritionTotals(kcal = 900.0, proteinG = 40.0),
            foods = largeCatalog,
            limit = 15
        )
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L

        assertEquals(1, waterSugs.size)
        assertEquals("Eau de source naturelle", waterSugs.first().title)
        assertEquals(15, proteinSugs.size)
        assertTrue("Expected < 2000 ms for 15k suggestions, got ${elapsedMs}ms", elapsedMs < 2000L)
    }
}

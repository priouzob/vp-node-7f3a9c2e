package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseMuscleGroup
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FridgePantryItem
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridgeAndSportEngineTest {

    private val defaultProfile = UserProfile(
        age = 24,
        weightKg = 70.0,
        targetWeightKg = 76.0,
        activityLevel = ActivityLevel.MODERE,
        goalType = NutritionGoalType.PRISE_MASSE
    )

    @Test
    fun `fridge engine suggests complete butter eggs cheese omelette with macros and micros`() {
        val targets = NutritionCalculator.calculateDailyTargets(defaultProfile)
        val suggestions = FridgeRecipeEngine.suggestRecipes(
            pantryItems = listOf("Beurre", "Œufs", "Emmental"),
            allFoods = emptyList(),
            profile = defaultProfile,
            targets = targets
        )

        val omelette = suggestions.firstOrNull { it.id == "omelette_beurre_emmental" }
        assertTrue("Expected omelette_beurre_emmental recipe", omelette != null)
        requireNotNull(omelette)
        assertEquals(100, omelette.matchPercent)
        assertTrue(omelette.missingNames.isEmpty())
        assertTrue(omelette.totals.kcal > 250.0)
        assertTrue(omelette.totals.proteinG > 20.0)
        assertTrue(omelette.totals.fatsG > 20.0)
        assertTrue(omelette.totals.calciumMg > 250.0)
        assertTrue(omelette.totals.ironMg > 1.5)
        assertTrue(omelette.percentages.proteinPct > 0f)
        assertTrue(omelette.percentages.calciumPct > 0f)
    }

    @Test
    fun `fridge engine filters excluded allergens and still composes safe custom mix`() {
        val targets = NutritionCalculator.calculateDailyTargets(defaultProfile)
        val chicken = FoodItem(
            id = 10L,
            name = "Blanc de poulet grillé",
            category = FoodCategory.VIANDE_POISSON,
            defaultServingName = "1 filet (150 g)",
            defaultServingAmount = 150.0,
            per100 = NutritionPer100(kcal = 121.0, proteinG = 24.0, fatsG = 2.2, potassiumMg = 310.0)
        )
        val quinoa = FoodItem(
            id = 11L,
            name = "Quinoa cuit",
            category = FoodCategory.FECULENT,
            defaultServingName = "1 bol (180 g)",
            defaultServingAmount = 180.0,
            per100 = NutritionPer100(kcal = 120.0, proteinG = 4.4, carbsG = 21.3, fatsG = 1.9, fiberG = 2.8, ironMg = 1.5)
        )

        val suggestions = FridgeRecipeEngine.suggestRecipes(
            pantryItems = listOf("Beurre", "Œufs", "Poulet", "Quinoa"),
            allFoods = listOf(chicken, quinoa),
            profile = defaultProfile,
            targets = targets,
            exclusions = listOf("oeuf", "beurre")
        )

        assertTrue(suggestions.none { s -> s.ingredients.any { it.labelFr.contains("Œufs", ignoreCase = true) } })
        val customMix = suggestions.firstOrNull { it.id == "custom_pantry_mix" }
        assertTrue(
            "Expected custom mix, got: ${suggestions.map { "${it.id}(${it.matchPercent}%,matched=${it.matchedNames})" }}",
            customMix != null
        )
        requireNotNull(customMix)
        assertEquals(2, customMix.ingredients.size)
        assertTrue(customMix.totals.kcal > 300.0)

        // Ensure gluten exclusion doesn't falsely exclude rice/quinoa in FoodCategory.FECULENT ("Féculents & Pains")
        assertFalse(FoodExclusionMatcher.isFoodExcluded(quinoa, listOf("gluten")))
        assertFalse(FoodExclusionMatcher.isFoodExcluded(chicken, listOf("oeuf")))
    }

    @Test
    fun `sport planner adapts hypertrophy volume and rest for weight gain auto guide`() {
        val bulkProfile = UserProfile(
            age = 24,
            weightKg = 68.0,
            targetWeightKg = 76.0,
            activityLevel = ActivityLevel.MODERE,
            goalType = NutritionGoalType.PRISE_MASSE
        )
        val targets = NutritionCalculator.calculateDailyTargets(bulkProfile)

        val plan = WorkoutPlannerEngine.generateProgram(
            profile = bulkProfile,
            targets = targets,
            equipment = EquipmentMode.HOME_DUMBBELLS,
            intent = SportIntent.AUTO_GUIDE,
            focus = MuscleFocus.FULL_BODY,
            daysPerWeek = 3,
            durationMinutes = 45
        )

        assertEquals(SportIntent.HYPERTROPHY, plan.effectiveIntent)
        assertEquals(3, plan.sessions.size)
        assertTrue(plan.rationaleFr.isNotBlank())
        assertTrue(plan.nutritionSyncTipFr.isNotBlank())

        val compoundExercises = plan.sessions.flatMap { it.exercises }.filter { it.exercise.isCompound && it.unit == "reps" }
        assertTrue(compoundExercises.isNotEmpty())
        compoundExercises.forEach { item ->
            assertEquals(4, item.sets)
            assertTrue(item.targetPerSet in 8..12)
            assertEquals(90, item.restSeconds)
        }
        plan.sessions.forEach { session ->
            assertTrue(session.estimatedKcalBurned > 100)
            assertTrue(session.warmupFr.isNotBlank())
            assertTrue(session.progressionTipFr.isNotBlank())
            assertTrue(session.postWorkoutNutritionFr.isNotBlank())
        }
    }

    @Test
    fun `sport planner adapts fat loss mode and respects equipment boundaries`() {
        val cutProfile = UserProfile(
            age = 31,
            weightKg = 88.0,
            targetWeightKg = 78.0,
            activityLevel = ActivityLevel.LEGER,
            goalType = NutritionGoalType.SECHE
        )
        val targets = NutritionCalculator.calculateDailyTargets(cutProfile)

        val bodyweightPlan = WorkoutPlannerEngine.generateProgram(
            profile = cutProfile,
            targets = targets,
            equipment = EquipmentMode.BODYWEIGHT,
            intent = SportIntent.AUTO_GUIDE,
            focus = MuscleFocus.FULL_BODY,
            daysPerWeek = 4,
            durationMinutes = 35
        )

        assertEquals(SportIntent.FAT_LOSS, bodyweightPlan.effectiveIntent)
        assertEquals(4, bodyweightPlan.sessions.size)
        val bwExercises = bodyweightPlan.sessions.flatMap { it.exercises }
        assertTrue(bwExercises.all { it.exercise.equipment == EquipmentMode.BODYWEIGHT })
        assertTrue(bwExercises.all { it.restSeconds <= 45 })

        val dumbbellCatalog = WorkoutPlannerEngine.filterExercisesForCatalog(
            query = "",
            equipment = EquipmentMode.HOME_DUMBBELLS,
            muscleFilter = null
        )
        assertFalse(dumbbellCatalog.any { it.equipment == EquipmentMode.GYM_MACHINES })
        assertTrue(dumbbellCatalog.any { it.equipment == EquipmentMode.HOME_DUMBBELLS })
    }

    @Test
    fun `swapSingleExercise replaces exercise deterministically without duplicating existing items`() {
        val targets = NutritionCalculator.calculateDailyTargets(defaultProfile)
        val plan = WorkoutPlannerEngine.generateProgram(
            profile = defaultProfile,
            targets = targets,
            equipment = EquipmentMode.GYM_MACHINES,
            intent = SportIntent.HYPERTROPHY,
            focus = MuscleFocus.UPPER_BODY,
            daysPerWeek = 3,
            durationMinutes = 40
        )

        val session = plan.sessions.first()
        val firstEx = session.exercises.first()
        val swapped = WorkoutPlannerEngine.swapSingleExercise(
            session = session,
            targetExerciseId = firstEx.exercise.id,
            equipment = EquipmentMode.GYM_MACHINES,
            effectiveIntent = plan.effectiveIntent,
            profile = defaultProfile
        )

        assertEquals(session.exercises.size, swapped.exercises.size)
        val replaced = swapped.exercises.first()
        assertNotEquals(firstEx.exercise.id, replaced.exercise.id)
        val uniqueIds = swapped.exercises.map { it.exercise.id }.toSet()
        assertEquals(swapped.exercises.size, uniqueIds.size)
    }

    @Test
    fun `catalog has broad real exercises across equipment and muscle groups`() {
        assertTrue(ExerciseCatalog.exercises.size >= 80)
        val gym = WorkoutPlannerEngine.filterExercisesForCatalog("presse", EquipmentMode.GYM_MACHINES, ExerciseMuscleGroup.JAMBES_FESSIERS)
        assertTrue(gym.any { it.name.contains("Presse", ignoreCase = true) })
    }

    @Test
    fun `fridge engine uses realistic condiment portions and supports live grammes editing`() {
        val targets = NutritionCalculator.calculateDailyTargets(defaultProfile)
        val lightMayo = FoodItem(
            id = 21L,
            externalKey = "vp_mayo_allegee_amora",
            name = "Mayonnaise allégée -60% MG",
            brand = "Amora",
            category = FoodCategory.LIPIDE_OLEAGINEUX,
            defaultServingName = "1 c. à soupe (15 g)",
            defaultServingAmount = 15.0,
            per100 = NutritionPer100(kcal = 256.0, proteinG = 0.8, carbsG = 7.5, fatsG = 25.0)
        )
        val compote = FoodItem(
            id = 22L,
            externalKey = "vp_compote_andros_pomme_ssa",
            name = "Compote Pomme Sans Sucres Ajoutés",
            brand = "Andros",
            category = FoodCategory.FRUIT_LEGUME,
            defaultServingName = "1 pot (100 g)",
            defaultServingAmount = 100.0,
            per100 = NutritionPer100(kcal = 52.0, proteinG = 0.3, carbsG = 11.5, fatsG = 0.1, vitaminCMg = 4.0)
        )

        val list = FridgeRecipeEngine.suggestRecipesFromPantry(
            pantryItems = listOf(
                FridgePantryItem("Mayonnaise allégée -60% MG", 15.0),
                FridgePantryItem("Compote Pomme Sans Sucres Ajoutés", 100.0)
            ),
            allFoods = listOf(lightMayo, compote),
            profile = defaultProfile,
            targets = targets
        )

        val mayoWrap = list.firstOrNull { it.id == "wrap_poulet_mayo_allegee" }
        assertTrue("Expected wrap_poulet_mayo_allegee curated recipe", mayoWrap != null)
        requireNotNull(mayoWrap)
        val mayoIngIdx = mayoWrap.ingredients.indexOfFirst { it.labelFr.contains("Mayonnaise", ignoreCase = true) }
        assertTrue(mayoIngIdx >= 0)
        assertEquals(15.0, mayoWrap.ingredients[mayoIngIdx].amountGramsOrMl, 0.01)

        // Increase mayo amount to 45g and verify exact live recomputation
        val scaled = FridgeRecipeEngine.recomputeRecipeWithQuantities(
            recipe = mayoWrap,
            overrideAmounts = mapOf(mayoIngIdx to 45.0),
            targets = targets
        )
        assertEquals(45.0, scaled.ingredients[mayoIngIdx].amountGramsOrMl, 0.01)
        assertTrue(scaled.totals.kcal > mayoWrap.totals.kcal + 60.0)
        assertTrue(scaled.totals.fatsG > mayoWrap.totals.fatsG + 6.0)
    }
}

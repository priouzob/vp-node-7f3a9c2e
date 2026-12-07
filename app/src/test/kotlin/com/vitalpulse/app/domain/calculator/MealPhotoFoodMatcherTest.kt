package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MealPhotoFoodMatcherTest {

    private val catalog = listOf(
        FoodItem(
            id = 1L,
            name = "Blanc de poulet grillé",
            brand = "Le Gaulois",
            category = FoodCategory.VIANDE_POISSON,
            defaultServingName = "1 filet (150 g)",
            defaultServingAmount = 150.0,
            per100 = NutritionPer100(kcal = 120.0, proteinG = 24.0, potassiumMg = 320.0, ironMg = 0.8)
        ),
        FoodItem(
            id = 2L,
            name = "Riz basmati cuit",
            brand = "Taureau Ailé",
            category = FoodCategory.FECULENT,
            defaultServingName = "1 portion (180 g)",
            defaultServingAmount = 180.0,
            per100 = NutritionPer100(kcal = 130.0, carbsG = 28.0)
        ),
        FoodItem(
            id = 3L,
            name = "Brocoli vapeur",
            brand = "Bonduelle",
            category = FoodCategory.FRUIT_LEGUME,
            defaultServingName = "1 portion (150 g)",
            defaultServingAmount = 150.0,
            per100 = NutritionPer100(kcal = 34.0, fiberG = 3.0, calciumMg = 45.0, vitaminCMg = 65.0)
        ),
        FoodItem(
            id = 4L,
            name = "Coca-Cola Original",
            brand = "Coca-Cola",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            defaultServingName = "1 canette (33 cl)",
            defaultServingAmount = 330.0,
            per100 = NutritionPer100(kcal = 42.0, carbsG = 10.6)
        ),
        FoodItem(
            id = 5L,
            name = "Steak haché 5%",
            brand = "Charal",
            category = FoodCategory.VIANDE_POISSON,
            defaultServingName = "1 steak (125 g)",
            defaultServingAmount = 125.0,
            per100 = NutritionPer100(kcal = 125.0, proteinG = 21.0, fatsG = 4.5, ironMg = 2.6, potassiumMg = 310.0)
        ),
        FoodItem(
            id = 6L,
            name = "Thé vert",
            brand = "Lipton",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            defaultServingName = "1 tasse (250 ml)",
            defaultServingAmount = 250.0,
            per100 = NutritionPer100(kcal = 1.0)
        )
    )

    @Test
    fun `matches multi-zone plate cues while ignoring tableware noise`() {
        val cues = listOf(
            RawFoodCue("Plate", confidence = 0.95f),
            RawFoodCue("Tableware", confidence = 0.92f),
            RawFoodCue("Food", confidence = 0.90f),
            RawFoodCue("Chicken", confidence = 0.86f, zoneHint = "Gauche"),
            RawFoodCue("Rice", confidence = 0.84f, zoneHint = "Droite"),
            RawFoodCue("Broccoli", confidence = 0.82f, zoneHint = "Haut"),
            RawFoodCue("Soft drink", confidence = 0.78f, zoneHint = "Verre")
        )

        val detected = MealPhotoFoodMatcher.matchCuesToFoods(cues, catalog)

        assertEquals(4, detected.size)
        val ids = detected.map { it.matchedFood.id }.toSet()
        assertEquals(setOf(1L, 2L, 3L, 4L), ids)
        assertTrue(detected.all { it.estimatedAmountGramsOrMl > 0.0 })
    }

    @Test
    fun `word boundary prevents steak from matching tea`() {
        val detected = MealPhotoFoodMatcher.matchCuesToFoods(
            listOf(RawFoodCue("Steak", confidence = 0.92f)),
            catalog
        )

        assertEquals(1, detected.size)
        assertEquals(5L, detected[0].matchedFood.id)
        assertFalse(detected[0].matchedFood.name.contains("Thé", ignoreCase = true))
    }

    @Test
    fun `parses structured Gemini Vision JSON array and preserves gram weights`() {
        val rawAi = """
            ```json
            [
              {"name_fr": "Blanc de poulet", "grams": 165, "confidence": 0.96, "zone": "centre"},
              {"name_fr": "Riz basmati", "grams": 210, "confidence": 0.91, "zone": "droite"}
            ]
            ```
        """.trimIndent()

        val cues = MealPhotoFoodMatcher.parseGeminiPlateJson(rawAi)
        val detected = MealPhotoFoodMatcher.matchCuesToFoods(cues, catalog)

        assertEquals(2, detected.size)
        assertEquals("Blanc de poulet grillé", detected[0].matchedFood.name)
        assertEquals(165.0, detected[0].estimatedAmountGramsOrMl, 0.1)
        assertEquals("Riz basmati cuit", detected[1].matchedFood.name)
        assertEquals(210.0, detected[1].estimatedAmountGramsOrMl, 0.1)
    }

    @Test
    fun `parses Gemini envelope with custom dish macros and micronutrients`() {
        val rawEnvelope = """
            {
              "dish_summary": "Pad Thaï aux crevettes avec citron vert",
              "items": [
                {
                  "name_fr": "Pad Thaï crevettes maison",
                  "grams": 300,
                  "confidence": 0.95,
                  "zone": "centre",
                  "category": "plat",
                  "note": "sauce tamarin & cacahuètes",
                  "kcal_100g": 175.0,
                  "protein_100g": 8.5,
                  "carbs_100g": 21.0,
                  "sugars_100g": 4.2,
                  "fats_100g": 6.2,
                  "sat_fat_100g": 1.1,
                  "fiber_100g": 1.8,
                  "salt_100g": 0.9,
                  "calcium_mg_100g": 38.0,
                  "iron_mg_100g": 1.4,
                  "vit_c_mg_100g": 6.0,
                  "potassium_mg_100g": 210.0
                }
              ]
            }
        """.trimIndent()

        val (summary, cues) = MealPhotoFoodMatcher.parseGeminiPlateStructured(rawEnvelope)
        assertEquals("Pad Thaï aux crevettes avec citron vert", summary)
        val detected = MealPhotoFoodMatcher.matchCuesToFoods(cues, catalog)

        assertEquals(1, detected.size)
        val dish = detected[0]
        assertEquals(FoodSource.CUSTOM, dish.matchedFood.source)
        assertEquals("sauce tamarin & cacahuètes", dish.preparationNote)
        assertNotNull(dish.matchedFood.per100)
        assertEquals(38.0, dish.matchedFood.per100.calciumMg, 0.1)

        val targets = NutritionCalculator.calculateDailyTargets(UserProfile())
        val plateSummary = MealPhotoFoodMatcher.computePlateNutritionSummary(detected, targets)
        assertEquals(1, plateSummary.selectedCount)
        assertEquals(525.0, plateSummary.totals.kcal, 1.0)
        assertEquals(114.0, plateSummary.totals.calciumMg, 1.0)
        assertEquals(4.2, plateSummary.totals.ironMg, 0.1)
        assertEquals(18.0, plateSummary.totals.vitaminCMg, 0.5)
        assertEquals(630.0, plateSummary.totals.potassiumMg, 1.0)
    }

    @Test
    fun `computePlateNutritionSummary ignores deselected items and aggregates percentages`() {
        val detected = MealPhotoFoodMatcher.matchCuesToFoods(
            listOf(
                RawFoodCue("Chicken", confidence = 0.9f, suggestedGramsOrMl = 200.0),
                RawFoodCue("Broccoli", confidence = 0.85f, suggestedGramsOrMl = 100.0)
            ),
            catalog
        )
        assertEquals(2, detected.size)
        val targets = NutritionCalculator.calculateDailyTargets(UserProfile())
        val fullSummary = MealPhotoFoodMatcher.computePlateNutritionSummary(detected, targets)
        assertEquals(2, fullSummary.selectedCount)
        assertEquals(274.0, fullSummary.totals.kcal, 0.5)
        assertEquals(65.0, fullSummary.totals.vitaminCMg, 0.5)
        assertTrue(fullSummary.percentages.vitaminCPct > 50.0)

        val deselectedOne = listOf(detected[0], detected[1].copy(isSelected = false))
        val partialSummary = MealPhotoFoodMatcher.computePlateNutritionSummary(deselectedOne, targets)
        assertEquals(1, partialSummary.selectedCount)
        assertEquals(240.0, partialSummary.totals.kcal, 0.5)
    }
}

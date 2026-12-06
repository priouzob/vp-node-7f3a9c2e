package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.NutritionPer100
import org.junit.Assert.assertEquals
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
            per100 = NutritionPer100(kcal = 120.0, proteinG = 24.0)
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
            per100 = NutritionPer100(kcal = 34.0, fiberG = 3.0, vitaminCMg = 65.0)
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
}

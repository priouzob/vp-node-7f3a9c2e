package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchMatcherTest {

    private val sampleFoods = listOf(
        FoodItem(
            id = 1L,
            name = "Eau minérale plate",
            brand = "Cristaline",
            category = FoodCategory.BOISSON,
            isLiquid = true
        ),
        FoodItem(
            id = 2L,
            name = "Croque-Monsieur Jambon & Emmental",
            brand = "Herta",
            category = FoodCategory.PLAT_PREPARE,
            isFavorite = true
        ),
        FoodItem(
            id = 3L,
            name = "Œuf entier calibre M",
            brand = "Loué",
            category = FoodCategory.VIANDE_POISSON
        ),
        FoodItem(
            id = 4L,
            name = "Pâtes Spaghetti (cuites)",
            brand = "Barilla",
            category = FoodCategory.FECULENT,
            barcode = "8076800195057"
        )
    )

    @Test
    fun `matches croque-monsieur with or without hyphen and regardless of selected category`() {
        val noHyphen = FoodSearchMatcher.filterAndRank(sampleFoods, "croque monsieur", FoodCategory.BOISSON)
        val withHyphen = FoodSearchMatcher.filterAndRank(sampleFoods, "croque-monsieur", null)
        val brandCombo = FoodSearchMatcher.filterAndRank(sampleFoods, "croque herta", null)

        assertEquals(1, noHyphen.size)
        assertEquals(2L, noHyphen.first().id)
        assertEquals(2L, withHyphen.first().id)
        assertEquals(2L, brandCombo.first().id)
    }

    @Test
    fun `matches accents ligatures plurals and barcode accurately`() {
        val oeuf = FoodSearchMatcher.filterAndRank(sampleFoods, "oeufs", null)
        val pates = FoodSearchMatcher.filterAndRank(sampleFoods, "pates barilla", null)
        val byBarcode = FoodSearchMatcher.filterAndRank(sampleFoods, "8076800195057", null)

        assertTrue(oeuf.any { it.id == 3L })
        assertTrue(pates.any { it.id == 4L })
        assertEquals(4L, byBarcode.first().id)
    }

    @Test
    fun `separates pure water into EAU and non-water drinks like Coca into BOISSON with zero waterMl`() {
        val pureWater = FoodItem(
            id = 10L,
            name = "Eau minérale plate",
            brand = "Cristaline",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            hydrationContributionFactor = 1.0,
            per100 = NutritionPer100(kcal = 0.0)
        )
        val coca = FoodItem(
            id = 11L,
            name = "Coca-Cola Original",
            brand = "Coca-Cola",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            hydrationContributionFactor = 0.85,
            per100 = NutritionPer100(kcal = 42.0, carbsG = 10.6, sugarsG = 10.6)
        )
        val flavoredWater = FoodItem(
            id = 12L,
            name = "Eau aromatisée fraise",
            brand = "Volvic Juicy",
            category = FoodCategory.BOISSON,
            isLiquid = true,
            per100 = NutritionPer100(kcal = 18.0, carbsG = 4.2, sugarsG = 4.2)
        )

        assertTrue(FoodSearchMatcher.isPureWater(pureWater))
        assertFalse(FoodSearchMatcher.isPureWater(coca))
        assertFalse(FoodSearchMatcher.isPureWater(flavoredWater))
        assertTrue(FoodSearchMatcher.isDrink(coca))

        assertEquals(MealSlot.EAU, FoodSearchMatcher.resolveDrinkTargetSlot(pureWater, MealSlot.DEJEUNER))
        assertEquals(MealSlot.BOISSON, FoodSearchMatcher.resolveDrinkTargetSlot(coca, MealSlot.DEJEUNER))
        assertEquals(MealSlot.BOISSON, FoodSearchMatcher.resolveDrinkTargetSlot(coca, MealSlot.EAU))

        val logs = listOf(
            FoodLogEntry(
                dateEpochDay = 20_500L,
                mealSlot = MealSlot.EAU,
                foodNameSnapshot = "Eau du robinet (25 cl)",
                brandSnapshot = "Eau du robinet",
                quantityLabel = "25 cl",
                amountGramsOrMl = 250.0,
                isLiquid = true,
                nutrition = NutritionTotals(waterMl = 250)
            ),
            FoodLogEntry(
                dateEpochDay = 20_500L,
                mealSlot = MealSlot.BOISSON,
                foodNameSnapshot = "Coca-Cola Original",
                brandSnapshot = "Coca-Cola",
                quantityLabel = "25 cl",
                amountGramsOrMl = 250.0,
                isLiquid = true,
                nutrition = NutritionTotals(kcal = 105.0, carbsG = 26.5, waterMl = 212)
            )
        )
        val summed = logs.sumStrictWaterNutrition()
        assertEquals(250, summed.waterMl)
        assertEquals(105.0, summed.kcal, 0.01)
    }

    @Test
    fun `fast Latin normalizer and 15k search run swiftly with French accents and ligatures`() {
        assertEquals("oeuf creme brulee cafe", FoodSearchMatcher.normalize("Œuf & Crème-Brûlée (Café)"))

        val bigCatalog = (1..15_000).map { idx ->
            FoodItem(
                id = idx.toLong(),
                name = if (idx == 7500) "Yaourt nature brassé Bio" else "Produit Alimentaire #$idx",
                brand = if (idx % 3 == 0) "Carrefour" else "Lidl",
                category = FoodCategory.LAITIER
            )
        }
        val t0 = System.nanoTime()
        FoodSearchMatcher.warmIndex(bigCatalog)
        val hits = FoodSearchMatcher.filterAndRank(bigCatalog, "yaourt brasse carrefour")
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L

        assertTrue(hits.any { it.id == 7500L })
        assertTrue("Expected < 1500ms for cold 15k search, took ${elapsedMs}ms", elapsedMs < 1500L)
    }
}

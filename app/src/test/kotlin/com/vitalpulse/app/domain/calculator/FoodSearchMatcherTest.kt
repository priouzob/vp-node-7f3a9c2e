package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import org.junit.Assert.assertEquals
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
}

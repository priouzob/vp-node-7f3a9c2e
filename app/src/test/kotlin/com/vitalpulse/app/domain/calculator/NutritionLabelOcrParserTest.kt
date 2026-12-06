package com.vitalpulse.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Test

class NutritionLabelOcrParserTest {

    @Test
    fun `parses typical French nutrition label text per 100g`() {
        val sample = """
            Valeurs nutritionnelles moyennes pour 100 g :
            Energie 1105 kJ / 264 kcal
            Matières grasses 14,5 g
            dont acides gras saturés 6,8 g
            Glucides 19 g
            dont sucres 2,4 g
            Fibres alimentaires 1,3 g
            Protéines 14,2 g
            Sel 1,25 g
        """.trimIndent()

        val parsed = NutritionLabelOcrParser.parseNutritionLabel(sample)

        assertEquals(264.0, parsed.kcal, 0.1)
        assertEquals(14.5, parsed.fatsG, 0.1)
        assertEquals(6.8, parsed.saturatedFatsG, 0.1)
        assertEquals(19.0, parsed.carbsG, 0.1)
        assertEquals(2.4, parsed.sugarsG, 0.1)
        assertEquals(1.3, parsed.fiberG, 0.1)
        assertEquals(14.2, parsed.proteinG, 0.1)
        assertEquals(1.25, parsed.saltG, 0.05)
    }

    @Test
    fun `converts kilojoules to kcal when kcal missing`() {
        val sample = "Energie 837 kJ Lipides 3.2 g Glucides 22 g Protéines 8.5 g"
        val parsed = NutritionLabelOcrParser.parseNutritionLabel(sample)

        assertEquals(200.0, parsed.kcal, 2.0)
        assertEquals(8.5, parsed.proteinG, 0.1)
    }
}

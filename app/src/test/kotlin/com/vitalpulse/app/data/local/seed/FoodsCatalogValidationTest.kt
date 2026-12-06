package com.vitalpulse.app.data.local.seed

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FoodsCatalogValidationTest {

    @Test
    fun `curated French food catalog JSON parses with unique keys and valid macros`() {
        val candidates = listOf(
            File("src/main/assets/foods_catalog.json"),
            File("app/src/main/assets/foods_catalog.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("foods_catalog.json introuvable depuis ${File(".").absolutePath}")

        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val items = json.decodeFromString<List<SeedFoodDto>>(file.readText())

        assertTrue("Catalog must contain at least 10 000 curated items", items.size >= 10_000)
        val uniqueKeys = items.map { it.externalKey }.toSet()
        assertEquals("Duplicate externalKey in foods_catalog.json", items.size, uniqueKeys.size)

        items.forEach { item ->
            assertTrue("Name blank for ${item.externalKey}", item.name.isNotBlank())
            assertTrue("Serving <= 0 for ${item.externalKey}", item.defaultServingAmount > 0.0)
            assertTrue("Kcal < 0 for ${item.externalKey}", item.per100.kcal >= 0.0)
            assertTrue("Protein < 0 for ${item.externalKey}", item.per100.proteinG >= 0.0)
        }

        assertTrue(items.any { it.externalKey == "lait_demi_ecreme_lactel" })
        assertTrue(items.any { it.externalKey == "croque_monsieur_herta" })
        assertTrue(items.any { it.externalKey == "eau_plate_cristaline" })
    }
}

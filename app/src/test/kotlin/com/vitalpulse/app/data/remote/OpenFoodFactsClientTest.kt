package com.vitalpulse.app.data.remote

import com.vitalpulse.app.domain.model.FoodCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

@OptIn(ExperimentalCoroutinesApi::class)
class OpenFoodFactsClientTest {

    @Test
    fun `parses OpenFoodFacts French product JSON cleanly`() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val payload = """
            {
              "status": 1,
              "product": {
                "code": "3154230801234",
                "product_name_fr": "Croque Monsieur Jambon Emmental",
                "brands": "Herta",
                "serving_size": "95 g",
                "serving_quantity": 95.0,
                "categories_tags": ["en:sandwiches", "fr:croque-monsieur"],
                "nutriments": {
                  "energy-kcal_100g": 264.0,
                  "proteins_100g": 14.2,
                  "carbohydrates_100g": 19.0,
                  "sugars_100g": 2.4,
                  "fat_100g": 14.5,
                  "saturated-fat_100g": 6.8,
                  "fiber_100g": 1.3,
                  "salt_100g": 1.25,
                  "calcium_100g": 0.165
                }
              }
            }
        """.trimIndent()

        val parsed = json.decodeFromString<OffBarcodeResponse>(payload)
        assertEquals(1, parsed.status)
        val prod = parsed.product
        assertNotNull(prod)
        assertEquals("Herta", prod?.brands)
        assertEquals(95.0, prod?.servingQuantity ?: 0.0, 0.01)
        assertEquals(264.0, prod?.nutriments?.energyKcal100g ?: 0.0, 0.01)
    }

    @Test
    fun `parses Search-a-licious OpenFoodFacts JSON hits cleanly`() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val client = OpenFoodFactsClient(OkHttpClient(), json)
        val payload = """
            {
              "hits": [
                {
                  "code": "4056489021445",
                  "product_name": "Skyr Nature Islandais",
                  "brands": ["xx:milbona"],
                  "stores": ["lidl"],
                  "categories": ["en:dairies", "en:yogurts"],
                  "serving_quantity": 150.0,
                  "nutriments": {
                    "energy-kcal_100g": 62.0,
                    "proteins_100g": 11.0,
                    "carbohydrates_100g": 4.0,
                    "fat_100g": 0.2
                  }
                }
              ]
            }
        """.trimIndent()

        val list = client.parseSearchAliciousJson(payload)
        assertEquals(1, list.size)
        val item = list.first()
        assertEquals("Skyr Nature Islandais", item.name)
        assertTrue(item.brand.contains("milbona", ignoreCase = true))
        assertTrue(item.brand.contains("lidl", ignoreCase = true))
        assertEquals(FoodCategory.LAITIER, item.category)
        assertEquals(150.0, item.defaultServingAmount, 0.01)
    }
}

package com.vitalpulse.app.data.remote

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.NutritionPer100
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Serializable
data class OffSearchResponse(
    val products: List<OffProductDto> = emptyList()
)

@Serializable
data class OffBarcodeResponse(
    val status: Int = 0,
    val product: OffProductDto? = null
)

@Serializable
data class OffProductDto(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_fr") val productNameFr: String? = null,
    val brands: String? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    @SerialName("categories_tags") val categoriesTags: List<String> = emptyList(),
    val nutriments: OffNutrimentsDto? = null
)

@Serializable
data class OffNutrimentsDto(
    @SerialName("energy-kcal_100g") val energyKcal100g: Double? = null,
    @SerialName("proteins_100g") val proteins100g: Double? = null,
    @SerialName("carbohydrates_100g") val carbohydrates100g: Double? = null,
    @SerialName("sugars_100g") val sugars100g: Double? = null,
    @SerialName("fat_100g") val fat100g: Double? = null,
    @SerialName("saturated-fat_100g") val saturatedFat100g: Double? = null,
    @SerialName("fiber_100g") val fiber100g: Double? = null,
    @SerialName("salt_100g") val salt100g: Double? = null,
    @SerialName("calcium_100g") val calcium100g: Double? = null,
    @SerialName("iron_100g") val iron100g: Double? = null,
    @SerialName("vitamin-c_100g") val vitaminC100g: Double? = null,
    @SerialName("potassium_100g") val potassium100g: Double? = null
)

@Singleton
class OpenFoodFactsClient @Inject constructor(
    @Named("standardClient") private val httpClient: OkHttpClient,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun searchProducts(query: String): Result<List<FoodItem>> = withContext(ioDispatcher) {
        runCatching {
            val url = "https://fr.openfoodfacts.org/cgi/search.pl".toHttpUrl().newBuilder()
                .addQueryParameter("search_terms", query.trim())
                .addQueryParameter("search_simple", "1")
                .addQueryParameter("action", "process")
                .addQueryParameter("json", "1")
                .addQueryParameter("page_size", "20")
                .addQueryParameter(
                    "fields",
                    "code,product_name,product_name_fr,brands,serving_size,serving_quantity,categories_tags,nutriments"
                )
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "VitalPulse-Android/1.0 (personal-tracker)")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Erreur OpenFoodFacts HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val parsed = json.decodeFromString<OffSearchResponse>(body)
                parsed.products.mapNotNull { it.toFoodItemOrNull() }
            }
        }
    }

    suspend fun lookupBarcode(barcode: String): Result<FoodItem?> = withContext(ioDispatcher) {
        runCatching {
            val cleanCode = barcode.trim().filter { it.isDigit() }
            require(cleanCode.isNotBlank()) { "Code-barres invalide" }
            fetchBarcodeFromHost("fr.openfoodfacts.org", cleanCode)
                ?: fetchBarcodeFromHost("world.openfoodfacts.org", cleanCode)
        }
    }

    private fun fetchBarcodeFromHost(host: String, cleanCode: String): FoodItem? {
        val url = "https://$host/api/v2/product/$cleanCode.json"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VitalPulse-Android/1.0 (personal-tracker)")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (!response.isSuccessful) {
                error("Erreur OpenFoodFacts HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val parsed = json.decodeFromString<OffBarcodeResponse>(body)
            if (parsed.status != 1) null else parsed.product?.toFoodItemOrNull()
        }
    }

    private fun OffProductDto.toFoodItemOrNull(): FoodItem? {
        val resolvedName = (productNameFr?.takeIf { it.isNotBlank() } ?: productName)?.trim()
            ?: return null
        val n = nutriments ?: return null
        val kcal = n.energyKcal100g ?: 0.0
        val tagsText = categoriesTags.joinToString(" ").lowercase()
        val isDrink = tagsText.contains("beverage") || tagsText.contains("boisson") ||
            tagsText.contains("milk") || tagsText.contains("lait") || tagsText.contains("juice")
        val isDairy = tagsText.contains("dairy") || tagsText.contains("laitier") || tagsText.contains("milk") || tagsText.contains("yogurt")

        val category = when {
            isDairy -> FoodCategory.LAITIER
            isDrink -> FoodCategory.BOISSON
            tagsText.contains("meat") || tagsText.contains("fish") -> FoodCategory.VIANDE_POISSON
            tagsText.contains("fruit") || tagsText.contains("vegetable") -> FoodCategory.FRUIT_LEGUME
            else -> FoodCategory.PLAT_PREPARE
        }

        val servingAmt = servingQuantity?.takeIf { it > 0.0 } ?: 100.0
        val servingLabel = servingSize?.takeIf { it.isNotBlank() } ?: "100 ${if (isDrink) "ml" else "g"}"

        // OpenFoodFacts stores calcium/iron/vitC/potassium in g/100g; convert to mg/100g when small (<10)
        fun toMg(raw: Double?): Double {
            if (raw == null || raw <= 0.0) return 0.0
            return if (raw < 10.0) raw * 1000.0 else raw
        }

        return FoodItem(
            id = 0L,
            externalKey = code?.let { "off_$it" },
            name = resolvedName,
            brand = brands?.trim().orEmpty(),
            category = category,
            barcode = code,
            isLiquid = isDrink,
            defaultServingName = servingLabel,
            defaultServingAmount = servingAmt,
            hydrationContributionFactor = if (isDrink) 0.85 else 0.0,
            per100 = NutritionPer100(
                kcal = kcal,
                proteinG = n.proteins100g ?: 0.0,
                carbsG = n.carbohydrates100g ?: 0.0,
                sugarsG = n.sugars100g ?: 0.0,
                fatsG = n.fat100g ?: 0.0,
                saturatedFatsG = n.saturatedFat100g ?: 0.0,
                fiberG = n.fiber100g ?: 0.0,
                saltG = n.salt100g ?: 0.0,
                calciumMg = toMg(n.calcium100g),
                ironMg = toMg(n.iron100g),
                vitaminCMg = toMg(n.vitaminC100g),
                potassiumMg = toMg(n.potassium100g)
            ),
            isFavorite = false,
            source = FoodSource.OPENFOODFACTS
        )
    }
}

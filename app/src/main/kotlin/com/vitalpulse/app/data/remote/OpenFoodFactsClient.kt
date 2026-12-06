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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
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
data class OffSearchAliciousResponse(
    val hits: List<OffSearchAliciousHit> = emptyList()
)

@Serializable
data class OffSearchAliciousHit(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_fr") val productNameFr: String? = null,
    val brands: JsonElement? = null,
    val stores: JsonElement? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    val categories: JsonElement? = null,
    val nutriments: OffNutrimentsDto? = null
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
        val trimmed = query.trim()
        runCatching {
            val primary = querySearchAlicious("countries:\"en:france\" AND ($trimmed)")
            if (primary.isNotEmpty()) return@runCatching primary

            val broad = querySearchAlicious(trimmed)
            if (broad.isNotEmpty()) return@runCatching broad

            queryApiV2Fallback(trimmed)
        }.recoverCatching { primaryErr ->
            runCatching { queryApiV2Fallback(trimmed) }
                .getOrElse { throw IllegalStateException("Recherche en ligne momentanément indisponible (${primaryErr.message ?: "réseau"}). Vos 15 000+ produits locaux restent accessibles.") }
        }
    }

    private fun querySearchAlicious(luceneQuery: String): List<FoodItem> {
        val url = "https://search.openfoodfacts.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", luceneQuery)
            .addQueryParameter("page_size", "24")
            .addQueryParameter("sort_by", "-unique_scans_n")
            .addQueryParameter(
                "fields",
                "code,product_name,product_name_fr,brands,stores,serving_size,serving_quantity,categories,nutriments"
            )
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VitalPulse-Android/1.0 (https://github.com/priouzob/vp-node-7f3a9c2e)")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("OpenFoodFacts Search HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val parsed = json.decodeFromString<OffSearchAliciousResponse>(body)
            parsed.hits.mapNotNull { it.toFoodItemOrNull() }
        }
    }

    private fun queryApiV2Fallback(query: String): List<FoodItem> {
        val url = "https://world.openfoodfacts.org/api/v2/search".toHttpUrl().newBuilder()
            .addQueryParameter("countries_tags_en", "france")
            .addQueryParameter("categories_tags_en", "")
            .addQueryParameter("brands_tags", "")
            .addQueryParameter("page_size", "20")
            .addQueryParameter("filter", query)
            .addQueryParameter(
                "fields",
                "code,product_name,product_name_fr,brands,serving_size,serving_quantity,categories_tags,nutriments"
            )
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VitalPulse-Android/1.0 (https://github.com/priouzob/vp-node-7f3a9c2e)")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val parsed = json.decodeFromString<OffSearchResponse>(body)
            parsed.products.mapNotNull { it.toFoodItemOrNull() }
        }
    }

    internal fun parseSearchAliciousJson(body: String): List<FoodItem> {
        val parsed = json.decodeFromString<OffSearchAliciousResponse>(body)
        return parsed.hits.mapNotNull { it.toFoodItemOrNull() }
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
        return buildFoodItem(
            code = code,
            name = resolvedName,
            brand = brands?.trim().orEmpty(),
            tagsList = categoriesTags,
            servingSize = servingSize,
            servingQuantity = servingQuantity,
            nutriments = n
        )
    }

    private fun OffSearchAliciousHit.toFoodItemOrNull(): FoodItem? {
        val resolvedName = (productNameFr?.takeIf { it.isNotBlank() } ?: productName)?.trim()
            ?: return null
        val n = nutriments ?: return null
        val brandList = extractTagStrings(brands).take(2)
        val storeList = extractTagStrings(stores).take(2)
        val displayBrand = buildString {
            append(brandList.joinToString(", "))
            if (storeList.isNotEmpty()) {
                val cleanStores = storeList.filterNot { st ->
                    brandList.any { it.contains(st, ignoreCase = true) }
                }
                if (cleanStores.isNotEmpty()) {
                    if (isNotEmpty()) append(" (")
                    append(cleanStores.joinToString(" / "))
                    if (brandList.isNotEmpty()) append(")")
                }
            }
        }
        return buildFoodItem(
            code = code,
            name = resolvedName,
            brand = displayBrand,
            tagsList = extractTagStrings(categories),
            servingSize = servingSize,
            servingQuantity = servingQuantity,
            nutriments = n
        )
    }

    private fun extractTagStrings(element: JsonElement?): List<String> {
        return when (element) {
            is JsonArray -> element.mapNotNull { item ->
                (item as? JsonPrimitive)?.contentOrNull
                    ?.substringAfter(':')
                    ?.replace('-', ' ')
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
            is JsonPrimitive -> element.contentOrNull
                ?.split(',')
                ?.map { it.substringAfter(':').replace('-', ' ').trim() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            else -> emptyList()
        }
    }

    private fun buildFoodItem(
        code: String?,
        name: String,
        brand: String,
        tagsList: List<String>,
        servingSize: String?,
        servingQuantity: Double?,
        nutriments: OffNutrimentsDto
    ): FoodItem {
        val kcal = nutriments.energyKcal100g ?: 0.0
        val tagsText = tagsList.joinToString(" ").lowercase()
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

        fun toMg(raw: Double?): Double {
            if (raw == null || raw <= 0.0) return 0.0
            return if (raw < 10.0) raw * 1000.0 else raw
        }

        return FoodItem(
            id = 0L,
            externalKey = code?.let { "off_$it" },
            name = name,
            brand = brand,
            category = category,
            barcode = code,
            isLiquid = isDrink,
            defaultServingName = servingLabel,
            defaultServingAmount = servingAmt,
            hydrationContributionFactor = if (isDrink) 0.85 else 0.0,
            per100 = NutritionPer100(
                kcal = kcal,
                proteinG = nutriments.proteins100g ?: 0.0,
                carbsG = nutriments.carbohydrates100g ?: 0.0,
                sugarsG = nutriments.sugars100g ?: 0.0,
                fatsG = nutriments.fat100g ?: 0.0,
                saturatedFatsG = nutriments.saturatedFat100g ?: 0.0,
                fiberG = nutriments.fiber100g ?: 0.0,
                saltG = nutriments.salt100g ?: 0.0,
                calciumMg = toMg(nutriments.calcium100g),
                ironMg = toMg(nutriments.iron100g),
                vitaminCMg = toMg(nutriments.vitaminC100g),
                potassiumMg = toMg(nutriments.potassium100g)
            ),
            isFavorite = false,
            source = FoodSource.OPENFOODFACTS
        )
    }
}

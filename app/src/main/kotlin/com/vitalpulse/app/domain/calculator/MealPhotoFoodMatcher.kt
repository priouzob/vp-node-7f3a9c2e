package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class RawFoodCue(
    val rawLabel: String,
    val confidence: Float = 0.7f,
    val suggestedGramsOrMl: Double? = null,
    val zoneHint: String = "",
    val colorHint: PlateColorHint? = null,
    val estimatedPer100: NutritionPer100? = null,
    val isLiquid: Boolean = false,
    val preparationNote: String = "",
    val preferredCategoryHint: FoodCategory? = null
)

enum class PlateColorHint(val fallbackQuery: String, val fallbackLabelFr: String) {
    GREEN("brocoli|haricots verts|salade", "Légumes verts / Salade"),
    RED("tomate|bolognaise|sauce tomate", "Tomate / Sauce rouge"),
    GOLDEN("riz|pates|pommes de terre|pain", "Féculents (riz / pâtes / pain)"),
    BROWN("poulet|steak|boeuf|porc", "Viande grillée / Protéine"),
    CREAMY("yaourt|fromage|puree|lait", "Laitier / Fromage / Purée")
}

data class DetectedMealItem(
    val tempId: String,
    val detectedLabelFr: String,
    val matchedFood: FoodItem,
    val estimatedAmountGramsOrMl: Double,
    val confidence: Float,
    val zoneLabel: String = "",
    val alternativeMatches: List<FoodItem> = emptyList(),
    val isSelected: Boolean = true,
    val preparationNote: String = ""
)

data class PlateNutritionSummary(
    val selectedCount: Int,
    val totals: NutritionTotals,
    val percentages: DailyPercentages
)

@Serializable
private data class GeminiPlateEnvelopeDto(
    @SerialName("dish_summary") val dishSummary: String = "",
    val items: List<GeminiPlateEntryDto> = emptyList()
)

@Serializable
private data class GeminiPlateEntryDto(
    @SerialName("name_fr") val nameFr: String = "",
    val grams: Double? = null,
    val confidence: Float? = null,
    val zone: String = "",
    val note: String = "",
    val category: String = "",
    @SerialName("is_liquid") val isLiquid: Boolean? = null,
    @SerialName("kcal_100g") val kcal100g: Double? = null,
    @SerialName("protein_100g") val protein100g: Double? = null,
    @SerialName("carbs_100g") val carbs100g: Double? = null,
    @SerialName("sugars_100g") val sugars100g: Double? = null,
    @SerialName("fats_100g") val fats100g: Double? = null,
    @SerialName("sat_fat_100g") val satFat100g: Double? = null,
    @SerialName("fiber_100g") val fiber100g: Double? = null,
    @SerialName("salt_100g") val salt100g: Double? = null,
    @SerialName("calcium_mg_100g") val calciumMg100g: Double? = null,
    @SerialName("iron_mg_100g") val ironMg100g: Double? = null,
    @SerialName("vit_c_mg_100g") val vitCMg100g: Double? = null,
    @SerialName("potassium_mg_100g") val potassiumMg100g: Double? = null
)

/**
 * Pure domain matcher mapping vision cues, TFLite classes, OCR tokens, and Gemini Vision payloads
 * onto VitalPulse's offline catalog and full macro/micronutrient profiles.
 */
object MealPhotoFoodMatcher {

    private val tolerantJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun parseGeminiPlateJson(rawResponseText: String): List<RawFoodCue> =
        parseGeminiPlateStructured(rawResponseText).second

    fun parseGeminiPlateStructured(rawResponseText: String): Pair<String?, List<RawFoodCue>> {
        val cleaned = rawResponseText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) return null to emptyList()

        val objStart = cleaned.indexOf('{')
        val arrayStart = cleaned.indexOf('[')
        if (objStart >= 0 && (arrayStart < 0 || objStart < arrayStart)) {
            val objEnd = cleaned.lastIndexOf('}')
            if (objEnd > objStart) {
                val slice = cleaned.substring(objStart, objEnd + 1)
                val envelope = runCatching {
                    tolerantJson.decodeFromString<GeminiPlateEnvelopeDto>(slice)
                }.getOrNull()
                if (envelope != null && envelope.items.isNotEmpty()) {
                    val summary = envelope.dishSummary.trim().takeIf { it.isNotBlank() }
                    return summary to envelope.items.mapNotNull(::toRawCue)
                }
            }
        }

        if (arrayStart < 0) return null to emptyList()
        val arrayEnd = cleaned.lastIndexOf(']')
        if (arrayEnd <= arrayStart) return null to emptyList()
        val arraySlice = cleaned.substring(arrayStart, arrayEnd + 1)
        val parsed = runCatching {
            tolerantJson.decodeFromString<List<GeminiPlateEntryDto>>(arraySlice)
        }.getOrElse { emptyList() }
        return null to parsed.mapNotNull(::toRawCue)
    }

    fun matchCuesToFoods(
        cues: List<RawFoodCue>,
        allFoods: List<FoodItem>,
        maxItems: Int = 10
    ): List<DetectedMealItem> {
        if (cues.isEmpty()) return emptyList()

        val specificCues = cues.filter { cue ->
            val low = FoodSearchMatcher.normalize(cue.rawLabel)
            low.isNotBlank() &&
                low !in MealPhotoLabelCatalog.ignoredBackgroundLabels &&
                low !in MealPhotoLabelCatalog.broadContainerLabels
        }
        val activeCues = specificCues.ifEmpty {
            cues.filter { cue ->
                val low = FoodSearchMatcher.normalize(cue.rawLabel)
                low.isNotBlank() && low !in MealPhotoLabelCatalog.ignoredBackgroundLabels
            }
        }

        val results = mutableListOf<DetectedMealItem>()
        val usedFoodIds = HashSet<Long>()
        val usedFoodNames = HashSet<String>()

        val sortedCues = activeCues.sortedByDescending { it.confidence }
        for ((idx, cue) in sortedCues.withIndex()) {
            val resolved = resolveCueToFoods(cue, allFoods, usedFoodIds, usedFoodNames)
            if (resolved != null) {
                if (resolved.primary.id > 0L) {
                    usedFoodIds.add(resolved.primary.id)
                }
                usedFoodNames.add(resolved.primary.name.lowercase())
                results += DetectedMealItem(
                    tempId = "plate_${idx}_${resolved.primary.id}_${results.size}",
                    detectedLabelFr = resolved.labelFr,
                    matchedFood = resolved.primary,
                    estimatedAmountGramsOrMl = resolved.grams,
                    confidence = cue.confidence,
                    zoneLabel = cue.zoneHint,
                    alternativeMatches = resolved.alternatives,
                    preparationNote = cue.preparationNote
                )
                if (results.size >= maxItems) break
            }
        }
        return results
    }

    fun computePlateNutritionSummary(
        items: List<DetectedMealItem>,
        targets: DailyTargets
    ): PlateNutritionSummary {
        var total = NutritionTotals()
        var selectedCount = 0
        items.forEach { item ->
            if (item.isSelected) {
                selectedCount++
                val itemTotals = NutritionCalculator.computeFoodNutrition(
                    food = item.matchedFood,
                    amountGramsOrMl = item.estimatedAmountGramsOrMl
                )
                total += if (FoodSearchMatcher.isDrink(item.matchedFood) &&
                    !FoodSearchMatcher.isPureWater(item.matchedFood)
                ) {
                    itemTotals.copy(waterMl = 0)
                } else {
                    itemTotals
                }
            }
        }
        val percentages = NutritionCalculator.computeDailyPercentages(total, targets)
        return PlateNutritionSummary(
            selectedCount = selectedCount,
            totals = total,
            percentages = percentages
        )
    }

    private fun toRawCue(entry: GeminiPlateEntryDto): RawFoodCue? {
        val label = entry.nameFr.trim()
        if (label.isBlank()) return null

        val hasAnyNutrition = listOfNotNull(
            entry.kcal100g,
            entry.protein100g,
            entry.carbs100g,
            entry.fats100g
        ).any { it > 0.0 }

        val estPer100 = if (hasAnyNutrition) {
            NutritionPer100(
                kcal = (entry.kcal100g ?: 0.0).coerceIn(0.0, 950.0),
                proteinG = (entry.protein100g ?: 0.0).coerceIn(0.0, 100.0),
                carbsG = (entry.carbs100g ?: 0.0).coerceIn(0.0, 100.0),
                sugarsG = (entry.sugars100g ?: 0.0).coerceIn(0.0, 100.0),
                fatsG = (entry.fats100g ?: 0.0).coerceIn(0.0, 100.0),
                saturatedFatsG = (entry.satFat100g ?: 0.0).coerceIn(0.0, 100.0),
                fiberG = (entry.fiber100g ?: 0.0).coerceIn(0.0, 60.0),
                saltG = (entry.salt100g ?: 0.0).coerceIn(0.0, 15.0),
                calciumMg = (entry.calciumMg100g ?: 0.0).coerceIn(0.0, 2000.0),
                ironMg = (entry.ironMg100g ?: 0.0).coerceIn(0.0, 60.0),
                vitaminCMg = (entry.vitCMg100g ?: 0.0).coerceIn(0.0, 600.0),
                potassiumMg = (entry.potassiumMg100g ?: 0.0).coerceIn(0.0, 4000.0)
            )
        } else {
            null
        }

        val categoryHint = mapGeminiCategory(entry.category, entry.isLiquid == true)
        return RawFoodCue(
            rawLabel = label,
            confidence = (entry.confidence ?: 0.88f).coerceIn(0.1f, 1.0f),
            suggestedGramsOrMl = entry.grams?.coerceIn(3.0, 1200.0),
            zoneHint = entry.zone.trim(),
            estimatedPer100 = estPer100,
            isLiquid = entry.isLiquid == true || categoryHint == FoodCategory.BOISSON,
            preparationNote = entry.note.trim(),
            preferredCategoryHint = categoryHint
        )
    }

    private fun mapGeminiCategory(raw: String, isLiquid: Boolean): FoodCategory? {
        if (isLiquid) return FoodCategory.BOISSON
        val norm = FoodSearchMatcher.normalize(raw)
        return when {
            norm.contains("viande") || norm.contains("poisson") || norm.contains("oeuf") -> FoodCategory.VIANDE_POISSON
            norm.contains("feculent") || norm.contains("pain") || norm.contains("riz") || norm.contains("pate") -> FoodCategory.FECULENT
            norm.contains("legume") || norm.contains("fruit") -> FoodCategory.FRUIT_LEGUME
            norm.contains("laitier") || norm.contains("fromage") || norm.contains("yaourt") -> FoodCategory.LAITIER
            norm.contains("gras") || norm.contains("huile") || norm.contains("beurre") || norm.contains("sauce") -> FoodCategory.LIPIDE_OLEAGINEUX
            norm.contains("boisson") -> FoodCategory.BOISSON
            norm.contains("plat") || norm.contains("dessert") -> FoodCategory.PLAT_PREPARE
            else -> null
        }
    }

    private data class ResolvedCue(
        val labelFr: String,
        val primary: FoodItem,
        val alternatives: List<FoodItem>,
        val grams: Double
    )

    private fun resolveCueToFoods(
        cue: RawFoodCue,
        allFoods: List<FoodItem>,
        usedFoodIds: Set<Long>,
        usedFoodNames: Set<String>
    ): ResolvedCue? {
        val normLabel = FoodSearchMatcher.normalize(cue.rawLabel)
        val mapping = findMappingRule(normLabel)
        val searchQuery = when {
            mapping != null -> mapping.searchQuery
            normLabel in MealPhotoLabelCatalog.broadContainerLabels && cue.colorHint != null ->
                cue.colorHint.fallbackQuery
            else -> buildCleanSearchQueries(normLabel)
        }
        val displayLabel = when {
            cue.estimatedPer100 != null -> cue.rawLabel.trim().replaceFirstChar { it.uppercase() }
            mapping != null -> mapping.labelFr
            normLabel in MealPhotoLabelCatalog.broadContainerLabels && cue.colorHint != null ->
                cue.colorHint.fallbackLabelFr
            else -> cue.rawLabel.trim().replaceFirstChar { it.uppercase() }
        }
        val preferredCat = cue.preferredCategoryHint ?: mapping?.preferredCategory
        val candidates = searchCatalog(searchQuery, preferredCat, allFoods)
        val available = candidates.filter {
            it.id !in usedFoodIds && it.name.lowercase() !in usedFoodNames
        }
        val catalogHit = available.firstOrNull()

        val estGrams = (
            cue.suggestedGramsOrMl
                ?: mapping?.defaultGramsOrMl
                ?: catalogHit?.defaultServingAmount?.coerceIn(25.0, 350.0)
                ?: 120.0
            ).roundToInt().coerceAtLeast(3).toDouble()

        val primary = chooseOrSynthesizePrimary(
            cue = cue,
            displayLabel = displayLabel,
            normLabel = normLabel,
            mapping = mapping,
            preferredCat = preferredCat,
            catalogHit = catalogHit,
            estGrams = estGrams
        ) ?: return null

        val alternatives = candidates.filter { it.id != primary.id }.take(6)
        return ResolvedCue(displayLabel, primary, alternatives, estGrams)
    }

    private fun searchCatalog(
        searchQuery: String,
        preferredCategory: FoodCategory?,
        allFoods: List<FoodItem>
    ): List<FoodItem> {
        if (allFoods.isEmpty()) return emptyList()
        val queryOptions = searchQuery.split('|').map { it.trim() }.filter { it.isNotBlank() }
        val merged = LinkedHashMap<Long, FoodItem>()
        for (q in queryOptions) {
            FoodSearchMatcher.filterAndRank(
                foods = allFoods,
                query = q,
                selectedCategory = preferredCategory,
                maxResults = 12
            ).forEach { merged.putIfAbsent(it.id, it) }
        }
        if (merged.isEmpty() && preferredCategory != null) {
            for (q in queryOptions) {
                FoodSearchMatcher.filterAndRank(
                    foods = allFoods,
                    query = q,
                    selectedCategory = null,
                    maxResults = 12
                ).forEach { merged.putIfAbsent(it.id, it) }
            }
        }
        return merged.values.toList()
    }

    private fun chooseOrSynthesizePrimary(
        cue: RawFoodCue,
        displayLabel: String,
        normLabel: String,
        mapping: FoodMappingRule?,
        preferredCat: FoodCategory?,
        catalogHit: FoodItem?,
        estGrams: Double
    ): FoodItem? {
        val aiPer100 = cue.estimatedPer100
        if (aiPer100 != null) {
            if (catalogHit != null && hasTightLexicalOverlap(normLabel, catalogHit.name)) {
                val kcalDeltaPct = if (catalogHit.per100.kcal > 10.0) {
                    abs(catalogHit.per100.kcal - aiPer100.kcal) / catalogHit.per100.kcal
                } else {
                    1.0
                }
                if (kcalDeltaPct <= 0.35) {
                    return enrichMicronutrientsIfMissing(catalogHit, aiPer100, cue.preparationNote)
                }
            }
            return synthesizeFoodItem(
                displayLabel = displayLabel,
                normLabel = normLabel,
                category = preferredCat ?: FoodCategory.PLAT_PREPARE,
                isLiquid = cue.isLiquid || mapping?.isLiquid == true,
                per100 = aiPer100,
                estGrams = estGrams,
                brandLabel = if (cue.preparationNote.isNotBlank()) {
                    "IA Vision · ${cue.preparationNote}"
                } else {
                    "Estimation IA Vision"
                }
            )
        }

        if (catalogHit != null) return catalogHit

        val offlineFallback = mapping?.fallbackPer100 ?: return null
        return synthesizeFoodItem(
            displayLabel = displayLabel,
            normLabel = normLabel,
            category = preferredCat ?: FoodCategory.PLAT_PREPARE,
            isLiquid = cue.isLiquid || mapping.isLiquid,
            per100 = offlineFallback,
            estGrams = estGrams,
            brandLabel = "Référentiel culinaire VitalPulse"
        )
    }
}

private val mealMatcherStopWords = setOf(
    "de", "du", "des", "la", "le", "les", "et", "au", "aux", "en",
    "avec", "sans", "style", "maison", "grille", "grillee", "cuit",
    "cuite", "cuits", "cuites", "vapeur", "poele", "rotie", "roti",
    "frais", "fraiche", "sauce", "portion", "filet", "tranche"
)

private fun enrichMicronutrientsIfMissing(
    catalogHit: FoodItem,
    aiPer100: NutritionPer100,
    note: String
): FoodItem {
    val hitMicrosSum = catalogHit.per100.calciumMg +
        catalogHit.per100.ironMg +
        catalogHit.per100.vitaminCMg +
        catalogHit.per100.potassiumMg
    val aiMicrosSum = aiPer100.calciumMg + aiPer100.ironMg + aiPer100.vitaminCMg + aiPer100.potassiumMg
    if (hitMicrosSum > 0.0 || aiMicrosSum <= 0.0) {
        return catalogHit
    }
    val merged = catalogHit.per100.copy(
        fiberG = if (catalogHit.per100.fiberG > 0.0) catalogHit.per100.fiberG else aiPer100.fiberG,
        calciumMg = aiPer100.calciumMg,
        ironMg = aiPer100.ironMg,
        vitaminCMg = aiPer100.vitaminCMg,
        potassiumMg = aiPer100.potassiumMg
    )
    return catalogHit.copy(
        id = 0L,
        externalKey = "ai_enriched_${catalogHit.id}_${FoodSearchMatcher.normalize(catalogHit.name).replace(' ', '_')}",
        brand = listOf(catalogHit.brand, note).filter { it.isNotBlank() }.joinToString(" · "),
        per100 = merged,
        source = FoodSource.CUSTOM
    )
}

private fun synthesizeFoodItem(
    displayLabel: String,
    normLabel: String,
    category: FoodCategory,
    isLiquid: Boolean,
    per100: NutritionPer100,
    estGrams: Double,
    brandLabel: String
): FoodItem {
    val unit = if (isLiquid) "ml" else "g"
    val slug = normLabel.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "plat" }
    return FoodItem(
        id = 0L,
        externalKey = "ai_plate_$slug",
        name = displayLabel,
        brand = brandLabel,
        category = category,
        isLiquid = isLiquid,
        defaultServingName = "${estGrams.roundToInt()} $unit",
        defaultServingAmount = estGrams,
        hydrationContributionFactor = if (isLiquid) 0.9 else 0.0,
        per100 = per100,
        source = FoodSource.CUSTOM
    )
}

private fun hasTightLexicalOverlap(normCue: String, catalogName: String): Boolean {
    val cueTokens = tokenizeMeaningful(normCue)
    val catTokens = tokenizeMeaningful(FoodSearchMatcher.normalize(catalogName))
    if (cueTokens.isEmpty() || catTokens.isEmpty()) return false
    val shared = cueTokens.count { ct -> catTokens.any { it == ct || it.startsWith(ct) || ct.startsWith(it) } }
    return shared >= 1 && (shared * 2 >= cueTokens.size || shared >= 2)
}

private fun buildCleanSearchQueries(normLabel: String): String {
    val meaningful = tokenizeMeaningful(normLabel)
    val queries = linkedSetOf(normLabel)
    if (meaningful.size >= 2) {
        queries.add(meaningful.take(2).joinToString(" "))
    }
    if (meaningful.isNotEmpty()) {
        queries.add(meaningful.first())
        if (meaningful.size > 1) queries.add(meaningful.last())
    }
    return queries.joinToString("|")
}

private fun tokenizeMeaningful(normalizedText: String): List<String> =
    normalizedText
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in mealMatcherStopWords }

private fun findMappingRule(normLabel: String): FoodMappingRule? {
    MealPhotoLabelCatalog.labelDictionary[normLabel]?.let { return it }
    val tokens = normLabel.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
    var bestKeyLength = -1
    var bestRule: FoodMappingRule? = null
    for ((key, rule) in MealPhotoLabelCatalog.labelDictionary) {
        val matched = if (' ' in key) {
            normLabel.contains(key)
        } else {
            key in tokens || key.length >= 5 && tokens.any { it == "${key}s" || it == "${key}es" }
        }
        if (matched && key.length > bestKeyLength) {
            bestKeyLength = key.length
            bestRule = rule
        }
    }
    return bestRule
}

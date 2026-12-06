package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Raw food signal extracted from either on-device ML Kit image/object/text detectors
 * or an optional multimodal Vision AI response.
 */
data class RawFoodCue(
    val rawLabel: String,
    val confidence: Float = 0.7f,
    val suggestedGramsOrMl: Double? = null,
    val zoneHint: String = "",
    val colorHint: PlateColorHint? = null
)

enum class PlateColorHint(val fallbackQuery: String, val fallbackLabelFr: String) {
    GREEN("salade|haricots verts|brocoli", "Légumes verts / Salade"),
    RED("tomate|sauce tomate|bolognaise", "Tomate / Sauce tomate"),
    GOLDEN("poulet|pommes de terre|riz", "Féculent / Poulet rôti"),
    BROWN("steak|boeuf|pain complet", "Viande / Pain complet"),
    CREAMY("yaourt|skyr|riz|fromage blanc", "Riz / Laitage")
}

data class DetectedMealItem(
    val tempId: String,
    val detectedLabelFr: String,
    val matchedFood: FoodItem,
    val estimatedAmountGramsOrMl: Double,
    val confidence: Float,
    val zoneLabel: String = "",
    val alternativeMatches: List<FoodItem> = emptyList(),
    val isSelected: Boolean = true
)

@Serializable
private data class GeminiPlateEntryDto(
    @SerialName("name_fr") val nameFr: String = "",
    val grams: Double? = null,
    val confidence: Float? = null,
    val zone: String = ""
)

private data class FoodMappingRule(
    val labelFr: String,
    val searchQuery: String,
    val preferredCategory: FoodCategory? = null,
    val defaultGramsOrMl: Double = 120.0
)

/**
 * Pure domain matcher mapping raw vision labels / OCR fragments / JSON responses
 * onto concrete French products from VitalPulse's offline 15k+ catalog.
 */
object MealPhotoFoodMatcher {

    private val tolerantJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val ignoredBackgroundLabels = setOf(
        "tableware", "dishware", "plate", "platter", "bowl", "fork", "knife",
        "spoon", "cutlery", "chopsticks", "napkin", "tablecloth", "table",
        "furniture", "wood", "countertop", "kitchen", "restaurant", "hand",
        "finger", "person", "indoor", "room", "glassware", "cup", "mug",
        "bottle", "plastic", "ceramic", "metal", "servings", "garnish"
    )

    private val broadContainerLabels = setOf(
        "food", "dish", "cuisine", "meal", "ingredient", "recipe", "produce",
        "natural foods", "whole food", "staple food", "fast food", "comfort food",
        "junk food", "side dish", "main course", "lunch", "dinner", "breakfast",
        "brunch", "snack", "supper", "vegetable", "fruit", "meat", "dairy",
        "baked goods", "plant", "drink", "beverage"
    )

    private val labelDictionary: Map<String, FoodMappingRule> = mapOf(
        "chicken" to FoodMappingRule("Poulet", "blanc de poulet|poulet", FoodCategory.VIANDE_POISSON, 150.0),
        "poultry" to FoodMappingRule("Volaille", "poulet|dinde", FoodCategory.VIANDE_POISSON, 150.0),
        "turkey" to FoodMappingRule("Dinde", "escalope de dinde|dinde", FoodCategory.VIANDE_POISSON, 150.0),
        "steak" to FoodMappingRule("Steak / Bœuf", "steak hache|bavette|boeuf", FoodCategory.VIANDE_POISSON, 150.0),
        "beef" to FoodMappingRule("Bœuf", "steak|boeuf", FoodCategory.VIANDE_POISSON, 150.0),
        "pork" to FoodMappingRule("Porc", "porc|jambon", FoodCategory.VIANDE_POISSON, 140.0),
        "ham" to FoodMappingRule("Jambon", "jambon", FoodCategory.VIANDE_POISSON, 80.0),
        "bacon" to FoodMappingRule("Lardons / Bacon", "lardons|bacon", FoodCategory.VIANDE_POISSON, 50.0),
        "sausage" to FoodMappingRule("Saucisse", "saucisse|knacki|chipolata", FoodCategory.VIANDE_POISSON, 100.0),
        "fish" to FoodMappingRule("Poisson", "cabillaud|saumon|colin|poisson", FoodCategory.VIANDE_POISSON, 140.0),
        "salmon" to FoodMappingRule("Saumon", "saumon", FoodCategory.VIANDE_POISSON, 140.0),
        "tuna" to FoodMappingRule("Thon", "thon", FoodCategory.VIANDE_POISSON, 120.0),
        "shrimp" to FoodMappingRule("Crevettes", "crevettes", FoodCategory.VIANDE_POISSON, 100.0),
        "seafood" to FoodMappingRule("Fruits de mer", "crevettes|saumon|cabillaud", FoodCategory.VIANDE_POISSON, 130.0),
        "egg" to FoodMappingRule("Œuf", "oeuf entier|oeuf", FoodCategory.VIANDE_POISSON, 120.0),
        "omelette" to FoodMappingRule("Omelette", "omelette|oeuf", FoodCategory.VIANDE_POISSON, 160.0),
        "rice" to FoodMappingRule("Riz", "riz basmati|riz complet|riz", FoodCategory.FECULENT, 180.0),
        "pasta" to FoodMappingRule("Pâtes", "spaghetti|penne|coquillettes|pates", FoodCategory.FECULENT, 180.0),
        "spaghetti" to FoodMappingRule("Spaghettis", "spaghetti|pates", FoodCategory.FECULENT, 180.0),
        "noodle" to FoodMappingRule("Nouilles", "nouilles|pates", FoodCategory.FECULENT, 180.0),
        "macaroni" to FoodMappingRule("Macaroni / Pâtes", "coquillettes|pates", FoodCategory.FECULENT, 180.0),
        "lasagna" to FoodMappingRule("Lasagnes", "lasagnes", FoodCategory.PLAT_PREPARE, 300.0),
        "potato" to FoodMappingRule("Pommes de terre", "pommes de terre", FoodCategory.FECULENT, 180.0),
        "french fries" to FoodMappingRule("Frites", "frites", FoodCategory.FECULENT, 150.0),
        "fries" to FoodMappingRule("Frites", "frites", FoodCategory.FECULENT, 150.0),
        "mashed potato" to FoodMappingRule("Purée", "puree|pommes de terre", FoodCategory.FECULENT, 180.0),
        "bread" to FoodMappingRule("Pain", "baguette|pain complet|pain", FoodCategory.FECULENT, 60.0),
        "baguette" to FoodMappingRule("Baguette", "baguette|pain", FoodCategory.FECULENT, 70.0),
        "toast" to FoodMappingRule("Pain de mie", "pain de mie|pain", FoodCategory.FECULENT, 60.0),
        "croissant" to FoodMappingRule("Croissant", "croissant", FoodCategory.PLAT_PREPARE, 60.0),
        "sandwich" to FoodMappingRule("Sandwich", "sandwich|croque", FoodCategory.PLAT_PREPARE, 180.0),
        "hamburger" to FoodMappingRule("Burger", "burger", FoodCategory.PLAT_PREPARE, 220.0),
        "burger" to FoodMappingRule("Burger", "burger", FoodCategory.PLAT_PREPARE, 220.0),
        "pizza" to FoodMappingRule("Pizza", "pizza", FoodCategory.PLAT_PREPARE, 250.0),
        "quiche" to FoodMappingRule("Quiche", "quiche", FoodCategory.PLAT_PREPARE, 180.0),
        "sushi" to FoodMappingRule("Sushi / Maki", "sushi|maki|saumon", FoodCategory.PLAT_PREPARE, 180.0),
        "taco" to FoodMappingRule("Tacos / Wrap", "tacos|wrap", FoodCategory.PLAT_PREPARE, 220.0),
        "burrito" to FoodMappingRule("Wrap / Burrito", "wrap|tacos", FoodCategory.PLAT_PREPARE, 220.0),
        "salad" to FoodMappingRule("Salade", "salade|laitue|mache", FoodCategory.FRUIT_LEGUME, 100.0),
        "lettuce" to FoodMappingRule("Salade verte", "salade|laitue", FoodCategory.FRUIT_LEGUME, 80.0),
        "leaf vegetable" to FoodMappingRule("Légumes verts", "haricots verts|epinards|salade|brocoli", FoodCategory.FRUIT_LEGUME, 120.0),
        "spinach" to FoodMappingRule("Épinards", "epinards", FoodCategory.FRUIT_LEGUME, 120.0),
        "broccoli" to FoodMappingRule("Brocoli", "brocoli", FoodCategory.FRUIT_LEGUME, 150.0),
        "green beans" to FoodMappingRule("Haricots verts", "haricots verts", FoodCategory.FRUIT_LEGUME, 150.0),
        "carrot" to FoodMappingRule("Carottes", "carotte", FoodCategory.FRUIT_LEGUME, 120.0),
        "tomato" to FoodMappingRule("Tomates", "tomate", FoodCategory.FRUIT_LEGUME, 120.0),
        "cucumber" to FoodMappingRule("Concombre", "concombre", FoodCategory.FRUIT_LEGUME, 100.0),
        "bell pepper" to FoodMappingRule("Poivron", "poivron", FoodCategory.FRUIT_LEGUME, 100.0),
        "pepper" to FoodMappingRule("Poivron", "poivron", FoodCategory.FRUIT_LEGUME, 100.0),
        "avocado" to FoodMappingRule("Avocat", "avocat", FoodCategory.FRUIT_LEGUME, 100.0),
        "mushroom" to FoodMappingRule("Champignons", "champignons", FoodCategory.FRUIT_LEGUME, 100.0),
        "zucchini" to FoodMappingRule("Courgettes", "courgette", FoodCategory.FRUIT_LEGUME, 150.0),
        "eggplant" to FoodMappingRule("Aubergine", "aubergine", FoodCategory.FRUIT_LEGUME, 150.0),
        "corn" to FoodMappingRule("Maïs", "mais", FoodCategory.FRUIT_LEGUME, 100.0),
        "peas" to FoodMappingRule("Petits pois", "petits pois", FoodCategory.FRUIT_LEGUME, 120.0),
        "lentils" to FoodMappingRule("Lentilles", "lentilles", FoodCategory.FECULENT, 180.0),
        "onion" to FoodMappingRule("Oignon", "oignon", FoodCategory.FRUIT_LEGUME, 40.0),
        "apple" to FoodMappingRule("Pomme", "pomme", FoodCategory.FRUIT_LEGUME, 150.0),
        "banana" to FoodMappingRule("Banane", "banane", FoodCategory.FRUIT_LEGUME, 120.0),
        "orange" to FoodMappingRule("Orange", "orange", FoodCategory.FRUIT_LEGUME, 150.0),
        "strawberry" to FoodMappingRule("Fraises", "fraises", FoodCategory.FRUIT_LEGUME, 120.0),
        "berry" to FoodMappingRule("Fruits rouges", "myrtilles|framboises|fraises", FoodCategory.FRUIT_LEGUME, 100.0),
        "grape" to FoodMappingRule("Raisin", "raisin", FoodCategory.FRUIT_LEGUME, 120.0),
        "pear" to FoodMappingRule("Poire", "poire", FoodCategory.FRUIT_LEGUME, 150.0),
        "peach" to FoodMappingRule("Pêche", "peche", FoodCategory.FRUIT_LEGUME, 140.0),
        "kiwi" to FoodMappingRule("Kiwi", "kiwi", FoodCategory.FRUIT_LEGUME, 100.0),
        "melon" to FoodMappingRule("Melon", "melon", FoodCategory.FRUIT_LEGUME, 180.0),
        "watermelon" to FoodMappingRule("Pastèque", "pasteque", FoodCategory.FRUIT_LEGUME, 200.0),
        "pineapple" to FoodMappingRule("Ananas", "ananas", FoodCategory.FRUIT_LEGUME, 150.0),
        "mango" to FoodMappingRule("Mangue", "mangue", FoodCategory.FRUIT_LEGUME, 150.0),
        "cheese" to FoodMappingRule("Fromage", "emmental|comte|mozzarella|fromage", FoodCategory.LAITIER, 35.0),
        "yogurt" to FoodMappingRule("Yaourt / Skyr", "yaourt|skyr|fromage blanc", FoodCategory.LAITIER, 125.0),
        "ice cream" to FoodMappingRule("Glace", "glace|sorbet", FoodCategory.PLAT_PREPARE, 100.0),
        "milk" to FoodMappingRule("Lait", "lait", FoodCategory.BOISSON, 250.0),
        "coffee" to FoodMappingRule("Café", "cafe", FoodCategory.BOISSON, 150.0),
        "tea" to FoodMappingRule("Thé", "the", FoodCategory.BOISSON, 250.0),
        "juice" to FoodMappingRule("Jus de fruit", "jus", FoodCategory.BOISSON, 200.0),
        "soft drink" to FoodMappingRule("Soda", "coca|orangina|fanta|sprite|pepsi|soda", FoodCategory.BOISSON, 330.0),
        "soda" to FoodMappingRule("Soda", "coca|orangina|soda|pepsi", FoodCategory.BOISSON, 330.0),
        "cola" to FoodMappingRule("Cola", "coca|cola|pepsi", FoodCategory.BOISSON, 330.0),
        "water" to FoodMappingRule("Eau", "cristaline|evian|volvic|eau", FoodCategory.BOISSON, 250.0),
        "soup" to FoodMappingRule("Soupe / Velouté", "soupe|veloute", FoodCategory.PLAT_PREPARE, 250.0),
        "stew" to FoodMappingRule("Plat mijoté", "bourguignon|blanquette|mijote", FoodCategory.PLAT_PREPARE, 250.0),
        "curry" to FoodMappingRule("Curry", "curry", FoodCategory.PLAT_PREPARE, 280.0),
        "pancake" to FoodMappingRule("Pancake / Crêpe", "pancake|crepe", FoodCategory.PLAT_PREPARE, 100.0),
        "waffle" to FoodMappingRule("Gaufre", "gaufre", FoodCategory.PLAT_PREPARE, 80.0),
        "cake" to FoodMappingRule("Gâteau", "gateau|fondant|madeleine", FoodCategory.PLAT_PREPARE, 80.0),
        "pastry" to FoodMappingRule("Viennoiserie / Pâtisserie", "pain au chocolat|croissant|brioche", FoodCategory.PLAT_PREPARE, 75.0),
        "cookie" to FoodMappingRule("Biscuit / Cookie", "cookie|biscuit", FoodCategory.PLAT_PREPARE, 40.0),
        "chocolate" to FoodMappingRule("Chocolat", "chocolat", FoodCategory.PLAT_PREPARE, 30.0),
        "oatmeal" to FoodMappingRule("Flocons d'avoine", "flocons avoine|avoine", FoodCategory.FECULENT, 60.0),
        "cereal" to FoodMappingRule("Céréales / Muesli", "muesli|flocons avoine|cereales", FoodCategory.FECULENT, 60.0),
        "nut" to FoodMappingRule("Noix / Amandes", "amandes|noix", FoodCategory.LIPIDE_OLEAGINEUX, 30.0),
        "almond" to FoodMappingRule("Amandes", "amandes", FoodCategory.LIPIDE_OLEAGINEUX, 30.0),
        "sauce" to FoodMappingRule("Sauce", "sauce|ketchup|mayonnaise", null, 25.0),
        "rice dish" to FoodMappingRule("Riz cuisiné", "riz cantonais|paella|risotto|riz", FoodCategory.PLAT_PREPARE, 220.0)
    )

    fun parseGeminiPlateJson(rawResponseText: String): List<RawFoodCue> {
        val cleaned = rawResponseText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val arrayStart = cleaned.indexOf('[')
        val arrayEnd = cleaned.lastIndexOf(']')
        if (arrayStart < 0 || arrayEnd <= arrayStart) return emptyList()
        val arraySlice = cleaned.substring(arrayStart, arrayEnd + 1)
        val parsed = runCatching {
            tolerantJson.decodeFromString<List<GeminiPlateEntryDto>>(arraySlice)
        }.getOrElse { emptyList() }
        return parsed.mapNotNull { entry ->
            val label = entry.nameFr.trim()
            if (label.isBlank()) null else {
                RawFoodCue(
                    rawLabel = label,
                    confidence = (entry.confidence ?: 0.88f).coerceIn(0.1f, 1.0f),
                    suggestedGramsOrMl = entry.grams?.coerceIn(5.0, 1200.0),
                    zoneHint = entry.zone.trim()
                )
            }
        }
    }

    fun matchCuesToFoods(
        cues: List<RawFoodCue>,
        allFoods: List<FoodItem>,
        maxItems: Int = 8
    ): List<DetectedMealItem> {
        if (cues.isEmpty() || allFoods.isEmpty()) return emptyList()

        val specificCues = cues.filter { cue ->
            val low = FoodSearchMatcher.normalize(cue.rawLabel)
            low.isNotBlank() && low !in ignoredBackgroundLabels && low !in broadContainerLabels
        }
        val activeCues = specificCues.ifEmpty {
            cues.filter { cue ->
                val low = FoodSearchMatcher.normalize(cue.rawLabel)
                low.isNotBlank() && low !in ignoredBackgroundLabels
            }
        }

        val results = mutableListOf<DetectedMealItem>()
        val usedFoodIds = HashSet<Long>()
        val usedFoodNames = HashSet<String>()

        val sortedCues = activeCues.sortedByDescending { it.confidence }
        for ((idx, cue) in sortedCues.withIndex()) {
            val resolved = resolveCueToFoods(cue, allFoods, usedFoodIds, usedFoodNames)
            if (resolved != null) {
                usedFoodIds.add(resolved.primary.id)
                usedFoodNames.add(resolved.primary.name.lowercase())
                results += DetectedMealItem(
                    tempId = "plate_${idx}_${resolved.primary.id}",
                    detectedLabelFr = resolved.labelFr,
                    matchedFood = resolved.primary,
                    estimatedAmountGramsOrMl = resolved.grams,
                    confidence = cue.confidence,
                    zoneLabel = cue.zoneHint,
                    alternativeMatches = resolved.alternatives
                )
                if (results.size >= maxItems) break
            }
        }
        return results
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
            normLabel in broadContainerLabels && cue.colorHint != null -> cue.colorHint.fallbackQuery
            else -> normLabel
        }
        val displayLabel = when {
            mapping != null -> mapping.labelFr
            normLabel in broadContainerLabels && cue.colorHint != null -> cue.colorHint.fallbackLabelFr
            else -> cue.rawLabel.trim().replaceFirstChar { it.uppercase() }
        }
        val queryOptions = searchQuery.split('|').map { it.trim() }.filter { it.isNotBlank() }
        val merged = LinkedHashMap<Long, FoodItem>()
        for (q in queryOptions) {
            FoodSearchMatcher.filterAndRank(
                foods = allFoods,
                query = q,
                selectedCategory = mapping?.preferredCategory,
                maxResults = 12
            ).forEach { merged.putIfAbsent(it.id, it) }
        }
        val candidates = merged.values.toList()
        val available = candidates.filter { it.id !in usedFoodIds && it.name.lowercase() !in usedFoodNames }
        val primary = available.firstOrNull() ?: return null
        val alternatives = candidates.filter { it.id != primary.id }.take(5)

        val estGrams = (
            cue.suggestedGramsOrMl
                ?: mapping?.defaultGramsOrMl
                ?: primary.defaultServingAmount.coerceIn(30.0, 350.0)
            ).roundToInt().toDouble()

        return ResolvedCue(displayLabel, primary, alternatives, estGrams)
    }

    private fun findMappingRule(normLabel: String): FoodMappingRule? {
        labelDictionary[normLabel]?.let { return it }
        return labelDictionary.entries.firstOrNull { (key, _) ->
            normLabel.contains(key) || key.contains(normLabel)
        }?.value
    }
}

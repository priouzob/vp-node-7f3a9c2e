package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionTotals
import java.text.Normalizer

/**
 * Tolerant French food search matcher supporting accents, hyphens, ligatures (oe/ae),
 * multi-word queries, brands, barcodes, and automatic category fallback.
 */
object FoodSearchMatcher {

    private val diacriticsRegex = Regex("\\p{Mn}+")
    private val separatorsRegex = Regex("[-_'.,/()&]+")
    private val whitespaceRegex = Regex("\\s+")

    private data class IndexedFood(
        val food: FoodItem,
        val normName: String,
        val normBrand: String,
        val normCat: String,
        val normBarcode: String,
        val haystack: String
    )

    private val indexLock = Any()
    private var cachedSourceList: List<FoodItem>? = null
    private var cachedSourceSize: Int = -1
    private var cachedIndex: List<IndexedFood> = emptyList()

    private val synonyms: Map<String, List<String>> = mapOf(
        "croque" to listOf("croque", "panini", "sandwich"),
        "sandwich" to listOf("sandwich", "croque", "wrap", "panini", "bagel", "tacos", "burger"),
        "pate" to listOf("pates", "spaghetti", "penne", "coquillettes", "tagliatelles", "raviolis", "gnocchi", "lasagnes"),
        "pates" to listOf("pates", "spaghetti", "penne", "coquillettes", "tagliatelles", "raviolis", "gnocchi", "lasagnes"),
        "poulet" to listOf("poulet", "dinde", "aiguillettes", "nuggets", "cordon"),
        "soda" to listOf("coca", "pepsi", "fanta", "sprite", "orangina", "oasis", "schweppes", "ice tea"),
        "yaourt" to listOf("yaourt", "skyr", "fromage blanc", "activia", "hipro", "petits suisses", "danette"),
        "fromage" to listOf("fromage", "emmental", "comte", "mozzarella", "camembert", "brie", "chevre", "feta", "parmesan", "raclette", "kiri", "babybel"),
        "gateau" to listOf("gateau", "madeleine", "cookie", "brownie", "biscuit", "gaufre", "crepe", "brioche"),
        "biscuit" to listOf("biscuit", "petit beurre", "prince", "oreo", "granola", "mikado", "bn", "speculoos"),
        "poisson" to listOf("poisson", "saumon", "thon", "cabillaud", "colin", "sardines", "maquereaux", "dorade", "bar", "truite", "lieu"),
        "viande" to listOf("boeuf", "steak", "poulet", "dinde", "porc", "veau", "jambon", "bavette", "entrecote")
    )

    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        var lastWasSpace = true
        var needsRareUnicodeFallback = false

        for (i in 0 until raw.length) {
            val ch = raw[i]
            if (ch.code > 0x017F) {
                needsRareUnicodeFallback = true
                break
            }
            lastWasSpace = appendNormalizedLatinChar(sb, ch, lastWasSpace)
        }
        if (needsRareUnicodeFallback) {
            val decomposed = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            return diacriticsRegex.replace(decomposed, "")
                .replace("œ", "oe")
                .replace("æ", "ae")
                .replace(separatorsRegex, " ")
                .replace(whitespaceRegex, " ")
                .trim()
        }
        val len = sb.length
        if (len > 0 && sb[len - 1] == ' ') sb.setLength(len - 1)
        return sb.toString()
    }

    private fun appendNormalizedLatinChar(
        sb: StringBuilder,
        ch: Char,
        lastWasSpace: Boolean
    ): Boolean {
        return when (ch) {
            in 'a'..'z', in '0'..'9' -> { sb.append(ch); false }
            in 'A'..'Z' -> { sb.append((ch.code + 32).toChar()); false }
            'œ', 'Œ' -> { sb.append("oe"); false }
            'æ', 'Æ' -> { sb.append("ae"); false }
            'à', 'â', 'ä', 'á', 'ã', 'å', 'À', 'Â', 'Ä', 'Á', 'Ã', 'Å' -> { sb.append('a'); false }
            'ç', 'Ç' -> { sb.append('c'); false }
            'é', 'è', 'ê', 'ë', 'É', 'È', 'Ê', 'Ë' -> { sb.append('e'); false }
            'î', 'ï', 'í', 'ì', 'Î', 'Ï', 'Í', 'Ì' -> { sb.append('i'); false }
            'ñ', 'Ñ' -> { sb.append('n'); false }
            'ô', 'ö', 'ò', 'ó', 'õ', 'ø', 'Ô', 'Ö', 'Ò', 'Ó', 'Õ', 'Ø' -> { sb.append('o'); false }
            'ù', 'û', 'ü', 'ú', 'Ù', 'Û', 'Ü', 'Ú' -> { sb.append('u'); false }
            'ÿ', 'ý', 'Ÿ', 'Ý' -> { sb.append('y'); false }
            ' ', '\t', '\n', '\r', '-', '_', '\'', '.', ',', '/', '(', ')', '&' -> {
                if (!lastWasSpace) sb.append(' ')
                true
            }
            else -> {
                val low = ch.lowercaseChar()
                if (low.isWhitespace()) {
                    if (!lastWasSpace) sb.append(' ')
                    true
                } else {
                    sb.append(low)
                    false
                }
            }
        }
    }

    fun warmIndex(foods: List<FoodItem>) {
        if (foods.isNotEmpty()) {
            getOrBuildIndex(foods)
        }
    }

    private fun getOrBuildIndex(foods: List<FoodItem>): List<IndexedFood> {
        synchronized(indexLock) {
            if (cachedSourceList === foods && cachedSourceSize == foods.size) {
                return cachedIndex
            }
        }
        val built = foods.map { food ->
            val normName = normalize(food.name)
            val normBrand = normalize(food.brand)
            val normCat = normalize(food.category.labelFr)
            val normBarcode = food.barcode?.trim().orEmpty()
            IndexedFood(
                food = food,
                normName = normName,
                normBrand = normBrand,
                normCat = normCat,
                normBarcode = normBarcode,
                haystack = "$normName $normBrand $normCat $normBarcode"
            )
        }
        synchronized(indexLock) {
            cachedSourceList = foods
            cachedSourceSize = foods.size
            cachedIndex = built
        }
        return built
    }

    fun filterAndRank(
        foods: List<FoodItem>,
        query: String,
        selectedCategory: FoodCategory? = null,
        maxResults: Int = 150
    ): List<FoodItem> {
        val normQuery = normalize(query)
        val tokens = normQuery.split(' ').filter { it.isNotBlank() }

        if (tokens.isEmpty()) {
            val base = if (selectedCategory == null) foods else foods.filter { it.category == selectedCategory }
            return if (maxResults > 0 && base.size > maxResults) base.take(maxResults) else base
        }

        val indexed = getOrBuildIndex(foods)
        val scored = indexed.mapNotNull { entry ->
            val score = scoreIndexedFood(entry, normQuery, tokens, selectedCategory)
            if (score > 0) score to entry.food else null
        }

        val categoryMatches = if (selectedCategory != null) {
            scored.filter { it.second.category == selectedCategory }
        } else {
            scored
        }

        // Fallback cleanly across all categories if user typed a food belonging to another category
        val effective = categoryMatches.ifEmpty { scored }
        val sorted = effective
            .sortedWith(
                compareByDescending<Pair<Int, FoodItem>> { it.first }
                    .thenBy { it.second.name.length }
                    .thenBy { it.second.name }
            )
            .map { it.second }
        return if (maxResults > 0 && sorted.size > maxResults) sorted.take(maxResults) else sorted
    }

    private fun scoreIndexedFood(
        entry: IndexedFood,
        normQuery: String,
        tokens: List<String>,
        selectedCategory: FoodCategory?
    ): Int {
        val food = entry.food
        val normName = entry.normName
        val normBrand = entry.normBrand
        val normBarcode = entry.normBarcode
        val haystack = entry.haystack

        val allTokensMatch = tokens.all { token ->
            if (haystack.contains(token)) {
                true
            } else if (token.length >= 4 && (token.endsWith("s") || token.endsWith("x"))) {
                haystack.contains(token.dropLast(1))
            } else {
                false
            }
        }
        val synonymBonus = if (!allTokensMatch && tokens.size == 1) {
            val syns = synonyms[tokens.first()].orEmpty()
            if (syns.any { haystack.contains(it) }) 1 else 0
        } else {
            0
        }
        if (!allTokensMatch && synonymBonus == 0) return 0

        var score = if (allTokensMatch) 20 else 5
        if (normBarcode.isNotEmpty() && normBarcode == normQuery) score += 200
        if (normName.startsWith(normQuery)) score += 120
        if (normName.contains(normQuery)) score += 60
        if (normBrand.contains(normQuery)) score += 40
        if (selectedCategory != null && food.category == selectedCategory) score += 25
        if (food.isFavorite) score += 12
        if (food.externalKey?.startsWith("vp_") == true) score += 18
        if (normName.length <= 42) score += 8
        return score
    }

    val bottledWaterPresets: List<String> = listOf(
        "Cristaline",
        "Evian",
        "Volvic",
        "Hépar",
        "Vittel",
        "Contrex",
        "Perrier",
        "Badoit",
        "San Pellegrino",
        "Mont Roucous",
        "Courmayeur",
        "Salvetat"
    )

    private val pureWaterBrandTokens = setOf(
        "cristaline", "evian", "volvic", "vittel", "hepar", "contrex", "courmayeur",
        "perrier", "badoit", "pellegrino", "rozana", "quezac", "salvetat", "wattwiller",
        "thonon", "roucous", "orezza", "amand", "vichy", "yorre", "st-yorre", "st-amand"
    )

    private val pureWaterExcludeTokens = setOf(
        "aromatis", "aromatisee", "aromatise", "sirop", "fraise", "citron", "peche",
        "framboise", "menthe", "pomme", "mangue", "grenade", "orange", "sucre", "sucree",
        "edulcorant", "tonic", "schweppes", "coco", "aloe", "vita", "cola", "coca",
        "pepsi", "soda", "limonade", "the", "cafe", "infusion", "tisane", "jus", "nectar",
        "kombucha", "kefir", "lait", "biere", "vin", "cidre", "energie", "energisant",
        "monster", "powerade", "gatorade"
    )

    private val solidOrCondimentExcludeTokens = setOf(
        "huile", "vinaigre", "sauce", "ketchup", "mayonnaise", "moutarde", "pesto",
        "vinaigrette", "soupe", "veloute", "potage", "bouillon", "gaspacho",
        "yaourt", "skyr", "fromage", "compote", "confiture", "miel", "creme",
        "beurre", "glace", "sorbet", "pate", "chocolat", "tablette", "biscuit"
    )

    private val unmistakableDrinkTokens = setOf(
        "coca", "cola", "pepsi", "fanta", "sprite", "orangina", "oasis", "schweppes",
        "soda", "limonade", "jus", "nectar", "smoothie", "sirop", "diabolo", "monster",
        "powerade", "gatorade", "boisson", "cappuccino", "espresso", "tisane",
        "infusion", "kombucha", "kefir", "milkshake", "biere", "cidre"
    )

    fun isPureWater(food: FoodItem): Boolean = isPureWaterName(
        name = "${food.name} ${food.brand}",
        kcalPer100 = food.per100.kcal,
        carbsPer100 = food.per100.carbsG,
        externalKey = food.externalKey
    )

    fun isPureWaterName(
        name: String,
        kcalPer100: Double = 0.0,
        carbsPer100: Double = 0.0,
        externalKey: String? = null
    ): Boolean {
        if (kcalPer100 > 5.0 || carbsPer100 > 1.0) return false
        val tokens = normalize(name).split(' ').filter { it.isNotBlank() }
        if (tokens.any { tok -> pureWaterExcludeTokens.any { ex -> tok.startsWith(ex) } }) {
            return false
        }
        if (externalKey?.startsWith("eau_") == true) return true
        return "eau" in tokens || tokens.any { it in pureWaterBrandTokens }
    }

    fun isDrink(food: FoodItem): Boolean {
        if (isPureWater(food)) return true
        if (food.category == FoodCategory.BOISSON) return true
        val tokens = normalize("${food.name} ${food.brand}").split(' ').filter { it.isNotBlank() }
        if (tokens.any { it in solidOrCondimentExcludeTokens }) return false
        return food.isLiquid || tokens.any { it in unmistakableDrinkTokens }
    }

    fun resolveDrinkTargetSlot(food: FoodItem, requestedSlot: MealSlot): MealSlot = when {
        isPureWater(food) -> MealSlot.EAU
        isDrink(food) -> MealSlot.BOISSON
        requestedSlot == MealSlot.EAU -> MealSlot.COLLATION
        else -> requestedSlot
    }
}

fun FoodLogEntry.pureWaterMl(): Int {
    if (nutrition.waterMl <= 0) return 0
    if (mealSlot == MealSlot.EAU) return nutrition.waterMl
    return if (FoodSearchMatcher.isPureWaterName("$foodNameSnapshot $brandSnapshot", nutrition.kcal, nutrition.carbsG)) {
        nutrition.waterMl
    } else {
        0
    }
}

fun List<FoodLogEntry>.sumStrictWaterNutrition(): NutritionTotals {
    if (isEmpty()) return NutritionTotals()
    var total = NutritionTotals()
    var strictWater = 0
    for (entry in this) {
        total += entry.nutrition
        strictWater += entry.pureWaterMl()
    }
    return total.copy(waterMl = strictWater)
}

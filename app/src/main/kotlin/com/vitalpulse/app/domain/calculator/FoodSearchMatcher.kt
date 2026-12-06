package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import java.text.Normalizer

/**
 * Tolerant French food search matcher supporting accents, hyphens, ligatures (oe/ae),
 * multi-word queries, brands, barcodes, and automatic category fallback.
 */
object FoodSearchMatcher {

    private val diacriticsRegex = Regex("\\p{Mn}+")
    private val separatorsRegex = Regex("[-_'.,/()&]+")
    private val whitespaceRegex = Regex("\\s+")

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
        val decomposed = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "")
            .replace("œ", "oe")
            .replace("æ", "ae")
            .replace(separatorsRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun filterAndRank(
        foods: List<FoodItem>,
        query: String,
        selectedCategory: FoodCategory? = null
    ): List<FoodItem> {
        val normQuery = normalize(query)
        val tokens = normQuery.split(' ').filter { it.isNotBlank() }

        if (tokens.isEmpty()) {
            return if (selectedCategory == null) foods else foods.filter { it.category == selectedCategory }
        }

        val scored = foods.mapNotNull { food ->
            val score = scoreFood(food, normQuery, tokens, selectedCategory)
            if (score > 0) score to food else null
        }

        val categoryMatches = if (selectedCategory != null) {
            scored.filter { it.second.category == selectedCategory }
        } else {
            scored
        }

        // Fallback cleanly across all categories if user typed a food belonging to another category
        val effective = categoryMatches.ifEmpty { scored }
        return effective
            .sortedWith(compareByDescending<Pair<Int, FoodItem>> { it.first }.thenBy { it.second.name })
            .map { it.second }
    }

    private fun scoreFood(
        food: FoodItem,
        normQuery: String,
        tokens: List<String>,
        selectedCategory: FoodCategory?
    ): Int {
        val normName = normalize(food.name)
        val normBrand = normalize(food.brand)
        val normCat = normalize(food.category.labelFr)
        val normBarcode = food.barcode?.trim().orEmpty()
        val haystack = "$normName $normBrand $normCat $normBarcode"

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
        return score
    }
}

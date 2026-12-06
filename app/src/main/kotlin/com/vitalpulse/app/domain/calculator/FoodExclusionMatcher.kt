package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem

object FoodExclusionMatcher {

    val commonAllergenChips: List<Pair<String, String>> = listOf(
        "porc" to "Sans porc",
        "lait" to "Sans lactose / lait",
        "gluten" to "Sans gluten",
        "poisson" to "Sans poisson",
        "crevette" to "Sans crustacés",
        "oeuf" to "Sans œufs",
        "noix" to "Sans arachides / noix",
        "soja" to "Sans soja"
    )

    private val allergenGroups: Map<String, List<String>> = mapOf(
        "porc" to listOf("porc", "jambon", "lardon", "sauciss", "saucisse", "bacon", "charcut", "boudin", "rillette", "rosette", "chorizo", "cervelas", "knacki"),
        "lait" to listOf("lait", "lactose", "yaourt", "yogourt", "fromage", "skyr", "emmental", "comte", "mozzarella", "camembert", "brie", "chevre", "feta", "parmesan", "parmigiano", "kiri", "babybel", "beurre", "creme", "danette", "activia", "hipro", "lactel", "milbona"),
        "lactose" to listOf("lait", "lactose", "yaourt", "yogourt", "fromage", "skyr", "emmental", "comte", "mozzarella", "camembert", "brie", "chevre", "feta", "parmesan", "parmigiano", "beurre", "creme"),
        "gluten" to listOf("gluten", "ble", "pain", "baguette", "mie", "pates", "spaghetti", "penne", "tagliatelle", "coquillette", "farine", "croissant", "brioche", "biscuit", "pizza", "croque", "panini", "wrap", "seigle", "orge", "semoule", "gnocchi"),
        "poisson" to listOf("poisson", "saumon", "thon", "sardine", "cabillaud", "colin", "maquereau", "truite", "dorade", "lieu", "merlu", "harang", "bar", "surimi"),
        "crevette" to listOf("crevette", "moule", "crabe", "langoustine", "calamar", "fruits de mer", "crustace"),
        "oeuf" to listOf("oeuf", "oeufs", "omelette", "mayonnaise", "meringue"),
        "noix" to listOf("noix", "amande", "noisette", "cacahuete", "arachide", "pistache", "cajou", "pecan"),
        "arachide" to listOf("arachide", "cacahuete", "beurre de cacahuete"),
        "soja" to listOf("soja", "tofu", "edamame", "tempeh")
    )

    fun isExcluded(name: String, brand: String, category: FoodCategory?, exclusions: List<String>): Boolean {
        if (exclusions.isEmpty()) return false
        val hay = FoodSearchMatcher.normalize("$name $brand")
        if (hay.isBlank()) return false
        val isPlantDairyAlt = hay.contains("soja") || hay.contains("amande") || hay.contains("avoine")
        return exclusions.any { rawTerm ->
            val term = FoodSearchMatcher.normalize(rawTerm)
            when {
                term.isBlank() -> false
                category == FoodCategory.LAITIER && !isPlantDairyAlt && (term == "lait" || term == "lactose") -> true
                else -> (allergenGroups[term] ?: listOf(term)).any { kw -> hay.contains(kw) }
            }
        }
    }

    fun isFoodExcluded(food: FoodItem, exclusions: List<String>): Boolean =
        isExcluded(food.name, food.brand, food.category, exclusions)
}

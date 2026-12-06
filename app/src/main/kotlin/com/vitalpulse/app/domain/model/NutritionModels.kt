package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class FoodCategory(val labelFr: String) {
    BOISSON("Boissons"),
    LAITIER("Laitiers"),
    PLAT_PREPARE("Plats & Snacks"),
    VIANDE_POISSON("Viandes & Œufs"),
    FECULENT("Féculents & Pains"),
    FRUIT_LEGUME("Fruits & Légumes"),
    LIPIDE_OLEAGINEUX("Gras & Oléagineux"),
    SUPPLEMENT("Sport & Protéines"),
    PERSO("Mes aliments")
}

@Serializable
enum class FoodSource {
    CURATED,
    OPENFOODFACTS,
    CUSTOM
}

@Serializable
enum class MealSlot(val labelFr: String, val sortOrder: Int) {
    PETIT_DEJEUNER("Petit-déjeuner", 0),
    DEJEUNER("Déjeuner", 1),
    COLLATION("Collation", 2),
    DINER("Dîner", 3),
    EAU("Eau", 4),
    BOISSON("Boissons", 5)
}

@Serializable
data class NutritionPer100(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val sugarsG: Double = 0.0,
    val fatsG: Double = 0.0,
    val saturatedFatsG: Double = 0.0,
    val fiberG: Double = 0.0,
    val saltG: Double = 0.0,
    val calciumMg: Double = 0.0,
    val ironMg: Double = 0.0,
    val vitaminCMg: Double = 0.0,
    val potassiumMg: Double = 0.0
)

@Serializable
data class NutritionTotals(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val sugarsG: Double = 0.0,
    val fatsG: Double = 0.0,
    val saturatedFatsG: Double = 0.0,
    val fiberG: Double = 0.0,
    val saltG: Double = 0.0,
    val waterMl: Int = 0,
    val calciumMg: Double = 0.0,
    val ironMg: Double = 0.0,
    val vitaminCMg: Double = 0.0,
    val potassiumMg: Double = 0.0
) {
    operator fun plus(other: NutritionTotals): NutritionTotals = NutritionTotals(
        kcal = kcal + other.kcal,
        proteinG = proteinG + other.proteinG,
        carbsG = carbsG + other.carbsG,
        sugarsG = sugarsG + other.sugarsG,
        fatsG = fatsG + other.fatsG,
        saturatedFatsG = saturatedFatsG + other.saturatedFatsG,
        fiberG = fiberG + other.fiberG,
        saltG = saltG + other.saltG,
        waterMl = waterMl + other.waterMl,
        calciumMg = calciumMg + other.calciumMg,
        ironMg = ironMg + other.ironMg,
        vitaminCMg = vitaminCMg + other.vitaminCMg,
        potassiumMg = potassiumMg + other.potassiumMg
    )
}

@Serializable
data class FoodItem(
    val id: Long = 0L,
    val externalKey: String? = null,
    val name: String,
    val brand: String = "",
    val category: FoodCategory = FoodCategory.PLAT_PREPARE,
    val barcode: String? = null,
    val isLiquid: Boolean = false,
    val defaultServingName: String = "1 portion",
    val defaultServingAmount: Double = 100.0,
    val hydrationContributionFactor: Double = 0.0,
    val per100: NutritionPer100 = NutritionPer100(),
    val isFavorite: Boolean = false,
    val source: FoodSource = FoodSource.CURATED
)

@Serializable
data class FoodLogEntry(
    val id: Long = 0L,
    val dateEpochDay: Long,
    val mealSlot: MealSlot,
    val foodId: Long? = null,
    val foodNameSnapshot: String,
    val brandSnapshot: String = "",
    val quantityLabel: String,
    val amountGramsOrMl: Double,
    val isLiquid: Boolean = false,
    val nutrition: NutritionTotals,
    val linkedTaskInstanceId: Long? = null,
    val loggedAtMillis: Long = 0L,
    val isPlanned: Boolean = false
)

@Serializable
data class DailyPercentages(
    val kcalPct: Double = 0.0,
    val proteinPct: Double = 0.0,
    val carbsPct: Double = 0.0,
    val fatsPct: Double = 0.0,
    val saturatedFatsPct: Double = 0.0,
    val sugarsPct: Double = 0.0,
    val fiberPct: Double = 0.0,
    val saltPct: Double = 0.0,
    val waterPct: Double = 0.0,
    val calciumPct: Double = 0.0,
    val ironPct: Double = 0.0,
    val vitaminCPct: Double = 0.0,
    val potassiumPct: Double = 0.0
)

@Serializable
data class NutrientImpactPreview(
    val addedNutrition: NutritionTotals,
    val addedPct: DailyPercentages,
    val projectedTotal: NutritionTotals,
    val projectedPct: DailyPercentages
)

@Serializable
data class MealComboIngredient(
    val foodId: Long? = null,
    val externalKey: String? = null,
    val foodName: String,
    val brand: String = "",
    val amountGramsOrMl: Double,
    val isLiquid: Boolean = false,
    val hydrationContributionFactor: Double = 0.0,
    val per100: NutritionPer100 = NutritionPer100(),
    val quantityLabel: String = ""
)

@Serializable
data class MealCombo(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val defaultMealSlot: MealSlot = MealSlot.DEJEUNER,
    val ingredients: List<MealComboIngredient> = emptyList()
)

@Serializable
data class ShoppingItem(
    val id: Long = 0L,
    val name: String,
    val brand: String = "",
    val totalQuantityText: String,
    val totalGramsOrMl: Double = 0.0,
    val mealSlotsSummary: String = "",
    val isChecked: Boolean = false,
    val weekStartEpochDay: Long = 0L,
    val isManual: Boolean = false
)

@Serializable
data class MacroGapSuggestion(
    val food: FoodItem? = null,
    val combo: MealCombo? = null,
    val title: String,
    val subtitle: String,
    val servingLabel: String,
    val amountGramsOrMl: Double,
    val nutrition: NutritionTotals,
    val matchReason: String
)

enum class NutrientFocus(
    val labelFr: String,
    val unit: String,
    val descriptionFr: String,
    val isLowerBetter: Boolean = false
) {
    KCAL("Calories", "kcal", "Énergie totale restante"),
    PROTEIN("Protéines", "g", "Maintien musculaire & satiété"),
    CARBS("Glucides", "g", "Énergie & récupération"),
    FATS("Lipides", "g", "Acides gras essentiels & hormones"),
    FIBER("Fibres", "g", "Digestion & assimilation"),
    WATER("Hydratation", "ml", "Volume hydrique total"),
    CALCIUM("Calcium", "mg", "Santé osseuse & contraction musculaire"),
    IRON("Fer", "mg", "Oxygénation & lutte contre la fatigue"),
    VITAMIN_C("Vitamine C", "mg", "Immunité, tonus & absorption du fer"),
    POTASSIUM("Potassium", "mg", "Équilibre électrolytique & récupération")
}

@Serializable
data class FridgePantryItem(
    val name: String,
    val amountGramsOrMl: Double,
    val isLiquid: Boolean = false
)

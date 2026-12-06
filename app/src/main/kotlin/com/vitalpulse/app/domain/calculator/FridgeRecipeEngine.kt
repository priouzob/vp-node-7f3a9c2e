package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.UserProfile
import kotlin.math.roundToInt

data class RecipeIngredientSpec(
    val matchKeywords: List<String>,
    val labelFr: String,
    val amountGramsOrMl: Double,
    val isLiquid: Boolean = false,
    val fallbackPer100: NutritionPer100
)

data class ResolvedRecipeIngredient(
    val labelFr: String,
    val amountGramsOrMl: Double,
    val isLiquid: Boolean,
    val inPantry: Boolean,
    val resolvedFood: FoodItem?,
    val nutrition: NutritionTotals
)

data class FridgeRecipeSuggestion(
    val id: String,
    val title: String,
    val description: String,
    val defaultMealSlot: MealSlot,
    val prepMinutes: Int,
    val steps: List<String>,
    val ingredients: List<ResolvedRecipeIngredient>,
    val matchedNames: List<String>,
    val missingNames: List<String>,
    val totals: NutritionTotals,
    val percentages: DailyPercentages,
    val matchPercent: Int,
    val profileNote: String
)

private data class RecipeTemplate(
    val id: String,
    val title: String,
    val description: String,
    val slot: MealSlot,
    val prepMinutes: Int,
    val steps: List<String>,
    val specs: List<RecipeIngredientSpec>
)

object FridgeRecipeEngine {

    val quickPantryChips: List<String> = listOf(
        "Œufs", "Beurre", "Lait", "Flocons d'avoine", "Blanc de poulet",
        "Saumon", "Thon", "Riz basmati", "Pâtes", "Emmental râpé",
        "Skyr / Yaourt", "Banane", "Pomme", "Tomate", "Avocat",
        "Poivron", "Épinards", "Pain complet", "Jambon", "Pomme de terre",
        "Lentilles", "Chocolat noir", "Amandes", "Huile d'olive"
    )

    fun suggestRecipes(
        pantryItems: List<String>,
        allFoods: List<FoodItem>,
        profile: UserProfile,
        targets: DailyTargets,
        exclusions: List<String> = emptyList(),
        limit: Int = 18
    ): List<FridgeRecipeSuggestion> {
        val normPantry = pantryItems.map { FoodSearchMatcher.normalize(it) }.filter { it.isNotBlank() }
        if (normPantry.isEmpty()) return emptyList()

        val safeFoods = allFoods.filterNot { FoodExclusionMatcher.isFoodExcluded(it, exclusions) }

        val evaluated = CURATED_RECIPES.mapNotNull { template ->
            evaluateTemplate(template, normPantry, safeFoods, profile, targets, exclusions)
        }

        val readyOrPartial = evaluated
            .filter { it.matchedNames.isNotEmpty() }
            .sortedWith(
                compareByDescending<FridgeRecipeSuggestion> { it.matchPercent }
                    .thenBy { it.missingNames.size }
                    .thenByDescending { it.matchedNames.size }
                    .thenByDescending { goalAlignmentScore(it.totals, profile.goalType) }
            )
            .toMutableList()

        // Also compose a custom combination from whatever unusual foods the user entered
        val customCombo = buildCustomFridgeMix(pantryItems, normPantry, safeFoods, targets, exclusions)
        if (customCombo != null && readyOrPartial.none { it.matchPercent == 100 && it.matchedNames.size >= customCombo.matchedNames.size }) {
            readyOrPartial.add(customCombo)
        }

        return readyOrPartial
            .sortedWith(
                compareByDescending<FridgeRecipeSuggestion> { it.matchPercent }
                    .thenBy { it.missingNames.size }
                    .thenByDescending { it.matchedNames.size }
            )
            .take(limit)
    }

    private fun evaluateTemplate(
        template: RecipeTemplate,
        normPantry: List<String>,
        safeFoods: List<FoodItem>,
        profile: UserProfile,
        targets: DailyTargets,
        exclusions: List<String>
    ): FridgeRecipeSuggestion? {
        if (FoodExclusionMatcher.isExcluded(template.title, template.description, null, exclusions)) {
            return null
        }
        val excludedIngredient = template.specs.any { spec ->
            FoodExclusionMatcher.isExcluded(spec.labelFr, "", null, exclusions)
        }
        if (excludedIngredient) return null

        val resolvedList = template.specs.map { spec ->
            val inPantry = matchesPantry(spec, normPantry)
            val resolvedFood = findFoodInCatalog(spec, safeFoods)
            val nut = if (resolvedFood != null) {
                NutritionCalculator.computeFoodNutrition(resolvedFood, spec.amountGramsOrMl)
            } else {
                computeFromPer100(spec.fallbackPer100, spec.amountGramsOrMl, spec.isLiquid)
            }
            ResolvedRecipeIngredient(
                labelFr = spec.labelFr,
                amountGramsOrMl = spec.amountGramsOrMl,
                isLiquid = spec.isLiquid,
                inPantry = inPantry,
                resolvedFood = resolvedFood,
                nutrition = nut
            )
        }

        val matched = resolvedList.filter { it.inPantry }.map { it.labelFr }
        if (matched.isEmpty()) return null
        val missing = resolvedList.filter { !it.inPantry }.map { it.labelFr }

        val totals = resolvedList.fold(NutritionTotals()) { acc, ing -> acc + ing.nutrition }
        val pcts = NutritionCalculator.computeDailyPercentages(totals, targets)
        val matchPct = ((matched.size.toDouble() / resolvedList.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        val profileNote = buildProfileNote(totals, pcts, profile)
        return FridgeRecipeSuggestion(
            id = template.id,
            title = template.title,
            description = template.description,
            defaultMealSlot = template.slot,
            prepMinutes = template.prepMinutes,
            steps = template.steps,
            ingredients = resolvedList,
            matchedNames = matched,
            missingNames = missing,
            totals = totals,
            percentages = pcts,
            matchPercent = matchPct,
            profileNote = profileNote
        )
    }

    private fun buildCustomFridgeMix(
        pantryRaw: List<String>,
        normPantry: List<String>,
        safeFoods: List<FoodItem>,
        targets: DailyTargets,
        exclusions: List<String>
    ): FridgeRecipeSuggestion? {
        if (pantryRaw.size < 2) return null
        val chosenFoods = mutableListOf<Pair<String, FoodItem>>()
        for (i in pantryRaw.indices) {
            val raw = pantryRaw[i]
            val norm = normPantry[i]
            if (FoodExclusionMatcher.isExcluded(raw, "", null, exclusions)) continue
            val hit = FoodSearchMatcher.filterAndRank(safeFoods, norm, maxResults = 3).firstOrNull()
            if (hit != null) chosenFoods += raw to hit
            if (chosenFoods.size >= 4) break
        }
        if (chosenFoods.size < 2) return null

        val resolved = chosenFoods.map { (raw, food) ->
            val amt = food.defaultServingAmount.coerceIn(10.0, 250.0)
            ResolvedRecipeIngredient(
                labelFr = raw,
                amountGramsOrMl = amt,
                isLiquid = food.isLiquid,
                inPantry = true,
                resolvedFood = food,
                nutrition = NutritionCalculator.computeFoodNutrition(food, amt)
            )
        }
        val totals = resolved.fold(NutritionTotals()) { acc, ing -> acc + ing.nutrition }
        val pcts = NutritionCalculator.computeDailyPercentages(totals, targets)
        return FridgeRecipeSuggestion(
            id = "custom_pantry_mix",
            title = "Assiette sur-mesure (${chosenFoods.joinToString(" + ") { it.first }})",
            description = "Composition calculée directement à partir de vos aliments disponibles",
            defaultMealSlot = MealSlot.DEJEUNER,
            prepMinutes = 10,
            steps = listOf(
                "Préparez et faites cuire les protéines / œufs avec la matière grasse si présente.",
                "Ajoutez les féculents ou légumes assaisonnés puis servez chaud ou froid."
            ),
            ingredients = resolved,
            matchedNames = resolved.map { it.labelFr },
            missingNames = emptyList(),
            totals = totals,
            percentages = pcts,
            matchPercent = 100,
            profileNote = "100 % issu de votre frigo · ${NumberFormatters.formatPercent(pcts.kcalPct)} kcal du jour"
        )
    }

    private fun matchesPantry(spec: RecipeIngredientSpec, normPantry: List<String>): Boolean {
        val normLabel = FoodSearchMatcher.normalize(spec.labelFr)
        return normPantry.any { pantry ->
            spec.matchKeywords.any { kw ->
                val nkw = FoodSearchMatcher.normalize(kw)
                pantry.contains(nkw) || nkw.contains(pantry) || normLabel.contains(pantry)
            }
        }
    }

    private fun findFoodInCatalog(spec: RecipeIngredientSpec, safeFoods: List<FoodItem>): FoodItem? {
        for (kw in spec.matchKeywords) {
            val found = FoodSearchMatcher.filterAndRank(safeFoods, kw, maxResults = 5).firstOrNull()
            if (found != null) return found
        }
        return null
    }

    private fun computeFromPer100(p: NutritionPer100, amount: Double, isLiquid: Boolean): NutritionTotals {
        val f = amount / 100.0
        return NutritionTotals(
            kcal = p.kcal * f,
            proteinG = p.proteinG * f,
            carbsG = p.carbsG * f,
            sugarsG = p.sugarsG * f,
            fatsG = p.fatsG * f,
            saturatedFatsG = p.saturatedFatsG * f,
            fiberG = p.fiberG * f,
            saltG = p.saltG * f,
            waterMl = if (isLiquid) (amount * 0.85).roundToInt() else 0,
            calciumMg = p.calciumMg * f,
            ironMg = p.ironMg * f,
            vitaminCMg = p.vitaminCMg * f,
            potassiumMg = p.potassiumMg * f
        )
    }

    private fun goalAlignmentScore(totals: NutritionTotals, goalType: NutritionGoalType): Double = when (goalType) {
        NutritionGoalType.SECHE -> (totals.proteinG * 2.0 + totals.fiberG * 1.5) - (totals.kcal / 60.0)
        NutritionGoalType.PRISE_MASSE, NutritionGoalType.PRISE_MASSE_SECHE -> totals.proteinG * 1.5 + totals.kcal / 45.0
        NutritionGoalType.PERFORMANCE -> totals.carbsG + totals.proteinG
        NutritionGoalType.MAINTIEN -> totals.proteinG + totals.fiberG + (totals.vitaminCMg / 15.0)
    }

    private fun buildProfileNote(totals: NutritionTotals, pcts: DailyPercentages, profile: UserProfile): String {
        val goalLabel = when (profile.goalType) {
            NutritionGoalType.SECHE -> if (totals.proteinG >= 22.0 && totals.kcal <= 520.0) "Idéal sèche (protéiné & léger)" else "Équilibré"
            NutritionGoalType.PRISE_MASSE, NutritionGoalType.PRISE_MASSE_SECHE -> if (totals.kcal >= 480.0) "Bon apport prise de masse" else "Collation / complément"
            NutritionGoalType.PERFORMANCE -> if (totals.carbsG >= 35.0) "Bon carburant entraînement" else "Récupération"
            NutritionGoalType.MAINTIEN -> "Adapté à votre maintien"
        }
        return "$goalLabel · ${NumberFormatters.formatPercent(pcts.kcalPct)} kcal · ${NumberFormatters.formatPercent(pcts.proteinPct)} prot."
    }

    private fun ing(kw: List<String>, label: String, amount: Double, liquid: Boolean = false, kcal: Double, p: Double, c: Double, f: Double, fib: Double = 0.0, ca: Double = 0.0, fe: Double = 0.0, vc: Double = 0.0, k: Double = 0.0) =
        RecipeIngredientSpec(
            matchKeywords = kw,
            labelFr = label,
            amountGramsOrMl = amount,
            isLiquid = liquid,
            fallbackPer100 = NutritionPer100(kcal = kcal, proteinG = p, carbsG = c, fatsG = f, fiberG = fib, calciumMg = ca, ironMg = fe, vitaminCMg = vc, potassiumMg = k)
        )

    private val EGG = ing(listOf("oeuf", "oeufs"), "Œufs (2 pièces)", 120.0, kcal = 145.0, p = 12.6, c = 0.7, f = 10.0, ca = 50.0, fe = 1.8, k = 130.0)
    private val EGG3 = ing(listOf("oeuf", "oeufs"), "Œufs (3 pièces)", 180.0, kcal = 145.0, p = 12.6, c = 0.7, f = 10.0, ca = 50.0, fe = 1.8, k = 130.0)
    private val BUTTER = ing(listOf("beurre"), "Beurre (10 g)", 10.0, kcal = 740.0, p = 0.7, c = 0.6, f = 82.0, ca = 15.0)
    private val OLIVE_OIL = ing(listOf("huile olive", "huile d olive", "huile"), "Huile d'olive (10 ml)", 10.0, kcal = 884.0, p = 0.0, c = 0.0, f = 100.0)
    private val MILK = ing(listOf("lait"), "Lait (20 cl)", 200.0, liquid = true, kcal = 47.0, p = 3.3, c = 4.8, f = 1.6, ca = 120.0, k = 150.0)
    private val CHEESE = ing(listOf("emmental", "fromage", "gruyere", "comte", "rape", "mozzarella"), "Emmental râpé (30 g)", 30.0, kcal = 380.0, p = 28.0, c = 0.5, f = 29.0, ca = 970.0)
    private val HAM = ing(listOf("jambon"), "Jambon blanc (80 g)", 80.0, kcal = 115.0, p = 21.0, c = 0.8, f = 3.0, fe = 0.8, k = 280.0)
    private val BREAD = ing(listOf("pain", "pain complet", "pain de mie"), "Pain complet (70 g)", 70.0, kcal = 247.0, p = 9.0, c = 44.0, f = 2.5, fib = 6.5, fe = 2.4, k = 230.0)
    private val OATS = ing(listOf("avoine", "flocons"), "Flocons d'avoine (60 g)", 60.0, kcal = 372.0, p = 13.5, c = 59.0, f = 7.0, fib = 10.0, fe = 4.2, k = 360.0)
    private val SKYR = ing(listOf("skyr", "yaourt", "fromage blanc"), "Skyr / Yaourt nature (150 g)", 150.0, kcal = 62.0, p = 10.5, c = 4.0, f = 0.2, ca = 120.0, k = 140.0)
    private val CHICKEN = ing(listOf("poulet", "blanc de poulet", "dinde"), "Blanc de poulet (150 g)", 150.0, kcal = 121.0, p = 24.0, c = 0.0, f = 2.2, fe = 0.7, k = 310.0)
    private val SALMON = ing(listOf("saumon"), "Pavé de saumon (140 g)", 140.0, kcal = 205.0, p = 20.5, c = 0.0, f = 13.4, fe = 0.5, k = 360.0)
    private val TUNA = ing(listOf("thon"), "Thon naturel (120 g)", 120.0, kcal = 116.0, p = 26.0, c = 0.0, f = 1.0, fe = 1.2, k = 240.0)
    private val STEAK = ing(listOf("steak", "boeuf"), "Steak haché 5% (130 g)", 130.0, kcal = 137.0, p = 21.0, c = 0.0, f = 5.0, fe = 2.6, k = 320.0)
    private val RICE = ing(listOf("riz", "riz basmati"), "Riz basmati cuit (180 g)", 180.0, kcal = 130.0, p = 2.8, c = 28.0, f = 0.3, fib = 0.6, k = 35.0)
    private val PASTA = ing(listOf("pates", "spaghetti", "penne", "coquillettes"), "Pâtes cuites (200 g)", 200.0, kcal = 138.0, p = 5.0, c = 28.0, f = 0.9, fib = 1.8, fe = 0.7, k = 45.0)
    private val POTATO = ing(listOf("pomme de terre", "patate"), "Pommes de terre (200 g)", 200.0, kcal = 77.0, p = 2.0, c = 17.0, f = 0.1, fib = 2.2, vc = 19.0, k = 420.0)
    private val TOMATO = ing(listOf("tomate", "sauce tomate"), "Tomate fraîche (140 g)", 140.0, kcal = 19.0, p = 0.9, c = 3.9, f = 0.2, fib = 1.2, vc = 14.0, k = 237.0)
    private val PEPPER = ing(listOf("poivron"), "Poivron (120 g)", 120.0, kcal = 28.0, p = 1.0, c = 5.5, f = 0.3, fib = 2.1, vc = 128.0, k = 210.0)
    private val SPINACH = ing(listOf("epinards", "epinard"), "Épinards (150 g)", 150.0, kcal = 23.0, p = 2.9, c = 3.6, f = 0.4, fib = 2.4, ca = 120.0, fe = 3.1, vc = 20.0, k = 470.0)
    private val BROCCOLI = ing(listOf("brocoli"), "Brocoli (150 g)", 150.0, kcal = 34.0, p = 2.8, c = 6.6, f = 0.4, fib = 2.6, ca = 47.0, vc = 65.0, k = 316.0)
    private val AVOCADO = ing(listOf("avocat"), "Avocat (85 g)", 85.0, kcal = 160.0, p = 2.0, c = 8.5, f = 14.7, fib = 6.7, vc = 10.0, k = 485.0)
    private val BANANA = ing(listOf("banane"), "Banane (120 g)", 120.0, kcal = 89.0, p = 1.1, c = 22.8, f = 0.3, fib = 2.6, vc = 8.7, k = 358.0)
    private val APPLE = ing(listOf("pomme"), "Pomme (150 g)", 150.0, kcal = 52.0, p = 0.3, c = 13.8, f = 0.2, fib = 2.4, vc = 4.6, k = 107.0)
    private val LENTILS = ing(listOf("lentilles", "lentille"), "Lentilles cuites (180 g)", 180.0, kcal = 116.0, p = 9.0, c = 20.1, f = 0.4, fib = 7.9, fe = 3.3, k = 369.0)
    private val CHOC = ing(listOf("chocolat"), "Chocolat noir 70-85% (20 g)", 20.0, kcal = 580.0, p = 9.0, c = 24.0, f = 46.0, fib = 12.0, fe = 10.0, k = 700.0)
    private val ALMONDS = ing(listOf("amandes", "noix"), "Amandes / Noix (25 g)", 25.0, kcal = 590.0, p = 21.0, c = 10.0, f = 51.0, fib = 12.0, ca = 260.0, fe = 3.7, k = 730.0)

    private val CURATED_RECIPES: List<RecipeTemplate> = listOf(
        RecipeTemplate(
            id = "omelette_beurre_emmental",
            title = "Omelette baveuse au beurre & emmental",
            description = "Classique rapide riche en protéines, calcium et bons lipides",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 8,
            steps = listOf(
                "Battez 3 œufs entiers avec une pincée de sel et poivre.",
                "Faites fondre le beurre à feu doux dans une poêle chaude.",
                "Versez les œufs, ajoutez l'emmental râpé puis pliez l'omelette encore moelleuse."
            ),
            specs = listOf(EGG3, BUTTER, CHEESE)
        ),
        RecipeTemplate(
            id = "oeufs_brouilles_beurre_pain",
            title = "Œufs brouillés crémeux au beurre sur pain toasté",
            description = "Petit-déjeuner ou repas rapide ultra complet",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 7,
            steps = listOf(
                "Faites griller les tranches de pain complet.",
                "Battez les œufs et cuisez-les à feu doux avec le beurre en remuant sans arrêt.",
                "Servez les œufs crémeux sur le pain chaud."
            ),
            specs = listOf(EGG, BUTTER, BREAD)
        ),
        RecipeTemplate(
            id = "oeufs_au_plat_beurre",
            title = "Œufs au plat dorés au beurre & lait",
            description = "Simple, économique et source directe de fer & protéines",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 5,
            steps = listOf(
                "Faites mousser le beurre dans la poêle sans le brûler.",
                "Cassez les œufs doucement, couvrez 2 min pour cuire le blanc et servez avec un verre de lait."
            ),
            specs = listOf(EGG, BUTTER, MILK)
        ),
        RecipeTemplate(
            id = "croque_maison_poele",
            title = "Croque-monsieur maison doré au beurre",
            description = "Croustillant à la poêle avec jambon et fromage fondu",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 10,
            steps = listOf(
                "Montez 2 tranches de pain complet avec le jambon et l'emmental.",
                "Dorez 3 min de chaque côté dans le beurre à feu moyen."
            ),
            specs = listOf(BREAD, HAM, CHEESE, BUTTER)
        ),
        RecipeTemplate(
            id = "crepes_proteinees_avoine",
            title = "Crêpes / Pancakes avoine, œufs, lait & banane",
            description = "Énergie longue durée, potassium et fibres sans sucre ajouté",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 12,
            steps = listOf(
                "Mixez la banane, les œufs, le lait et les flocons d'avoine.",
                "Faites cuire de petits pancakes dans une poêle légèrement beurrée 2 min par face."
            ),
            specs = listOf(OATS, EGG, MILK, BANANA, BUTTER)
        ),
        RecipeTemplate(
            id = "pain_perdu_fit",
            title = "Pain perdu moelleux œufs, lait & beurre",
            description = "Gourmand, riche en calcium et glucides complets",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 10,
            steps = listOf(
                "Fouettez œufs + lait dans une assiette creuse et imbibez le pain.",
                "Saisissez 2-3 min par côté avec une noisette de beurre."
            ),
            specs = listOf(BREAD, EGG, MILK, BUTTER)
        ),
        RecipeTemplate(
            id = "shakshuka_oeufs_tomates",
            title = "Shakshuka œufs, tomates & poivrons",
            description = "Explosive en Vitamine C, fer et fibres pour peu de calories",
            slot = MealSlot.DINER,
            prepMinutes = 15,
            steps = listOf(
                "Faites revenir poivrons et tomates coupés avec l'huile d'olive 8 min.",
                "Creusez 2 puits, cassez les œufs dedans et couvrez 4 min."
            ),
            specs = listOf(EGG, TOMATO, PEPPER, OLIVE_OIL)
        ),
        RecipeTemplate(
            id = "toast_avocat_oeuf",
            title = "Tartines avocat & œufs mollets",
            description = "Bons acides gras mono-insaturés, potassium et protéines",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 10,
            steps = listOf(
                "Écrasez l'avocat sur le pain complet grillé.",
                "Déposez 2 œufs cuits 6 min à l'eau bouillante par-dessus."
            ),
            specs = listOf(BREAD, AVOCADO, EGG)
        ),
        RecipeTemplate(
            id = "bowl_poulet_riz_brocoli",
            title = "Bowl Poulet grillé, Riz basmati & Brocoli",
            description = "Le grand classique musculation équilibré + Vitamine C",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 18,
            steps = listOf(
                "Faites cuire le riz et le brocoli à la vapeur ou à l'eau 6 min.",
                "Saisissez le poulet émincé à l'huile d'olive puis assemblez le bowl."
            ),
            specs = listOf(CHICKEN, RICE, BROCCOLI, OLIVE_OIL)
        ),
        RecipeTemplate(
            id = "pates_poulet_fromage",
            title = "Pâtes au poulet, tomates & emmental fondu",
            description = "Plat rassasiant riche en protéines et calcium",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 15,
            steps = listOf(
                "Cuisez les pâtes al dente.",
                "Poêlez les dés de poulet, ajoutez les tomates en dés puis mélangez pâtes et fromage."
            ),
            specs = listOf(PASTA, CHICKEN, TOMATO, CHEESE)
        ),
        RecipeTemplate(
            id = "saumon_beurre_riz_epinards",
            title = "Saumon poêlé au beurre, Riz & Épinards",
            description = "Riche en Oméga-3, fer, potassium et magnésium",
            slot = MealSlot.DINER,
            prepMinutes = 16,
            steps = listOf(
                "Saisissez le pavé de saumon côté peau avec le beurre 4 min puis retournez.",
                "Faites tomber les épinards dans la poêle et servez avec le riz chaud."
            ),
            specs = listOf(SALMON, RICE, SPINACH, BUTTER)
        ),
        RecipeTemplate(
            id = "pates_thon_tomates",
            title = "Pâtes express thon, tomates & emmental",
            description = "Ultra rapide à faire avec le placard + fort apport protéiné",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 12,
            steps = listOf(
                "Faites cuire les pâtes 8-10 min.",
                "Émiettez le thon avec les tomates et l'huile d'olive, puis ajoutez le fromage."
            ),
            specs = listOf(PASTA, TUNA, TOMATO, CHEESE, OLIVE_OIL)
        ),
        RecipeTemplate(
            id = "salade_thon_oeufs_tomates",
            title = "Assiette fraîcheur thon, œufs durs & tomates",
            description = "Zéro cuisine complexe · parfaite pour sèche ou dîner léger",
            slot = MealSlot.DINER,
            prepMinutes = 12,
            steps = listOf(
                "Faites durcir 2 œufs 10 min à l'eau bouillante.",
                "Disposez avec le thon émietté, les tomates et un filet d'huile d'olive."
            ),
            specs = listOf(TUNA, EGG, TOMATO, OLIVE_OIL)
        ),
        RecipeTemplate(
            id = "steak_pommes_terre_epinards",
            title = "Steak grillé, Pommes de terre & Épinards",
            description = "Top apport en fer héminique, potassium et protéines complètes",
            slot = MealSlot.DEJEUNER,
            prepMinutes = 18,
            steps = listOf(
                "Coupez les pommes de terre en dés et faites-les dorer au beurre ou à l'huile.",
                "Saisissez le steak à feu vif et faites tomber les épinards à côté."
            ),
            specs = listOf(STEAK, POTATO, SPINACH, BUTTER)
        ),
        RecipeTemplate(
            id = "dahl_lentilles_epinards_tomate",
            title = "Dahl végétal lentilles, tomates & épinards",
            description = "Très riche en fibres, fer végétal, potassium et vitamine C",
            slot = MealSlot.DINER,
            prepMinutes = 20,
            steps = listOf(
                "Faites mijoter les lentilles avec les tomates concassées et un filet d'huile d'olive.",
                "Ajoutez les épinards 3 min en fin de cuisson."
            ),
            specs = listOf(LENTILS, TOMATO, SPINACH, OLIVE_OIL)
        ),
        RecipeTemplate(
            id = "riz_saute_oeufs_jambon",
            title = "Riz sauté minute aux œufs, jambon & poivrons",
            description = "Anti-gaspi parfait avec un reste de riz et des œufs",
            slot = MealSlot.DINER,
            prepMinutes = 12,
            steps = listOf(
                "Faites revenir les poivrons en dés et le jambon dans le beurre/huile.",
                "Ajoutez le riz puis cassez les œufs directement dans la poêle en remuant."
            ),
            specs = listOf(RICE, EGG, HAM, PEPPER, BUTTER)
        ),
        RecipeTemplate(
            id = "porridge_avoine_lait_banane",
            title = "Porridge chaud avoine, lait, banane & chocolat noir",
            description = "Petit-déjeuner sportif complet en fer, magnésium et potassium",
            slot = MealSlot.PETIT_DEJEUNER,
            prepMinutes = 7,
            steps = listOf(
                "Faites chauffer le lait avec les flocons d'avoine 4 min jusqu'à texture crémeuse.",
                "Ajoutez la banane en rondelles et les carrés de chocolat noir."
            ),
            specs = listOf(OATS, MILK, BANANA, CHOC)
        ),
        RecipeTemplate(
            id = "bowl_skyr_banane_amandes",
            title = "Bowl Skyr protéiné, banane, pomme & amandes",
            description = "Collation ou petit-déj express sans cuisson, riche calcium & protéines",
            slot = MealSlot.COLLATION,
            prepMinutes = 4,
            steps = listOf(
                "Versez le skyr ou yaourt dans un bol.",
                "Coupez banane et pomme par-dessus puis parsemez d'amandes."
            ),
            specs = listOf(SKYR, BANANA, APPLE, ALMONDS)
        ),
        RecipeTemplate(
            id = "omelette_epinards_saumon",
            title = "Omelette au saumon & épinards au beurre",
            description = "Plein d'oméga-3, protéines complètes, fer et potassium",
            slot = MealSlot.DINER,
            prepMinutes = 10,
            steps = listOf(
                "Faites tomber les épinards dans le beurre puis ajoutez le saumon émietté.",
                "Versez les œufs battus et cuisez 3 min à feu moyen."
            ),
            specs = listOf(EGG3, SALMON, SPINACH, BUTTER)
        ),
        RecipeTemplate(
            id = "pommes_terre_oeuf_fromage",
            title = "Poêlée pommes de terre dorées, œuf au plat & emmental",
            description = "Réconfortant avec peu d'ingrédients de base",
            slot = MealSlot.DINER,
            prepMinutes = 18,
            steps = listOf(
                "Faites sauter les dés de pommes de terre dans le beurre 12 min.",
                "Ajoutez le fromage râpé et déposez les œufs au plat par-dessus."
            ),
            specs = listOf(POTATO, EGG, BUTTER, CHEESE)
        )
    )
}

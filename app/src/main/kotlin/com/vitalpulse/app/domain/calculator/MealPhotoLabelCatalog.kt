package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.NutritionPer100

internal data class FoodMappingRule(
    val labelFr: String,
    val searchQuery: String,
    val preferredCategory: FoodCategory? = null,
    val defaultGramsOrMl: Double = 120.0,
    val fallbackPer100: NutritionPer100? = null,
    val isLiquid: Boolean = false
)

internal object MealPhotoLabelCatalog {

    val ignoredBackgroundLabels = setOf(
        "tableware", "dishware", "plate", "platter", "bowl", "fork", "knife",
        "spoon", "cutlery", "chopsticks", "napkin", "tablecloth", "table",
        "furniture", "wood", "countertop", "kitchen", "restaurant", "hand",
        "finger", "person", "indoor", "room", "glassware", "cup", "mug",
        "bottle", "plastic", "ceramic", "metal", "servings", "garnish",
        "serving tray", "tray", "linens", "paper", "dining room", "kitchenware"
    )

    val broadContainerLabels = setOf(
        "food", "dish", "cuisine", "meal", "ingredient", "recipe", "produce",
        "natural foods", "whole food", "staple food", "fast food", "comfort food",
        "junk food", "side dish", "main course", "lunch", "dinner", "breakfast",
        "brunch", "snack", "supper", "vegetable", "fruit", "meat", "dairy",
        "baked goods", "plant", "drink", "beverage", "finger food", "delicacy",
        "american food", "french cuisine", "italian food", "asian food", "mediterranean food"
    )

    val labelDictionary: Map<String, FoodMappingRule> = buildMap {
        putProteins()
        putCarbsAndPreparedDishes()
        putVegetablesAndFruits()
        putDairyDessertsFatsAndDrinks()
    }

    private fun MutableMap<String, FoodMappingRule>.putProteins() {
        put(
            "chicken",
            FoodMappingRule(
                "Poulet",
                "blanc de poulet|poulet",
                FoodCategory.VIANDE_POISSON,
                150.0,
                NutritionPer100(kcal = 148.0, proteinG = 27.0, fatsG = 4.2, saturatedFatsG = 1.2, ironMg = 0.9, potassiumMg = 320.0, calciumMg = 12.0)
            )
        )
        put(
            "fried chicken",
            FoodMappingRule(
                "Poulet frit / pané",
                "poulet pane|nuggets|tenders|poulet",
                FoodCategory.VIANDE_POISSON,
                160.0,
                NutritionPer100(kcal = 248.0, proteinG = 18.5, carbsG = 14.0, fatsG = 13.0, saturatedFatsG = 3.2, saltG = 1.1, potassiumMg = 250.0, ironMg = 1.1)
            )
        )
        put("roast chicken", FoodMappingRule("Poulet rôti", "poulet roti|poulet", FoodCategory.VIANDE_POISSON, 160.0))
        put("chicken breast", FoodMappingRule("Blanc de poulet", "blanc de poulet|poulet", FoodCategory.VIANDE_POISSON, 150.0))
        put("poultry", FoodMappingRule("Volaille", "poulet|dinde", FoodCategory.VIANDE_POISSON, 150.0))
        put("turkey", FoodMappingRule("Dinde", "escalope de dinde|dinde", FoodCategory.VIANDE_POISSON, 150.0))
        put("duck", FoodMappingRule("Canard / Magret", "magret de canard|canard", FoodCategory.VIANDE_POISSON, 140.0, NutritionPer100(kcal = 205.0, proteinG = 23.0, fatsG = 12.0, saturatedFatsG = 4.2, ironMg = 2.6, potassiumMg = 270.0)))
        put("steak", FoodMappingRule("Steak / Bœuf", "steak hache|bavette|boeuf", FoodCategory.VIANDE_POISSON, 150.0))
        put("steak tartare", FoodMappingRule("Steak tartare", "steak tartare|boeuf hache", FoodCategory.VIANDE_POISSON, 160.0, NutritionPer100(kcal = 165.0, proteinG = 21.0, fatsG = 8.5, saturatedFatsG = 3.2, ironMg = 2.8, potassiumMg = 330.0)))
        put("beef", FoodMappingRule("Bœuf", "steak|boeuf", FoodCategory.VIANDE_POISSON, 150.0))
        put("roast beef", FoodMappingRule("Rôti de bœuf", "roti de boeuf|boeuf", FoodCategory.VIANDE_POISSON, 140.0))
        put("lamb", FoodMappingRule("Agneau", "agneau|gigot", FoodCategory.VIANDE_POISSON, 140.0))
        put("veal", FoodMappingRule("Veau", "escalope de veau|veau", FoodCategory.VIANDE_POISSON, 140.0))
        put("pork", FoodMappingRule("Porc", "porc|filet mignon|jambon", FoodCategory.VIANDE_POISSON, 140.0))
        put("ham", FoodMappingRule("Jambon", "jambon blanc|jambon", FoodCategory.VIANDE_POISSON, 80.0))
        put("bacon", FoodMappingRule("Lardons / Bacon", "lardons|bacon", FoodCategory.VIANDE_POISSON, 50.0))
        put("sausage", FoodMappingRule("Saucisse", "saucisse|knacki|chipolata|merguez", FoodCategory.VIANDE_POISSON, 100.0))
        put("fish", FoodMappingRule("Poisson", "cabillaud|saumon|colin|poisson", FoodCategory.VIANDE_POISSON, 140.0))
        put("salmon", FoodMappingRule("Saumon", "saumon", FoodCategory.VIANDE_POISSON, 140.0, NutritionPer100(kcal = 206.0, proteinG = 20.4, fatsG = 13.4, saturatedFatsG = 2.8, potassiumMg = 390.0, calciumMg = 15.0, ironMg = 0.5)))
        put("tuna", FoodMappingRule("Thon", "thon", FoodCategory.VIANDE_POISSON, 120.0))
        put("cod", FoodMappingRule("Cabillaud", "cabillaud|poisson", FoodCategory.VIANDE_POISSON, 150.0))
        put("shrimp", FoodMappingRule("Crevettes", "crevettes", FoodCategory.VIANDE_POISSON, 110.0))
        put("seafood", FoodMappingRule("Fruits de mer", "crevettes|saumon|cabillaud|moules", FoodCategory.VIANDE_POISSON, 140.0))
        put("egg", FoodMappingRule("Œuf", "oeuf entier|oeuf", FoodCategory.VIANDE_POISSON, 120.0))
        put("fried egg", FoodMappingRule("Œuf au plat", "oeuf au plat|oeuf", FoodCategory.VIANDE_POISSON, 110.0))
        put("scrambled eggs", FoodMappingRule("Œufs brouillés", "oeufs brouilles|oeuf", FoodCategory.VIANDE_POISSON, 140.0))
        put("omelette", FoodMappingRule("Omelette", "omelette|oeuf", FoodCategory.VIANDE_POISSON, 160.0))
        put("tofu", FoodMappingRule("Tofu", "tofu", FoodCategory.VIANDE_POISSON, 140.0, NutritionPer100(kcal = 132.0, proteinG = 14.0, carbsG = 2.0, fatsG = 7.5, calciumMg = 240.0, ironMg = 2.5, potassiumMg = 180.0)))
    }

    private fun MutableMap<String, FoodMappingRule>.putCarbsAndPreparedDishes() {
        put("rice", FoodMappingRule("Riz", "riz basmati|riz complet|riz", FoodCategory.FECULENT, 180.0))
        put("fried rice", FoodMappingRule("Riz sauté / cantonais", "riz cantonais|riz", FoodCategory.PLAT_PREPARE, 220.0, NutritionPer100(kcal = 168.0, proteinG = 5.6, carbsG = 24.0, fatsG = 5.4, fiberG = 1.4, saltG = 0.85, ironMg = 0.9, potassiumMg = 145.0)))
        put("risotto", FoodMappingRule("Risotto", "risotto|riz", FoodCategory.PLAT_PREPARE, 240.0, NutritionPer100(kcal = 158.0, proteinG = 4.5, carbsG = 21.0, fatsG = 5.8, saturatedFatsG = 2.5, calciumMg = 68.0, potassiumMg = 150.0, ironMg = 0.7)))
        put("paella", FoodMappingRule("Paella", "paella|riz", FoodCategory.PLAT_PREPARE, 280.0, NutritionPer100(kcal = 148.0, proteinG = 8.4, carbsG = 17.5, fatsG = 4.6, fiberG = 1.6, saltG = 0.9, ironMg = 1.3, potassiumMg = 210.0, vitaminCMg = 11.0)))
        put("pasta", FoodMappingRule("Pâtes", "spaghetti|penne|coquillettes|pates", FoodCategory.FECULENT, 190.0))
        put("spaghetti", FoodMappingRule("Spaghettis", "spaghetti|pates", FoodCategory.FECULENT, 190.0))
        put("spaghetti bolognese", FoodMappingRule("Spaghettis bolognaise", "bolognaise|spaghetti|pates", FoodCategory.PLAT_PREPARE, 280.0, NutritionPer100(kcal = 142.0, proteinG = 8.2, carbsG = 16.0, sugarsG = 2.4, fatsG = 4.6, fiberG = 1.6, potassiumMg = 240.0, ironMg = 1.2, vitaminCMg = 5.0)))
        put("carbonara", FoodMappingRule("Pâtes carbonara", "carbonara|pates", FoodCategory.PLAT_PREPARE, 260.0, NutritionPer100(kcal = 215.0, proteinG = 8.8, carbsG = 21.5, fatsG = 10.2, saturatedFatsG = 4.6, calciumMg = 82.0, potassiumMg = 155.0)))
        put("macaroni and cheese", FoodMappingRule("Mac & Cheese / Gratin pâtes", "gratin pates|coquillettes|pates", FoodCategory.PLAT_PREPARE, 240.0))
        put("noodle", FoodMappingRule("Nouilles", "nouilles|pates", FoodCategory.FECULENT, 200.0))
        put("ramen", FoodMappingRule("Ramen", "ramen|nouilles", FoodCategory.PLAT_PREPARE, 400.0, NutritionPer100(kcal = 112.0, proteinG = 5.4, carbsG = 13.5, fatsG = 3.8, saltG = 1.15, potassiumMg = 130.0, ironMg = 1.0)))
        put("pho", FoodMappingRule("Phở (Soupe vietnamienne)", "pho|nouilles|soupe", FoodCategory.PLAT_PREPARE, 420.0, NutritionPer100(kcal = 82.0, proteinG = 5.2, carbsG = 10.2, fatsG = 2.1, saltG = 0.9, ironMg = 1.1, potassiumMg = 160.0)))
        put("pad thai", FoodMappingRule("Pad Thaï", "pad thai|nouilles", FoodCategory.PLAT_PREPARE, 280.0, NutritionPer100(kcal = 178.0, proteinG = 7.4, carbsG = 22.0, sugarsG = 4.5, fatsG = 6.5, fiberG = 1.7, ironMg = 1.3, potassiumMg = 200.0)))
        put("lasagna", FoodMappingRule("Lasagnes", "lasagnes", FoodCategory.PLAT_PREPARE, 300.0))
        put("ravioli", FoodMappingRule("Raviolis", "raviolis|pates", FoodCategory.PLAT_PREPARE, 250.0))
        put("gnocchi", FoodMappingRule("Gnocchis", "gnocchi", FoodCategory.FECULENT, 200.0))
        put("couscous", FoodMappingRule("Couscous", "couscous|semoule", FoodCategory.PLAT_PREPARE, 320.0, NutritionPer100(kcal = 138.0, proteinG = 6.8, carbsG = 17.5, fatsG = 4.2, fiberG = 2.4, ironMg = 1.1, potassiumMg = 225.0, vitaminCMg = 6.0)))
        put("quinoa", FoodMappingRule("Quinoa", "quinoa", FoodCategory.FECULENT, 180.0, NutritionPer100(kcal = 120.0, proteinG = 4.4, carbsG = 21.3, fatsG = 1.9, fiberG = 2.8, ironMg = 1.5, potassiumMg = 172.0)))
        put("potato", FoodMappingRule("Pommes de terre", "pommes de terre", FoodCategory.FECULENT, 180.0))
        put("sweet potato", FoodMappingRule("Patate douce", "patate douce", FoodCategory.FECULENT, 180.0))
        put("french fries", FoodMappingRule("Frites", "frites", FoodCategory.FECULENT, 150.0))
        put("fries", FoodMappingRule("Frites", "frites", FoodCategory.FECULENT, 150.0))
        put("home fries", FoodMappingRule("Pommes de terre sautées", "pommes de terre", FoodCategory.FECULENT, 170.0))
        put("mashed potato", FoodMappingRule("Purée", "puree|pommes de terre", FoodCategory.FECULENT, 190.0))
        put("potato salad", FoodMappingRule("Salade de pommes de terre", "pommes de terre|salade", FoodCategory.PLAT_PREPARE, 200.0))
        put("bread", FoodMappingRule("Pain", "baguette|pain complet|pain", FoodCategory.FECULENT, 60.0))
        put("baguette", FoodMappingRule("Baguette", "baguette|pain", FoodCategory.FECULENT, 70.0))
        put("toast", FoodMappingRule("Pain grillé / de mie", "pain de mie|pain", FoodCategory.FECULENT, 60.0))
        put("croissant", FoodMappingRule("Croissant", "croissant", FoodCategory.PLAT_PREPARE, 60.0))
        put("sandwich", FoodMappingRule("Sandwich", "sandwich|croque", FoodCategory.PLAT_PREPARE, 190.0))
        put("club sandwich", FoodMappingRule("Club sandwich", "sandwich|club", FoodCategory.PLAT_PREPARE, 230.0))
        put("hamburger", FoodMappingRule("Burger", "burger", FoodCategory.PLAT_PREPARE, 220.0))
        put("cheeseburger", FoodMappingRule("Cheeseburger", "cheeseburger|burger", FoodCategory.PLAT_PREPARE, 220.0))
        put("burger", FoodMappingRule("Burger", "burger", FoodCategory.PLAT_PREPARE, 220.0))
        put("hot dog", FoodMappingRule("Hot-dog", "hot dog|saucisse|sandwich", FoodCategory.PLAT_PREPARE, 160.0))
        put("pizza", FoodMappingRule("Pizza", "pizza", FoodCategory.PLAT_PREPARE, 260.0))
        put("quiche", FoodMappingRule("Quiche", "quiche", FoodCategory.PLAT_PREPARE, 180.0))
        put("sushi", FoodMappingRule("Sushi / Maki", "sushi|maki|saumon", FoodCategory.PLAT_PREPARE, 190.0))
        put("poke bowl", FoodMappingRule("Poke bowl", "poke|saumon|avocat|riz", FoodCategory.PLAT_PREPARE, 320.0, NutritionPer100(kcal = 148.0, proteinG = 9.2, carbsG = 15.8, fatsG = 5.1, fiberG = 2.0, potassiumMg = 290.0, vitaminCMg = 8.0, ironMg = 0.8)))
        put("taco", FoodMappingRule("Tacos / Wrap", "tacos|wrap", FoodCategory.PLAT_PREPARE, 220.0))
        put("burrito", FoodMappingRule("Wrap / Burrito", "wrap|tacos", FoodCategory.PLAT_PREPARE, 240.0))
        put("falafel", FoodMappingRule("Falafels", "falafel|pois chiches", FoodCategory.PLAT_PREPARE, 130.0, NutritionPer100(kcal = 285.0, proteinG = 12.2, carbsG = 26.0, fatsG = 14.5, fiberG = 5.5, ironMg = 3.2, calciumMg = 54.0, potassiumMg = 480.0)))
        put("hummus", FoodMappingRule("Houmous", "houmous|pois chiches", FoodCategory.PLAT_PREPARE, 60.0, NutritionPer100(kcal = 252.0, proteinG = 7.9, carbsG = 14.3, fatsG = 17.5, fiberG = 5.8, ironMg = 2.4, calciumMg = 42.0, potassiumMg = 230.0)))
        put("kebab", FoodMappingRule("Kebab / Grec", "kebab|sandwich", FoodCategory.PLAT_PREPARE, 320.0, NutritionPer100(kcal = 215.0, proteinG = 12.8, carbsG = 21.0, fatsG = 8.8, saltG = 1.4, potassiumMg = 240.0, ironMg = 1.5)))
        put("soup", FoodMappingRule("Soupe / Velouté", "soupe|veloute", FoodCategory.PLAT_PREPARE, 260.0))
        put("stew", FoodMappingRule("Plat mijoté", "bourguignon|blanquette|mijote", FoodCategory.PLAT_PREPARE, 260.0))
        put("curry", FoodMappingRule("Curry", "curry", FoodCategory.PLAT_PREPARE, 280.0))
        put("chili con carne", FoodMappingRule("Chili con carne", "chili|haricots rouges|boeuf", FoodCategory.PLAT_PREPARE, 280.0))
        put("oatmeal", FoodMappingRule("Flocons d'avoine", "flocons avoine|avoine", FoodCategory.FECULENT, 60.0))
        put("cereal", FoodMappingRule("Céréales / Muesli", "muesli|flocons avoine|cereales", FoodCategory.FECULENT, 60.0))
        put("rice dish", FoodMappingRule("Riz cuisiné", "riz cantonais|paella|risotto|riz", FoodCategory.PLAT_PREPARE, 220.0))
    }

    private fun MutableMap<String, FoodMappingRule>.putVegetablesAndFruits() {
        put("salad", FoodMappingRule("Salade composée", "salade|laitue|mache", FoodCategory.FRUIT_LEGUME, 140.0))
        put("caesar salad", FoodMappingRule("Salade César", "salade cesar|salade|poulet", FoodCategory.PLAT_PREPARE, 240.0, NutritionPer100(kcal = 148.0, proteinG = 10.5, carbsG = 6.2, fatsG = 9.0, fiberG = 1.8, calciumMg = 74.0, potassiumMg = 230.0, vitaminCMg = 7.0)))
        put("greek salad", FoodMappingRule("Salade grecque", "salade grecque|feta|tomate|concombre", FoodCategory.FRUIT_LEGUME, 220.0, NutritionPer100(kcal = 92.0, proteinG = 3.8, carbsG = 4.2, fatsG = 6.8, fiberG = 1.7, calciumMg = 95.0, vitaminCMg = 15.0, potassiumMg = 215.0)))
        put("lettuce", FoodMappingRule("Salade verte", "salade|laitue", FoodCategory.FRUIT_LEGUME, 80.0))
        put("leaf vegetable", FoodMappingRule("Légumes verts", "haricots verts|epinards|salade|brocoli", FoodCategory.FRUIT_LEGUME, 130.0))
        put("spinach", FoodMappingRule("Épinards", "epinards", FoodCategory.FRUIT_LEGUME, 130.0))
        put("broccoli", FoodMappingRule("Brocoli", "brocoli", FoodCategory.FRUIT_LEGUME, 150.0))
        put("cauliflower", FoodMappingRule("Chou-fleur", "chou-fleur|chou", FoodCategory.FRUIT_LEGUME, 140.0))
        put("green beans", FoodMappingRule("Haricots verts", "haricots verts", FoodCategory.FRUIT_LEGUME, 150.0))
        put("carrot", FoodMappingRule("Carottes", "carotte", FoodCategory.FRUIT_LEGUME, 120.0))
        put("tomato", FoodMappingRule("Tomates", "tomate", FoodCategory.FRUIT_LEGUME, 130.0))
        put("cucumber", FoodMappingRule("Concombre", "concombre", FoodCategory.FRUIT_LEGUME, 100.0))
        put("bell pepper", FoodMappingRule("Poivron", "poivron", FoodCategory.FRUIT_LEGUME, 100.0))
        put("pepper", FoodMappingRule("Poivron", "poivron", FoodCategory.FRUIT_LEGUME, 100.0))
        put("avocado", FoodMappingRule("Avocat", "avocat", FoodCategory.FRUIT_LEGUME, 100.0))
        put("mushroom", FoodMappingRule("Champignons", "champignons", FoodCategory.FRUIT_LEGUME, 100.0))
        put("zucchini", FoodMappingRule("Courgettes", "courgette", FoodCategory.FRUIT_LEGUME, 150.0))
        put("eggplant", FoodMappingRule("Aubergine", "aubergine", FoodCategory.FRUIT_LEGUME, 150.0))
        put("ratatouille", FoodMappingRule("Ratatouille", "ratatouille|courgette|aubergine", FoodCategory.FRUIT_LEGUME, 200.0, NutritionPer100(kcal = 58.0, proteinG = 1.4, carbsG = 5.4, fatsG = 3.2, fiberG = 2.4, vitaminCMg = 19.0, potassiumMg = 245.0, ironMg = 0.6)))
        put("asparagus", FoodMappingRule("Asperges", "asperges", FoodCategory.FRUIT_LEGUME, 120.0))
        put("corn", FoodMappingRule("Maïs", "mais", FoodCategory.FRUIT_LEGUME, 100.0))
        put("peas", FoodMappingRule("Petits pois", "petits pois", FoodCategory.FRUIT_LEGUME, 120.0))
        put("lentils", FoodMappingRule("Lentilles", "lentilles", FoodCategory.FECULENT, 180.0))
        put("chickpeas", FoodMappingRule("Pois chiches", "pois chiches", FoodCategory.FECULENT, 160.0))
        put("onion", FoodMappingRule("Oignon", "oignon", FoodCategory.FRUIT_LEGUME, 40.0))
        put("apple", FoodMappingRule("Pomme", "pomme", FoodCategory.FRUIT_LEGUME, 150.0))
        put("banana", FoodMappingRule("Banane", "banane", FoodCategory.FRUIT_LEGUME, 120.0))
        put("orange", FoodMappingRule("Orange", "orange", FoodCategory.FRUIT_LEGUME, 150.0))
        put("strawberry", FoodMappingRule("Fraises", "fraises", FoodCategory.FRUIT_LEGUME, 120.0))
        put("blueberry", FoodMappingRule("Myrtilles", "myrtilles", FoodCategory.FRUIT_LEGUME, 90.0))
        put("berry", FoodMappingRule("Fruits rouges", "myrtilles|framboises|fraises", FoodCategory.FRUIT_LEGUME, 100.0))
        put("grape", FoodMappingRule("Raisin", "raisin", FoodCategory.FRUIT_LEGUME, 120.0))
        put("pear", FoodMappingRule("Poire", "poire", FoodCategory.FRUIT_LEGUME, 150.0))
        put("peach", FoodMappingRule("Pêche", "peche", FoodCategory.FRUIT_LEGUME, 140.0))
        put("kiwi", FoodMappingRule("Kiwi", "kiwi", FoodCategory.FRUIT_LEGUME, 100.0))
        put("melon", FoodMappingRule("Melon", "melon", FoodCategory.FRUIT_LEGUME, 180.0))
        put("watermelon", FoodMappingRule("Pastèque", "pasteque", FoodCategory.FRUIT_LEGUME, 200.0))
        put("pineapple", FoodMappingRule("Ananas", "ananas", FoodCategory.FRUIT_LEGUME, 150.0))
        put("mango", FoodMappingRule("Mangue", "mangue", FoodCategory.FRUIT_LEGUME, 150.0))
        put("fruit salad", FoodMappingRule("Salade de fruits", "salade de fruits|pomme|fraise", FoodCategory.FRUIT_LEGUME, 160.0))
    }

    private fun MutableMap<String, FoodMappingRule>.putDairyDessertsFatsAndDrinks() {
        put("cheese", FoodMappingRule("Fromage", "emmental|comte|mozzarella|fromage", FoodCategory.LAITIER, 35.0))
        put("mozzarella", FoodMappingRule("Mozzarella", "mozzarella|fromage", FoodCategory.LAITIER, 60.0))
        put("parmesan", FoodMappingRule("Parmesan", "parmesan|fromage", FoodCategory.LAITIER, 20.0))
        put("feta", FoodMappingRule("Feta", "feta|fromage", FoodCategory.LAITIER, 45.0))
        put("yogurt", FoodMappingRule("Yaourt / Skyr", "yaourt|skyr|fromage blanc", FoodCategory.LAITIER, 125.0))
        put("ice cream", FoodMappingRule("Glace", "glace|sorbet", FoodCategory.PLAT_PREPARE, 100.0))
        put("milk", FoodMappingRule("Lait", "lait", FoodCategory.BOISSON, 250.0, isLiquid = true))
        put("coffee", FoodMappingRule("Café", "cafe", FoodCategory.BOISSON, 150.0, isLiquid = true))
        put("espresso", FoodMappingRule("Expresso", "cafe", FoodCategory.BOISSON, 50.0, isLiquid = true))
        put("cappuccino", FoodMappingRule("Cappuccino", "cappuccino|cafe|lait", FoodCategory.BOISSON, 200.0, NutritionPer100(kcal = 42.0, proteinG = 2.2, carbsG = 3.6, sugarsG = 3.5, fatsG = 2.0, calciumMg = 80.0, potassiumMg = 110.0), isLiquid = true))
        put("tea", FoodMappingRule("Thé / Infusion", "the", FoodCategory.BOISSON, 250.0, isLiquid = true))
        put("juice", FoodMappingRule("Jus de fruit", "jus", FoodCategory.BOISSON, 200.0, isLiquid = true))
        put("orange juice", FoodMappingRule("Jus d'orange", "jus d'orange|jus", FoodCategory.BOISSON, 200.0, isLiquid = true))
        put("smoothie", FoodMappingRule("Smoothie", "smoothie|jus", FoodCategory.BOISSON, 250.0, NutritionPer100(kcal = 58.0, proteinG = 0.9, carbsG = 12.8, sugarsG = 10.5, fiberG = 1.4, vitaminCMg = 24.0, potassiumMg = 195.0), isLiquid = true))
        put("soft drink", FoodMappingRule("Soda", "coca|orangina|fanta|sprite|pepsi|soda", FoodCategory.BOISSON, 330.0, isLiquid = true))
        put("soda", FoodMappingRule("Soda", "coca|orangina|soda|pepsi", FoodCategory.BOISSON, 330.0, isLiquid = true))
        put("cola", FoodMappingRule("Cola", "coca|cola|pepsi", FoodCategory.BOISSON, 330.0, isLiquid = true))
        put("water", FoodMappingRule("Eau", "cristaline|evian|volvic|eau", FoodCategory.BOISSON, 250.0, isLiquid = true))
        put("pancake", FoodMappingRule("Pancake / Crêpe", "pancake|crepe", FoodCategory.PLAT_PREPARE, 100.0))
        put("waffle", FoodMappingRule("Gaufre", "gaufre", FoodCategory.PLAT_PREPARE, 80.0))
        put("cake", FoodMappingRule("Gâteau", "gateau|fondant|madeleine", FoodCategory.PLAT_PREPARE, 85.0))
        put("apple pie", FoodMappingRule("Tarte aux pommes", "tarte pommes|compote", FoodCategory.PLAT_PREPARE, 120.0))
        put("tiramisu", FoodMappingRule("Tiramisu", "tiramisu", FoodCategory.PLAT_PREPARE, 110.0, NutritionPer100(kcal = 278.0, proteinG = 5.4, carbsG = 24.5, sugarsG = 17.0, fatsG = 17.5, saturatedFatsG = 10.2, calciumMg = 78.0, potassiumMg = 135.0)))
        put("cheesecake", FoodMappingRule("Cheesecake", "cheesecake|gateau", FoodCategory.PLAT_PREPARE, 110.0))
        put("brownie", FoodMappingRule("Brownie", "brownie|chocolat|fondant", FoodCategory.PLAT_PREPARE, 70.0))
        put("pastry", FoodMappingRule("Viennoiserie / Pâtisserie", "pain au chocolat|croissant|brioche", FoodCategory.PLAT_PREPARE, 75.0))
        put("cookie", FoodMappingRule("Biscuit / Cookie", "cookie|biscuit", FoodCategory.PLAT_PREPARE, 40.0))
        put("chocolate", FoodMappingRule("Chocolat", "chocolat", FoodCategory.PLAT_PREPARE, 30.0))
        put("olive oil", FoodMappingRule("Huile d'olive (cuisson/assaisonnement)", "huile d'olive|huile", FoodCategory.LIPIDE_OLEAGINEUX, 10.0))
        put("butter", FoodMappingRule("Beurre", "beurre", FoodCategory.LIPIDE_OLEAGINEUX, 12.0))
        put("nut", FoodMappingRule("Noix / Amandes", "amandes|noix", FoodCategory.LIPIDE_OLEAGINEUX, 30.0))
        put("almond", FoodMappingRule("Amandes", "amandes", FoodCategory.LIPIDE_OLEAGINEUX, 30.0))
        put("sauce", FoodMappingRule("Sauce", "sauce|ketchup|mayonnaise", null, 25.0))
        put("mayonnaise", FoodMappingRule("Mayonnaise", "mayonnaise", FoodCategory.LIPIDE_OLEAGINEUX, 20.0))
        put("ketchup", FoodMappingRule("Ketchup", "ketchup", FoodCategory.PLAT_PREPARE, 25.0))
        put("guacamole", FoodMappingRule("Guacamole", "guacamole|avocat", FoodCategory.FRUIT_LEGUME, 50.0))
        put("pesto", FoodMappingRule("Sauce pesto", "pesto|sauce", FoodCategory.LIPIDE_OLEAGINEUX, 30.0, NutritionPer100(kcal = 410.0, proteinG = 5.2, carbsG = 4.5, fatsG = 40.5, saturatedFatsG = 7.4, calciumMg = 160.0, potassiumMg = 190.0, ironMg = 1.6)))
    }
}

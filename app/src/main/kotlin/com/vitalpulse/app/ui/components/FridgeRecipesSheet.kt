package com.vitalpulse.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.FridgeRecipeEngine
import com.vitalpulse.app.domain.calculator.FridgeRecipeSuggestion
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FridgePantryItem
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import kotlin.math.roundToInt

private enum class FridgeFilter(val labelFr: String) {
    ALL("Toutes"),
    READY_100("100 % prêt"),
    HIGH_PROTEIN("Protéinées"),
    QUICK("Rapides ≤ 10m")
}

private data class QuantityEditTarget(
    val label: String,
    val initialAmount: Double,
    val unitLabel: String,
    val onConfirm: (Double) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FridgeRecipesBottomSheet(
    pantryItems: List<FridgePantryItem>,
    recipes: List<FridgeRecipeSuggestion>,
    allFoods: List<FoodItem>,
    targets: DailyTargets,
    onDismiss: () -> Unit,
    onAddPantryItem: (String, Double?, Boolean) -> Unit,
    onUpdatePantryAmount: (String, Double) -> Unit,
    onRemovePantryItem: (String) -> Unit,
    onClearPantry: () -> Unit,
    onLogRecipe: (FridgeRecipeSuggestion, MealSlot, Double, Map<Int, Double>) -> Unit,
    onAddMissingToShopping: (List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var input by remember { mutableStateOf("") }
    var expandedRecipeId by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(FridgeFilter.ALL) }
    var editTarget by remember { mutableStateOf<QuantityEditTarget?>(null) }

    // Ranked search off-main-thread across ALL 15,000+ foods whenever user types 2+ chars
    var catalogMatches by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    LaunchedEffect(input, allFoods, pantryItems) {
        val normInput = FoodSearchMatcher.normalize(input)
        catalogMatches = if (normInput.length < 2) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                FoodSearchMatcher.filterAndRank(
                    foods = allFoods,
                    query = input,
                    maxResults = 25
                ).filter { food ->
                    pantryItems.none { it.name.equals(food.name, ignoreCase = true) }
                }
            }
        }
    }

    val filteredRecipes = remember(recipes, activeFilter) {
        when (activeFilter) {
            FridgeFilter.ALL -> recipes
            FridgeFilter.READY_100 -> recipes.filter { it.matchPercent == 100 }
            FridgeFilter.HIGH_PROTEIN -> recipes.filter { it.totals.proteinG >= 24.0 }
            FridgeFilter.QUICK -> recipes.filter { it.prepMinutes <= 10 }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Kitchen, contentDescription = null, tint = PulseOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Frigo & Recettes", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${allFoods.size} produits disponibles · quantités modifiables en g/ml",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (pantryItems.isNotEmpty()) {
                        TextButton(onClick = onClearPantry) { Text("Vider") }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Chercher aliment (ex : mayonnaise allégée, compote, poulet)") },
                    singleLine = true,
                    trailingIcon = {
                        if (input.isNotEmpty()) {
                            IconButton(onClick = { input = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (input.isNotBlank()) {
                                val topHit = catalogMatches.firstOrNull()
                                if (topHit != null) {
                                    onAddPantryItem(
                                        topHit.name,
                                        FridgeRecipeEngine.defaultPortionForFood(topHit),
                                        topHit.isLiquid
                                    )
                                } else {
                                    onAddPantryItem(input.trim(), null, false)
                                }
                                input = ""
                            }
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        onAddPantryItem(input.trim(), null, false)
                        input = ""
                    }
                ) {
                    Text("+")
                }
            }

            // Live catalog picker showing all matching variants (brand + kcal + realistic serving)
            if (catalogMatches.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .nestedScroll(consumeSheetDrag),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(catalogMatches, key = { "cat_${it.id}_${it.externalKey.orEmpty()}" }) { food ->
                            val defAmt = FridgeRecipeEngine.defaultPortionForFood(food)
                            val unit = if (food.isLiquid) "ml" else "g"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddPantryItem(food.name, defAmt, food.isLiquid)
                                        input = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = food.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val brandPart = food.brand.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                                    Text(
                                        text = "$brandPart${food.per100.kcal.roundToInt()} kcal/100g · défaut ${NumberFormatters.formatClean(defAmt)} $unit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Add, contentDescription = "Ajouter", tint = PulseOrange)
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FridgeRecipeEngine.quickPantryChips, key = { it }) { quick ->
                    val active = pantryItems.any { it.name.equals(quick, ignoreCase = true) }
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) onRemovePantryItem(quick) else onAddPantryItem(quick, null, false)
                        },
                        label = { Text(quick, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                    )
                }
            }

            // Editable pantry items with tap-to-change grammes/ml
            if (pantryItems.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pantryItems, key = { "pantry_${it.name}" }) { item ->
                        val unitLabel = if (item.isLiquid) "ml" else "g"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.clickable {
                                        editTarget = QuantityEditTarget(
                                            label = item.name,
                                            initialAmount = item.amountGramsOrMl,
                                            unitLabel = unitLabel,
                                            onConfirm = { newVal -> onUpdatePantryAmount(item.name, newVal) }
                                        )
                                    }
                                ) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${NumberFormatters.formatClean(item.amountGramsOrMl)} $unitLabel ✎",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PulseOrange,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { onRemovePantryItem(item.name) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Retirer", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FridgeFilter.entries, key = { it.name }) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.labelFr, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }

            HorizontalDivider()

            if (pantryItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tapez un aliment pour rechercher parmi ${allFoods.size} produits (ex : mayonnaise allégée, compote sans sucres, poulet, œufs…) et réglez sa quantité exacte en g/ml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (filteredRecipes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (recipes.isEmpty()) {
                            "Ajoutez un second ingrédient pour assembler une recette ou assiette complète."
                        } else {
                            "Aucune recette pour ce filtre. Essayez « Toutes » ou ajoutez un aliment."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(consumeSheetDrag),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredRecipes, key = { it.id }) { recipe ->
                        val isExpanded = expandedRecipeId == recipe.id
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            FridgeRecipeCard(
                                recipe = recipe,
                                targets = targets,
                                expanded = isExpanded,
                                onToggleExpand = {
                                    expandedRecipeId = if (isExpanded) null else recipe.id
                                },
                                onRequestEditIngredient = { label, currentAmt, unitLbl, applyFn ->
                                    editTarget = QuantityEditTarget(
                                        label = label,
                                        initialAmount = currentAmt,
                                        unitLabel = unitLbl,
                                        onConfirm = applyFn
                                    )
                                },
                                onLogRecipe = { slot, mult, overrides ->
                                    onLogRecipe(recipe, slot, mult, overrides)
                                },
                                onAddMissing = { onAddMissingToShopping(recipe.missingNames) }
                            )
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { target ->
        EditQuantityDialog(
            target = target,
            onDismiss = { editTarget = null },
            onConfirm = { newVal ->
                target.onConfirm(newVal)
                editTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FridgeRecipeCard(
    recipe: FridgeRecipeSuggestion,
    targets: DailyTargets,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onRequestEditIngredient: (String, Double, String, (Double) -> Unit) -> Unit,
    onLogRecipe: (MealSlot, Double, Map<Int, Double>) -> Unit,
    onAddMissing: () -> Unit
) {
    val badgeColor = if (recipe.matchPercent == 100) ProteinEmerald else FatsAmber
    var portionMult by remember(recipe.id) { mutableDoubleStateOf(1.0) }
    var targetSlot by remember(recipe.id) { mutableStateOf(recipe.defaultMealSlot) }
    var ingOverrides by remember(recipe.id, recipe.ingredients) { mutableStateOf<Map<Int, Double>>(emptyMap()) }

    val adjustedRecipe = remember(recipe, ingOverrides, targets) {
        FridgeRecipeEngine.recomputeRecipeWithQuantities(recipe, ingOverrides, targets)
    }
    val t = adjustedRecipe.totals
    val p = adjustedRecipe.percentages

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleExpand)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = adjustedRecipe.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${adjustedRecipe.prepMinutes} min · ${adjustedRecipe.profileNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (adjustedRecipe.missingNames.isEmpty()) "100 % prêt" else "${adjustedRecipe.matchPercent}% · -${adjustedRecipe.missingNames.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "${(t.kcal * portionMult).roundToInt()} kcal (${NumberFormatters.formatPercent(p.kcalPct * portionMult.toFloat())}) · " +
                    "P ${NumberFormatters.formatClean(t.proteinG * portionMult)}g (${NumberFormatters.formatPercent(p.proteinPct * portionMult.toFloat())}) · " +
                    "G ${NumberFormatters.formatClean(t.carbsG * portionMult)}g · " +
                    "L ${NumberFormatters.formatClean(t.fatsG * portionMult)}g · " +
                    "Fibres ${NumberFormatters.formatClean(t.fiberG * portionMult)}g",
                style = MaterialTheme.typography.labelMedium,
                color = PulseOrange,
                fontWeight = FontWeight.SemiBold
            )

            val microsSummary = buildList {
                if (t.calciumMg * portionMult >= 5.0) {
                    add("Ca ${(t.calciumMg * portionMult).roundToInt()}mg (${NumberFormatters.formatPercent(p.calciumPct * portionMult.toFloat())})")
                }
                if (t.ironMg * portionMult >= 0.2) {
                    add("Fer ${NumberFormatters.formatClean(t.ironMg * portionMult)}mg (${NumberFormatters.formatPercent(p.ironPct * portionMult.toFloat())})")
                }
                if (t.vitaminCMg * portionMult >= 1.0) {
                    add("Vit C ${(t.vitaminCMg * portionMult).roundToInt()}mg (${NumberFormatters.formatPercent(p.vitaminCPct * portionMult.toFloat())})")
                }
                if (t.potassiumMg * portionMult >= 20.0) {
                    add("K ${(t.potassiumMg * portionMult).roundToInt()}mg (${NumberFormatters.formatPercent(p.potassiumPct * portionMult.toFloat())})")
                }
            }
            if (microsSummary.isNotEmpty()) {
                Text(
                    text = microsSummary.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MicroTeal
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("Détails nutritionnels (portion ×${NumberFormatters.formatClean(portionMult)})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Sucres ${NumberFormatters.formatClean(t.sugarsG * portionMult)} g · Graisses sat. ${NumberFormatters.formatClean(t.saturatedFatsG * portionMult)} g · Sel ${NumberFormatters.formatClean(t.saltG * portionMult)} g",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text("Portion globale :", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5, 1.0, 1.5, 2.0).forEach { mult ->
                            FilterChip(
                                selected = kotlin.math.abs(portionMult - mult) < 0.01,
                                onClick = { portionMult = mult },
                                label = { Text("×${NumberFormatters.formatClean(mult)}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Text("Repas :", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MealSlot.PETIT_DEJEUNER, MealSlot.DEJEUNER, MealSlot.DINER, MealSlot.COLLATION).forEach { slot ->
                            FilterChip(
                                selected = targetSlot == slot,
                                onClick = { targetSlot = slot },
                                label = { Text(slot.labelFr, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Text("Ingrédients (touchez la quantité pour modifier en g/ml) :", style = MaterialTheme.typography.labelLarge)
                    adjustedRecipe.ingredients.forEachIndexed { idx, ing ->
                        val unit = if (ing.isLiquid) "ml" else "g"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (ing.inPantry) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = if (ing.inPantry) ProteinEmerald else FatsAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${ing.labelFr} · ${(ing.nutrition.kcal * portionMult).roundToInt()} kcal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ing.inPantry) MaterialTheme.colorScheme.onSurface else FatsAmber,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onRequestEditIngredient(
                                            ing.labelFr.substringBefore(" (").trim(),
                                            ing.amountGramsOrMl,
                                            unit
                                        ) { newAmt ->
                                            ingOverrides = ingOverrides + (idx to newAmt)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${NumberFormatters.formatClean(ing.amountGramsOrMl)} $unit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PulseOrange,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = PulseOrange, modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                    }

                    Text("Préparation :", style = MaterialTheme.typography.labelLarge)
                    adjustedRecipe.steps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onLogRecipe(targetSlot, portionMult, ingOverrides) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Logger (${targetSlot.labelFr})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (adjustedRecipe.missingNames.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onAddMissing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(15.dp), tint = WaterCyan)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ Manquants", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditQuantityDialog(
    target: QuantityEditTarget,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var qtyText by remember(target) { mutableStateOf(NumberFormatters.formatClean(target.initialAmount)) }
    val parsed = qtyText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 2000.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quantité (${target.unitLabel})", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = target.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantité en ${target.unitLabel}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15.0, 30.0, 50.0, 100.0, 150.0, 200.0).forEach { preset ->
                        FilterChip(
                            selected = parsed != null && kotlin.math.abs(parsed - preset) < 0.1,
                            onClick = { qtyText = NumberFormatters.formatClean(preset) },
                            label = { Text("${NumberFormatters.formatClean(preset)} ${target.unitLabel}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsed != null,
                onClick = { if (parsed != null) onConfirm(parsed) }
            ) {
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

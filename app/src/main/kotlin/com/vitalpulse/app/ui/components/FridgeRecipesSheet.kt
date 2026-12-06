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
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.FridgeRecipeEngine
import com.vitalpulse.app.domain.calculator.FridgeRecipeSuggestion
import com.vitalpulse.app.domain.calculator.NumberFormatters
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FridgeRecipesBottomSheet(
    pantryItems: List<String>,
    recipes: List<FridgeRecipeSuggestion>,
    allFoodNames: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onAddPantryItem: (String) -> Unit,
    onRemovePantryItem: (String) -> Unit,
    onClearPantry: () -> Unit,
    onLogRecipe: (FridgeRecipeSuggestion, MealSlot, Double) -> Unit,
    onAddMissingToShopping: (List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var input by remember { mutableStateOf("") }
    var expandedRecipeId by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(FridgeFilter.ALL) }

    val autocompleteSuggestions = remember(input, allFoodNames, pantryItems) {
        val normInput = FoodSearchMatcher.normalize(input)
        if (normInput.length < 2) {
            emptyList()
        } else {
            (FridgeRecipeEngine.quickPantryChips + allFoodNames)
                .distinct()
                .filter { candidate ->
                    pantryItems.none { it.equals(candidate, ignoreCase = true) } &&
                        FoodSearchMatcher.normalize(candidate).contains(normInput)
                }
                .take(6)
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
                            "Calories, macros & micronutriments calculés selon vos aliments",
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
                    label = { Text("Aliment chez vous (ex : beurre, œufs, poulet)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (input.isNotBlank()) {
                                onAddPantryItem(input)
                                input = ""
                            }
                        }
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        onAddPantryItem(input)
                        input = ""
                    }
                ) {
                    Text("+")
                }
            }

            if (autocompleteSuggestions.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(autocompleteSuggestions, key = { "auto_$it" }) { match ->
                        SuggestionChip(
                            onClick = {
                                onAddPantryItem(match)
                                input = ""
                            },
                            label = {
                                Text(
                                    "+ $match",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FridgeRecipeEngine.quickPantryChips, key = { it }) { quick ->
                    val active = pantryItems.any { it.equals(quick, ignoreCase = true) }
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) onRemovePantryItem(quick) else onAddPantryItem(quick)
                        },
                        label = { Text(quick, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                    )
                }
            }

            if (pantryItems.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pantryItems, key = { "pantry_$it" }) { item ->
                        InputChip(
                            selected = true,
                            onClick = { onRemovePantryItem(item) },
                            label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Retirer", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FridgeFilter.entries) { filter ->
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
                        text = "Ajoutez au moins un ou deux aliments que vous avez chez vous (ex : Beurre, Œufs, Emmental, Poulet…) pour découvrir des recettes adaptées avec leurs calories, macros et micronutriments complets.",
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
                            "Ajoutez un second ingrédient pour assembler une recette complète."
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
                                expanded = isExpanded,
                                onToggleExpand = {
                                    expandedRecipeId = if (isExpanded) null else recipe.id
                                },
                                onLogRecipe = { slot, mult -> onLogRecipe(recipe, slot, mult) },
                                onAddMissing = { onAddMissingToShopping(recipe.missingNames) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FridgeRecipeCard(
    recipe: FridgeRecipeSuggestion,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onLogRecipe: (MealSlot, Double) -> Unit,
    onAddMissing: () -> Unit
) {
    val badgeColor = if (recipe.matchPercent == 100) ProteinEmerald else FatsAmber
    var portionMult by remember(recipe.id) { mutableDoubleStateOf(1.0) }
    var targetSlot by remember(recipe.id) { mutableStateOf(recipe.defaultMealSlot) }

    val t = recipe.totals
    val p = recipe.percentages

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
                        text = recipe.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${recipe.prepMinutes} min · ${recipe.profileNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (recipe.missingNames.isEmpty()) "100 % prêt" else "${recipe.matchPercent}% · -${recipe.missingNames.size}",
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

                    // Full nutrition details including sugars, saturated fat, salt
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

                    // Portion & MealSlot controls
                    Text("Portion :", style = MaterialTheme.typography.labelSmall)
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

                    Text("Ingrédients :", style = MaterialTheme.typography.labelLarge)
                    recipe.ingredients.forEach { ing ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                                color = if (ing.inPantry) MaterialTheme.colorScheme.onSurface else FatsAmber
                            )
                        }
                    }
                    Text("Préparation :", style = MaterialTheme.typography.labelLarge)
                    recipe.steps.forEachIndexed { idx, step ->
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
                    onClick = { onLogRecipe(targetSlot, portionMult) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Logger (${targetSlot.labelFr})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (recipe.missingNames.isNotEmpty()) {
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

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.FoodExclusionMatcher
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.MacroGapSuggester
import kotlinx.coroutines.launch
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutrientFocus
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.ui.theme.AlertRed
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import kotlin.math.roundToInt

@Composable
fun MacroGapSuggestionsCard(
    suggestions: List<MacroGapSuggestion>,
    onAddSuggestion: (MacroGapSuggestion, MealSlot) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return
    VitalCard(
        modifier = modifier,
        borderColor = ProteinEmerald.copy(alpha = 0.45f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ProteinEmerald, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Que manger pour boucler mes macros ?", style = MaterialTheme.typography.titleMedium, color = ProteinEmerald)
        }
        Spacer(modifier = Modifier.height(6.dp))
        suggestions.forEachIndexed { idx, sug ->
            if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sug.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${sug.servingLabel} · ${sug.matchReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val slot = sug.combo?.defaultMealSlot ?: sug.food?.let {
                            FoodSearchMatcher.resolveDrinkTargetSlot(it, MealSlot.COLLATION)
                        } ?: MealSlot.COLLATION
                        onAddSuggestion(sug, slot)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ajouter")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NutrientFocusBottomSheet(
    focus: NutrientFocus,
    totals: NutritionTotals,
    targets: DailyTargets,
    suggestions: List<MacroGapSuggestion>,
    onDismiss: () -> Unit,
    onQuickAdd: (MacroGapSuggestion, MealSlot) -> Unit,
    onCustomizeFood: (FoodItem, MealSlot) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var selectedSlot by remember(focus) {
        mutableStateOf(
            if (focus == NutrientFocus.WATER) MealSlot.EAU else MealSlot.COLLATION
        )
    }
    val closeAnimated: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    val currentVal = MacroGapSuggester.currentForFocus(focus, totals)
    val targetVal = MacroGapSuggester.targetForFocus(focus, targets)
    val remaining = MacroGapSuggester.remainingForFocus(focus, targets, totals)
    val pct = if (targetVal > 0.0) (currentVal / targetVal) * 100.0 else 0.0
    val accentColor = when (focus) {
        NutrientFocus.KCAL, NutrientFocus.IRON -> PulseOrange
        NutrientFocus.PROTEIN, NutrientFocus.VITAMIN_C -> ProteinEmerald
        NutrientFocus.CARBS -> CarbsViolet
        NutrientFocus.FATS -> FatsAmber
        NutrientFocus.FIBER, NutrientFocus.POTASSIUM -> MicroTeal
        NutrientFocus.WATER, NutrientFocus.CALCIUM -> WaterCyan
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compléter : ${focus.labelFr}",
                        style = MaterialTheme.typography.titleLarge,
                        color = accentColor
                    )
                    Text(
                        text = if (remaining > 0.1) {
                            "Il vous manque ${NumberFormatters.formatClean(remaining)} ${focus.unit} aujourd'hui · ${focus.descriptionFr}"
                        } else {
                            "Objectif atteint ! Autres bonnes sources de ${focus.labelFr.lowercase()}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = closeAnimated,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }

            MacroProgressBar(
                label = focus.labelFr,
                current = currentVal,
                target = targetVal,
                unit = focus.unit,
                percentage = pct,
                accentColor = accentColor
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MealSlot.entries.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text(slot.labelFr) }
                    )
                }
            }

            if (suggestions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aucun aliment compatible trouvé pour ${focus.labelFr} avec vos exclusions actuelles et votre marge calorique.",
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
                    items(suggestions, key = { "${it.food?.id ?: 0L}_${it.title}" }) { sug ->
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        sug.food?.let { food ->
                                            scope.launch { sheetState.hide() }.invokeOnCompletion {
                                                onDismiss()
                                                onCustomizeFood(food, selectedSlot)
                                            }
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sug.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${sug.subtitle} · ${sug.servingLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sug.matchReason,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { onQuickAdd(sug, selectedSlot) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Ajouter")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlannedMealsCard(
    plannedLogs: List<FoodLogEntry>,
    targets: DailyTargets,
    onConfirmConsumed: (Long) -> Unit,
    onDeletePlanned: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (plannedLogs.isEmpty()) return
    val plannedKcal = plannedLogs.sumOf { it.nutrition.kcal }.roundToInt()
    VitalCard(
        modifier = modifier,
        borderColor = WaterCyan.copy(alpha = 0.45f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.EventNote, contentDescription = null, tint = WaterCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Repas planifiés ($plannedKcal kcal en attente)",
                style = MaterialTheme.typography.titleMedium,
                color = WaterCyan
            )
        }
        Text(
            text = "Non comptés dans vos apports tant que vous ne validez pas.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        plannedLogs.forEach { entry ->
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${entry.foodNameSnapshot} (${entry.mealSlot.labelFr})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${entry.quantityLabel} · ${entry.nutrition.kcal.roundToInt()} kcal · P ${NumberFormatters.formatClean(entry.nutrition.proteinG)}g · target ${targets.targetKcal}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PulseOrange
                    )
                }
                TextButton(onClick = { onConfirmConsumed(entry.id) }) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ProteinEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Consommé", color = ProteinEmerald)
                }
                IconButton(onClick = { onDeletePlanned(entry.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer prévu")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShoppingListBottomSheet(
    items: List<ShoppingItem>,
    exclusions: List<String>,
    selectedDays: Int,
    onDismiss: () -> Unit,
    onGenerate: (Int, Long) -> Unit,
    onAddManual: (String, String) -> Unit,
    onToggleItem: (Long, Boolean) -> Unit,
    onClearChecked: () -> Unit,
    onDeleteItem: (Long) -> Unit,
    onReplaceItem: (ShoppingItem) -> Unit,
    onExcludeAndReplace: (ShoppingItem) -> Unit,
    onUpdateQuantity: (Long, String) -> Unit,
    onToggleExclusion: (String) -> Unit,
    onAddExclusion: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var itemName by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("") }
    var showAllergyPanel by remember { mutableStateOf(false) }
    var customAllergyInput by remember { mutableStateOf("") }
    var editingQtyItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var editingQtyText by remember { mutableStateOf("") }

    editingQtyItem?.let { itemToEdit ->
        AlertDialog(
            onDismissRequest = { editingQtyItem = null },
            title = { Text("Modifier la quantité") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(itemToEdit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = editingQtyText,
                        onValueChange = { editingQtyText = it },
                        label = { Text("Quantité (ex : 600 g, 1.5 L, 4 pièces)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = editingQtyText.isNotBlank(),
                    onClick = {
                        onUpdateQuantity(itemToEdit.id, editingQtyText)
                        editingQtyItem = null
                    }
                ) {
                    Text("Valider")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingQtyItem = null }) { Text("Annuler") }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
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
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = PulseOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Courses intelligentes (${items.size})", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Variées selon votre profil, objectifs & allergies",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (items.any { it.isChecked }) {
                        TextButton(onClick = onClearChecked) { Text("Purger") }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onGenerate(7, System.nanoTime()) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("7 jours", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { onGenerate(3, System.nanoTime()) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text("3 jours", maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = { onGenerate(selectedDays, System.nanoTime()) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Varier", maxLines = 1, softWrap = false)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAllergyPanel = !showAllergyPanel }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = PulseOrange)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (exclusions.isEmpty()) {
                                "Allergies & ingrédients à éviter"
                            } else {
                                "Exclus (${exclusions.size}) : ${exclusions.take(3).joinToString(", ")}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (showAllergyPanel) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            AnimatedVisibility(visible = showAllergyPanel) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FoodExclusionMatcher.commonAllergenChips.forEach { (term, label) ->
                            val selected = exclusions.any { it.equals(term, ignoreCase = true) }
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleExclusion(term) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        exclusions
                            .filter { ex -> FoodExclusionMatcher.commonAllergenChips.none { it.first.equals(ex, ignoreCase = true) } }
                            .forEach { customTerm ->
                                InputChip(
                                    selected = true,
                                    onClick = { onToggleExclusion(customTerm) },
                                    label = { Text(customTerm, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Retirer exclusion", modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customAllergyInput,
                            onValueChange = { customAllergyInput = it },
                            label = { Text("Exclure un aliment (ex : thon, avoine)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            enabled = customAllergyInput.isNotBlank(),
                            onClick = {
                                onAddExclusion(customAllergyInput)
                                customAllergyInput = ""
                            }
                        ) {
                            Text("Exclure")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Ajouter manuellement") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = itemQty,
                    onValueChange = { itemQty = it },
                    label = { Text("Qté") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
                FilledTonalButton(
                    enabled = itemName.isNotBlank(),
                    onClick = {
                        onAddManual(itemName, itemQty)
                        itemName = ""
                        itemQty = ""
                    }
                ) {
                    Text("+")
                }
            }

            if (items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Appuyez sur « 7 jours » ou « 3 jours » pour générer une liste variée d'articles, plats cuisinés, protéines, légumes et boissons adaptée à vos objectifs.",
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
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { checked -> onToggleItem(item.id, checked) }
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        editingQtyItem = item
                                        editingQtyText = item.totalQuantityText
                                    }
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${item.totalQuantityText} · ${item.mealSlotsSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Modifier quantité",
                                        modifier = Modifier.size(12.dp),
                                        tint = PulseOrange
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onReplaceItem(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Autorenew,
                                    contentDescription = "Remplacer par un autre produit",
                                    tint = WaterCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onExcludeAndReplace(item) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Block,
                                    contentDescription = "Allergique / ne plus proposer",
                                    tint = AlertRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteItem(item.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Supprimer article",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

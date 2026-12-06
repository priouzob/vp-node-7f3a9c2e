package com.vitalpulse.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.ShoppingItem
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
                        text = "${sug.servingLabel} · ${sug.nutrition.kcal.roundToInt()} kcal · P ${NumberFormatters.formatClean(sug.nutrition.proteinG)}g · ${sug.matchReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val slot = sug.combo?.defaultMealSlot ?: if (sug.food?.isLiquid == true) MealSlot.BOISSON else MealSlot.COLLATION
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
            Icon(Icons.Rounded.EventNote, contentDescription = null, tint = WaterCyan, modifier = Modifier.size(18.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListBottomSheet(
    items: List<ShoppingItem>,
    onDismiss: () -> Unit,
    onGenerate: (Int) -> Unit,
    onAddManual: (String, String) -> Unit,
    onToggleItem: (Long, Boolean) -> Unit,
    onClearChecked: () -> Unit,
    onDeleteItem: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var itemName by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = PulseOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Liste de courses intelligente", style = MaterialTheme.typography.titleLarge)
                }
                if (items.any { it.isChecked }) {
                    TextButton(onClick = onClearChecked) { Text("Purger cochés") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onGenerate(7) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Générer (7 jours)")
                }
                OutlinedButton(
                    onClick = { onGenerate(3) },
                    modifier = Modifier.weight(0.75f)
                ) {
                    Text("3 jours")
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
                    label = { Text("Ajouter un produit") },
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
                        text = "Aucun article. Planifiez des repas sur la semaine ou liez des aliments à vos tâches, puis appuyez sur « Générer ».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.totalQuantityText} · ${item.mealSlotsSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer article")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

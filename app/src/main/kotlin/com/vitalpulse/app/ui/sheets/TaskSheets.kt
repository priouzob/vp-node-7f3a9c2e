package com.vitalpulse.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekMask
import com.vitalpulse.app.ui.components.rememberConsumeSheetVerticalDragConnection
import com.vitalpulse.app.ui.theme.WaterCyan
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTaskBottomSheet(
    foods: List<FoodItem>,
    targets: DailyTargets,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        notes: String,
        category: TaskCategory,
        taskType: TaskType,
        targetValue: Double,
        unit: String,
        stepValue: Double,
        linkedFood: FoodItem?,
        linkedFoodAmount: Double?,
        skipOnRestDays: Boolean,
        scheduledTime: String?,
        recurringMask: Int
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var category by remember { mutableStateOf(TaskCategory.SPORT) }
    var taskType by remember { mutableStateOf(TaskType.INCREMENTAL) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("20") }
    var unitText by remember { mutableStateOf("pompes") }
    var stepText by remember { mutableStateOf("5") }
    var scheduledTime by remember { mutableStateOf("") }
    var skipOnRestDays by remember { mutableStateOf(true) }
    var recurringMask by remember { mutableIntStateOf(0) }
    var foodQuery by remember { mutableStateOf("") }
    var selectedFood by remember { mutableStateOf<FoodItem?>(foods.firstOrNull { it.isLiquid }) }
    var linkedAmountText by remember { mutableStateOf("300") }
    var presetOffset by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .nestedScroll(consumeSheetDrag)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nouvelle tâche adaptative",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Propositions rapides (1 tap) :",
                    style = MaterialTheme.typography.labelLarge,
                    color = WaterCyan
                )
                TextButton(onClick = { presetOffset += 4 }) {
                    Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Varier")
                }
            }
            val rotatedTaskPresets = remember(presetOffset) {
                List(CURATED_TASK_PRESETS.size) { i ->
                    CURATED_TASK_PRESETS[(i + presetOffset) % CURATED_TASK_PRESETS.size]
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(rotatedTaskPresets, key = { it.title }) { preset ->
                    FilterChip(
                        selected = title.equals(preset.title, ignoreCase = true),
                        onClick = {
                            category = preset.category
                            taskType = preset.taskType
                            title = preset.title
                            notes = preset.notes
                            targetText = if (preset.taskType == TaskType.HYDRATION && preset.title.contains("2 L")) {
                                targets.waterMl.toString()
                            } else {
                                NumberFormatters.formatClean(preset.targetValue)
                            }
                            unitText = preset.unit
                            stepText = NumberFormatters.formatClean(preset.stepValue)
                            scheduledTime = preset.scheduledTime
                            skipOnRestDays = preset.skipOnRestDays
                            if (preset.foodHintKey != null) {
                                val matched = FoodSearchMatcher.filterAndRank(foods, preset.foodHintKey).firstOrNull()
                                if (matched != null) {
                                    selectedFood = matched
                                    linkedAmountText = NumberFormatters.formatClean(preset.targetValue)
                                }
                            }
                        },
                        label = { Text(preset.title, maxLines = 1) }
                    )
                }
            }

            Text("Catégorie", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            when (cat) {
                                TaskCategory.HYDRATATION -> {
                                    taskType = TaskType.HYDRATION
                                    unitText = "ml"
                                    targetText = targets.waterMl.toString()
                                    stepText = "250"
                                    skipOnRestDays = false
                                }
                                TaskCategory.ALIMENTATION -> {
                                    taskType = TaskType.NUTRITION
                                    unitText = "ml"
                                    targetText = "300"
                                    skipOnRestDays = false
                                }
                                TaskCategory.SPORT -> {
                                    taskType = TaskType.INCREMENTAL
                                    unitText = "pompes"
                                    targetText = "20"
                                    stepText = "5"
                                    skipOnRestDays = true
                                }
                                TaskCategory.HABITUDE -> {
                                    taskType = TaskType.CHECKBOX
                                    unitText = "fois"
                                    targetText = "1"
                                    stepText = "1"
                                    skipOnRestDays = false
                                }
                            }
                        },
                        label = { Text(cat.labelFr) }
                    )
                }
            }

            Text("Type de suivi", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TaskType.entries.forEach { type ->
                    FilterChip(
                        selected = taskType == type,
                        onClick = { taskType = type },
                        label = { Text(type.labelFr) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre (ex : Faire 20 pompes, Boire 30 cl de lait)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (taskType == TaskType.INCREMENTAL || taskType == TaskType.HYDRATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Objectif") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitText,
                        onValueChange = { unitText = it },
                        label = { Text("Unité (ml, pompes...)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stepText,
                        onValueChange = { stepText = it },
                        label = { Text("Pas (+)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }

            if (taskType == TaskType.NUTRITION) {
                var selectedFoodCategory by remember { mutableStateOf<FoodCategory?>(null) }
                OutlinedTextField(
                    value = foodQuery,
                    onValueChange = { foodQuery = it },
                    label = { Text("Rechercher (ex : croque-monsieur, lait, poulet...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "all") {
                        FilterChip(
                            selected = selectedFoodCategory == null,
                            onClick = { selectedFoodCategory = null },
                            label = { Text("Tout") }
                        )
                    }
                    items(FoodCategory.entries, key = { it.name }) { fCat ->
                        FilterChip(
                            selected = selectedFoodCategory == fCat,
                            onClick = { selectedFoodCategory = fCat },
                            label = { Text(fCat.labelFr) }
                        )
                    }
                }
                var matches by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
                LaunchedEffect(foodQuery, selectedFoodCategory, foods) {
                    matches = withContext(Dispatchers.Default) {
                        FoodSearchMatcher.filterAndRank(
                            foods = foods,
                            query = foodQuery,
                            selectedCategory = selectedFoodCategory,
                            maxResults = 30
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .nestedScroll(consumeSheetDrag)
                ) {
                    items(matches, key = { it.id }) { food ->
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            val isSel = selectedFood?.id == food.id
                            Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedFood = food
                                    linkedAmountText = NumberFormatters.formatClean(food.defaultServingAmount)
                                    unitText = if (food.isLiquid) "ml" else "g"
                                    targetText = linkedAmountText
                                    if (title.isBlank()) {
                                        title = "${food.name} (${food.defaultServingName})"
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (food.brand.isNotBlank()) "${food.name} · ${food.brand}" else food.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${food.per100.kcal.roundToInt()} kcal/100g · ${food.defaultServingName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = linkedAmountText,
                        onValueChange = { linkedAmountText = it },
                        label = { Text("Quantité (${if (selectedFood?.isLiquid == true) "ml (ex 300 = 30cl)" else "g"})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                val previewFood = selectedFood
                val amt = linkedAmountText.replace(',', '.').toDoubleOrNull() ?: 0.0
                if (previewFood != null && amt > 0.0) {
                    val nut = NutritionCalculator.computeFoodNutrition(previewFood, amt)
                    val pct = NutritionCalculator.computeDailyPercentages(nut, targets)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Apport estimé : ${nut.kcal.roundToInt()} kcal (${NumberFormatters.formatPercent(pct.kcalPct)}) · " +
                                "P ${NumberFormatters.formatClean(nut.proteinG)}g (${NumberFormatters.formatPercent(pct.proteinPct)}) · " +
                                "G ${NumberFormatters.formatClean(nut.carbsG)}g (${NumberFormatters.formatPercent(pct.carbsPct)}) · " +
                                "L ${NumberFormatters.formatClean(nut.fatsG)}g (${NumberFormatters.formatPercent(pct.fatsPct)})",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = scheduledTime,
                    onValueChange = { scheduledTime = it },
                    label = { Text("Heure (optionnel, ex 08:30)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Répétition sur les jours", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = recurringMask == 0,
                    onClick = { recurringMask = 0 },
                    label = { Text("Ce jour uniquement") }
                )
                FilterChip(
                    selected = recurringMask == WeekMask.ALL_DAYS,
                    onClick = { recurringMask = WeekMask.ALL_DAYS },
                    label = { Text("Tous les jours") }
                )
                val withoutWed = WeekMask.ALL_DAYS and WeekMask.WED.inv()
                FilterChip(
                    selected = recurringMask == withoutWed,
                    onClick = { recurringMask = withoutWed },
                    label = { Text("Sauf Mercredi") }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val labels = listOf("L", "M", "M", "J", "V", "S", "D")
                labels.forEachIndexed { idx, label ->
                    val bit = 1 shl idx
                    val selected = (recurringMask and bit) != 0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                recurringMask = recurringMask xor bit
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Masquer les jours de repos",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Ex : ne pas afficher les pompes le mercredi si repos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = skipOnRestDays,
                    onCheckedChange = { skipOnRestDays = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank() || (taskType == TaskType.NUTRITION && selectedFood != null),
                    onClick = {
                        val finalTitle = title.ifBlank { selectedFood?.name ?: "Tâche" }
                        val linkedAmt = if (taskType == TaskType.NUTRITION) {
                            linkedAmountText.replace(',', '.').toDoubleOrNull() ?: 100.0
                        } else null
                        val tgt = if (taskType == TaskType.NUTRITION) {
                            linkedAmt ?: 1.0
                        } else {
                            targetText.replace(',', '.').toDoubleOrNull() ?: 1.0
                        }
                        val stp = stepText.replace(',', '.').toDoubleOrNull() ?: 1.0
                        onCreate(
                            finalTitle,
                            notes,
                            category,
                            taskType,
                            tgt,
                            unitText,
                            stp,
                            if (taskType == TaskType.NUTRITION) selectedFood else null,
                            linkedAmt,
                            skipOnRestDays,
                            scheduledTime,
                            recurringMask
                        )
                    }
                ) {
                    Text("Ajouter")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DuplicateTaskBottomSheet(
    source: DailyTaskInstance,
    onDismiss: () -> Unit,
    onConfirm: (
        targetDates: List<LocalDate>,
        newTitle: String?,
        newTargetValue: Double?,
        progressiveDelta: Double
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val baseDate = remember(source.dateEpochDay) { LocalDate.ofEpochDay(source.dateEpochDay) }
    val candidateDates = remember(baseDate) { (1L..14L).map { baseDate.plusDays(it) } }
    var selectedDates by remember { mutableStateOf(setOf(baseDate.plusDays(1))) }
    var customTitle by remember { mutableStateOf(source.title) }
    var customTarget by remember { mutableStateOf(NumberFormatters.formatClean(source.targetValue)) }
    var progressiveDeltaText by remember { mutableStateOf("0") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Dupliquer & adapter sur d'autres jours",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Copiez cette tâche sur les jours de votre choix tout en ajustant l'objectif (ex : passer de 20 à 30 pompes).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                label = { Text("Titre sur les jours copiés") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = customTarget,
                    onValueChange = {
                        customTarget = it
                        // Auto-sync title if it still matches a simple numeric pattern
                        val newNum = it.replace(',', '.').toDoubleOrNull()
                        val oldNumStr = NumberFormatters.formatClean(source.targetValue)
                        if (newNum != null && source.title.contains(oldNumStr)) {
                            customTitle = source.title.replace(oldNumStr, NumberFormatters.formatClean(newNum))
                        }
                    },
                    label = { Text("Nouvel objectif (${source.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = progressiveDeltaText,
                    onValueChange = { progressiveDeltaText = it },
                    label = { Text("Progression / jour (+)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Jours cibles (14 prochains jours)", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                candidateDates.forEach { d ->
                    val chosen = d in selectedDates
                    val dayShort = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (chosen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedDates = if (chosen) selectedDates - d else selectedDates + d
                            }
                    ) {
                        Text(
                            text = "$dayShort ${d.dayOfMonth}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = selectedDates.isNotEmpty(),
                    onClick = {
                        val parsedTarget = customTarget.replace(',', '.').toDoubleOrNull()
                        val delta = progressiveDeltaText.replace(',', '.').toDoubleOrNull() ?: 0.0
                        onConfirm(
                            selectedDates.sorted(),
                            customTitle.trim(),
                            parsedTarget,
                            delta
                        )
                    }
                ) {
                    Text("Copier (${selectedDates.size})")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTaskBottomSheet(
    task: DailyTaskInstance,
    onDismiss: () -> Unit,
    onSave: (DailyTaskInstance) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(task.title) }
    var notes by remember { mutableStateOf(task.notes) }
    var targetText by remember { mutableStateOf(NumberFormatters.formatClean(task.targetValue)) }
    var unitText by remember { mutableStateOf(task.unit) }
    var stepText by remember { mutableStateOf(NumberFormatters.formatClean(task.stepValue)) }
    var scheduledTime by remember { mutableStateOf(task.scheduledTime.orEmpty()) }
    var skipOnRest by remember { mutableStateOf(task.skipOnRestDays) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Modifier la tâche",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Objectif") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unitText,
                    onValueChange = { unitText = it },
                    label = { Text("Unité") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stepText,
                    onValueChange = { stepText = it },
                    label = { Text("Pas (+)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = scheduledTime,
                    onValueChange = { scheduledTime = it },
                    label = { Text("Heure (ex 18:00)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mettre en pause les jours de repos")
                Switch(checked = skipOnRest, onCheckedChange = { skipOnRest = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val newTgt = (targetText.replace(',', '.').toDoubleOrNull() ?: task.targetValue).coerceAtLeast(1.0)
                        val newStep = (stepText.replace(',', '.').toDoubleOrNull() ?: task.stepValue).coerceAtLeast(1.0)
                        val presets = when (task.taskType) {
                            TaskType.HYDRATION -> task.quickPresets.ifEmpty { listOf(200.0, 250.0, 330.0, 500.0) }
                            TaskType.INCREMENTAL -> listOf(1.0, newStep, newStep * 2).distinct().sorted()
                            else -> task.quickPresets
                        }
                        onSave(
                            task.copy(
                                title = title.trim(),
                                notes = notes.trim(),
                                targetValue = newTgt,
                                unit = unitText.ifBlank { task.unit },
                                stepValue = newStep,
                                quickPresets = presets,
                                scheduledTime = scheduledTime.trim().ifBlank { null },
                                skipOnRestDays = skipOnRest,
                                isCompleted = task.currentValue >= newTgt
                            )
                        )
                    }
                ) {
                    Text("Enregistrer")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private data class TaskPreset(
    val title: String,
    val notes: String,
    val category: TaskCategory,
    val taskType: TaskType,
    val targetValue: Double,
    val unit: String,
    val stepValue: Double,
    val scheduledTime: String = "",
    val skipOnRestDays: Boolean = false,
    val foodHintKey: String? = null
)

private val CURATED_TASK_PRESETS = listOf(
    TaskPreset("Boire 2 L d'eau", "Répartis verre par verre dans la journée", TaskCategory.HYDRATATION, TaskType.HYDRATION, 2000.0, "ml", 250.0, "08:00"),
    TaskPreset("500 ml d'eau au réveil", "Réhydratation matinale", TaskCategory.HYDRATATION, TaskType.HYDRATION, 500.0, "ml", 250.0, "07:30"),
    TaskPreset("30 cl de lait / skyr", "Calcium et protéines rapides", TaskCategory.ALIMENTATION, TaskType.NUTRITION, 300.0, "ml", 300.0, "08:30", foodHintKey = "lait demi ecreme"),
    TaskPreset("1 kiwi ou orange (Vit. C)", "Boost vitamine C et fibres", TaskCategory.ALIMENTATION, TaskType.NUTRITION, 150.0, "g", 150.0, "10:30", foodHintKey = "kiwi"),
    TaskPreset("30 g d'amandes ou noix", "Bons lipides, magnésium et potassium", TaskCategory.ALIMENTATION, TaskType.NUTRITION, 30.0, "g", 30.0, "16:30", foodHintKey = "amandes"),
    TaskPreset("Faire 30 pompes", "Séries progressives ou d'un bloc", TaskCategory.SPORT, TaskType.INCREMENTAL, 30.0, "pompes", 10.0, "18:00", skipOnRestDays = true),
    TaskPreset("Faire 40 squats", "Renforcement jambes et mobilité", TaskCategory.SPORT, TaskType.INCREMENTAL, 40.0, "squats", 10.0, "18:15", skipOnRestDays = true),
    TaskPreset("Gainage planche 90 sec", "Tenir en 2 ou 3 séries", TaskCategory.SPORT, TaskType.INCREMENTAL, 90.0, "sec", 30.0, "18:30", skipOnRestDays = true),
    TaskPreset("Marche active 20 min", "Activité douce même les jours de repos", TaskCategory.SPORT, TaskType.INCREMENTAL, 20.0, "min", 10.0, "13:00", skipOnRestDays = false),
    TaskPreset("10 min mobilité & étirements", "Dos, hanches et épaules", TaskCategory.HABITUDE, TaskType.CHECKBOX, 1.0, "fois", 1.0, "21:00"),
    TaskPreset("Préparer les repas de demain", "Gain de temps et régularité", TaskCategory.HABITUDE, TaskType.CHECKBOX, 1.0, "fois", 1.0, "20:00"),
    TaskPreset("15 min lecture sans écran", "Calme avant le coucher", TaskCategory.HABITUDE, TaskType.INCREMENTAL, 15.0, "min", 5.0, "22:00"),
    TaskPreset("Collation protéinée (150 g Skyr)", "Satiété et apports protéines", TaskCategory.ALIMENTATION, TaskType.NUTRITION, 150.0, "g", 150.0, "17:00", foodHintKey = "skyr"),
    TaskPreset("Tisane hydratante du soir", "30 cl sans sucre avant de dormir", TaskCategory.HYDRATATION, TaskType.HYDRATION, 300.0, "ml", 150.0, "21:30")
)

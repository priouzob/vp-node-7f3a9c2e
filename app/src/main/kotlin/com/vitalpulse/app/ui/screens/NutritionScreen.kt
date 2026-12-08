package com.vitalpulse.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.calculator.MealComboCalculator
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutrientFocus
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.ui.components.BarcodeScannerDialog
import com.vitalpulse.app.ui.components.BottleWaterDialog
import com.vitalpulse.app.ui.components.FridgeRecipesBottomSheet
import com.vitalpulse.app.ui.components.MacroGapSuggestionsCard
import com.vitalpulse.app.ui.components.MacroProgressBar
import com.vitalpulse.app.ui.components.MealPhotoScannerDialog
import com.vitalpulse.app.ui.components.NutrientFocusBottomSheet
import com.vitalpulse.app.ui.components.NutritionOcrScannerDialog
import com.vitalpulse.app.ui.components.PlannedMealsCard
import com.vitalpulse.app.ui.components.SectionHeader
import com.vitalpulse.app.ui.components.ShoppingListBottomSheet
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.rememberConsumeSheetVerticalDragConnection
import com.vitalpulse.app.ui.theme.AlertRed
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import com.vitalpulse.app.ui.viewmodel.FoodDraftSelection
import com.vitalpulse.app.ui.viewmodel.NutritionAction
import com.vitalpulse.app.ui.viewmodel.NutritionEvent
import com.vitalpulse.app.ui.viewmodel.NutritionSheetState
import com.vitalpulse.app.ui.viewmodel.NutritionUiState
import com.vitalpulse.app.ui.viewmodel.NutritionViewModel
import com.vitalpulse.app.ui.viewmodel.QuantityInputUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NutritionScreen(
    viewModel: NutritionViewModel,
    modifier: Modifier = Modifier,
    launchBarcodeOnOpen: Boolean = false,
    onBarcodeHandled: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        viewModel.onAction(NutritionAction.RefreshOnResume)
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is NutritionEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
            }
        }
    }

    NutritionScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        launchBarcodeOnOpen = launchBarcodeOnOpen,
        onBarcodeHandled = onBarcodeHandled,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NutritionScreenContent(
    state: NutritionUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (NutritionAction) -> Unit,
    modifier: Modifier = Modifier,
    launchBarcodeOnOpen: Boolean = false,
    onBarcodeHandled: () -> Unit = {}
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH) }
    val today = LocalDate.now()
    var showMicroDetails by remember { mutableStateOf(false) }
    var saveComboForSlot by remember { mutableStateOf<MealSlot?>(null) }
    var comboNameInput by remember { mutableStateOf("") }
    var showShoppingSheet by remember { mutableStateOf(false) }
    var showFridgeSheet by remember { mutableStateOf(false) }
    var showBottleWaterDialog by remember { mutableStateOf(false) }

    saveComboForSlot?.let { slotToSave ->
        AlertDialog(
            onDismissRequest = { saveComboForSlot = null },
            title = { Text("Enregistrer comme Combo") },
            text = {
                OutlinedTextField(
                    value = comboNameInput,
                    onValueChange = { comboNameInput = it },
                    label = { Text("Nom du combo (ex : Mon Petit-Déj)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = comboNameInput.isNotBlank(),
                    onClick = {
                        onAction(NutritionAction.SaveSlotAsCombo(slotToSave, comboNameInput))
                        comboNameInput = ""
                        saveComboForSlot = null
                    }
                ) {
                    Text("Sauvegarder")
                }
            },
            dismissButton = {
                TextButton(onClick = { saveComboForSlot = null }) { Text("Annuler") }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(NutritionAction.OpenFoodPicker(MealSlot.DEJEUNER)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Aliment / Boisson") }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "nut_header", contentType = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nutrition & Apports",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = state.selectedDate.format(dateFmt)
                                    .replaceFirstChar { it.titlecase(Locale.FRENCH) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onAction(NutritionAction.SelectDate(state.selectedDate.minusDays(1))) }
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Jour précédent")
                            }
                            if (state.selectedDate != today) {
                                TextButton(onClick = { onAction(NutritionAction.SelectDate(today)) }) {
                                    Text("Auj.")
                                }
                            }
                            IconButton(
                                onClick = { onAction(NutritionAction.SelectDate(state.selectedDate.plusDays(1))) }
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Jour suivant")
                            }
                        }
                    }
                }

                item(key = "nut_quick_search", contentType = "search_bar") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onAction(NutritionAction.OpenFoodPicker(MealSlot.DEJEUNER)) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = PulseOrange
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Rechercher (${state.allFoods.size} produits : croque, lait...)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onAction(NutritionAction.OpenMealPhotoScanner(MealSlot.DEJEUNER)) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "Prendre en photo un repas",
                                    tint = PulseOrange
                                )
                            }
                            IconButton(
                                onClick = { onAction(NutritionAction.OpenBarcodeScanner(MealSlot.DEJEUNER)) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Scanner un code-barres",
                                    tint = WaterCyan
                                )
                            }
                        }
                    }
                }

                item(key = "nut_summary", contentType = "summary") {
                    val animKcal by animateIntAsState(
                        targetValue = state.totals.kcal.roundToInt(),
                        animationSpec = tween(480),
                        label = "nutSummaryKcal"
                    )
                    VitalCard(borderColor = PulseOrange.copy(alpha = 0.28f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.KCAL)) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$animKcal / ${state.targets.targetKcal} kcal",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PulseOrange
                                )
                                val stepsNote = if (!state.selectedDate.isAfter(today) &&
                                    (state.healthActivity.steps > 0L || state.healthActivity.activeKcal > 0)
                                ) {
                                    "${NumberFormatters.formatPercent(state.percentages.kcalPct)} · " +
                                        "inclut +${state.healthActivity.activeKcal} kcal (${state.healthActivity.steps} pas)"
                                } else {
                                    "${NumberFormatters.formatPercent(state.percentages.kcalPct)} · Touchez un nutriment pour le compléter"
                                }
                                Text(
                                    text = stepsNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { showMicroDetails = !showMicroDetails },
                                modifier = Modifier.heightIn(min = 44.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(if (showMicroDetails) "Masquer micros" else "Détails & micros")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (showMicroDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroProgressBar(
                                label = "Protéines",
                                current = state.totals.proteinG,
                                target = state.targets.proteinG,
                                unit = "g",
                                percentage = state.percentages.proteinPct,
                                accentColor = ProteinEmerald,
                                onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.PROTEIN)) }
                            )
                            MacroProgressBar(
                                label = "Glucides",
                                current = state.totals.carbsG,
                                target = state.targets.carbsG,
                                unit = "g",
                                percentage = state.percentages.carbsPct,
                                accentColor = CarbsViolet,
                                onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.CARBS)) }
                            )
                            MacroProgressBar(
                                label = "Lipides",
                                current = state.totals.fatsG,
                                target = state.targets.fatsG,
                                unit = "g",
                                percentage = state.percentages.fatsPct,
                                accentColor = FatsAmber,
                                onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.FATS)) }
                            )
                            MacroProgressBar(
                                label = "Fibres",
                                current = state.totals.fiberG,
                                target = state.targets.fiberG,
                                unit = "g",
                                percentage = state.percentages.fiberPct,
                                accentColor = MicroTeal,
                                onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.FIBER)) }
                            )
                            MacroProgressBar(
                                label = "Eau pure",
                                current = state.totals.waterMl.toDouble(),
                                target = state.targets.waterMl.toDouble(),
                                unit = "ml",
                                percentage = state.percentages.waterPct,
                                accentColor = WaterCyan,
                                onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.WATER)) }
                            )
                        }

                        AnimatedVisibility(visible = showMicroDetails) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider()
                                Text(
                                    text = "Micronutriments (touchez une ligne pour voir quoi manger)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                MacroProgressBar(
                                    label = "Acides gras saturés (max)",
                                    current = state.totals.saturatedFatsG,
                                    target = state.targets.saturatedFatsMaxG,
                                    unit = "g",
                                    percentage = state.percentages.saturatedFatsPct,
                                    accentColor = FatsAmber,
                                    isMaxLimit = true
                                )
                                MacroProgressBar(
                                    label = "Sucres simples (max)",
                                    current = state.totals.sugarsG,
                                    target = state.targets.sugarsMaxG,
                                    unit = "g",
                                    percentage = state.percentages.sugarsPct,
                                    accentColor = CarbsViolet,
                                    isMaxLimit = true
                                )
                                MacroProgressBar(
                                    label = "Sel (max OMS)",
                                    current = state.totals.saltG,
                                    target = state.targets.saltMaxG,
                                    unit = "g",
                                    percentage = state.percentages.saltPct,
                                    accentColor = AlertRed,
                                    isMaxLimit = true
                                )
                                MacroProgressBar(
                                    label = "Calcium",
                                    current = state.totals.calciumMg,
                                    target = state.targets.calciumMg,
                                    unit = "mg",
                                    percentage = state.percentages.calciumPct,
                                    accentColor = WaterCyan,
                                    onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.CALCIUM)) }
                                )
                                MacroProgressBar(
                                    label = "Fer",
                                    current = state.totals.ironMg,
                                    target = state.targets.ironMg,
                                    unit = "mg",
                                    percentage = state.percentages.ironPct,
                                    accentColor = PulseOrange,
                                    onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.IRON)) }
                                )
                                MacroProgressBar(
                                    label = "Vitamine C",
                                    current = state.totals.vitaminCMg,
                                    target = state.targets.vitaminCMg,
                                    unit = "mg",
                                    percentage = state.percentages.vitaminCPct,
                                    accentColor = ProteinEmerald,
                                    onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.VITAMIN_C)) }
                                )
                                MacroProgressBar(
                                    label = "Potassium",
                                    current = state.totals.potassiumMg,
                                    target = state.targets.potassiumMg,
                                    unit = "mg",
                                    percentage = state.percentages.potassiumPct,
                                    accentColor = MicroTeal,
                                    onClick = { onAction(NutritionAction.OpenNutrientFocus(NutrientFocus.POTASSIUM)) }
                                )
                            }
                        }
                    }
                }

                item(key = "nut_quick_actions", contentType = "quick_actions") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "act_photo_meal") {
                            FilledTonalButton(
                                onClick = { onAction(NutritionAction.OpenMealPhotoScanner(MealSlot.DEJEUNER)) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = PulseOrange)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo repas", maxLines = 1, softWrap = false)
                            }
                        }
                        item(key = "act_copy_yesterday") {
                            OutlinedButton(
                                onClick = { onAction(NutritionAction.CopyYesterdayMeals(null)) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copier hier", maxLines = 1, softWrap = false)
                            }
                        }
                        item(key = "act_combos") {
                            FilledTonalButton(
                                onClick = { onAction(NutritionAction.OpenFoodPicker(MealSlot.DEJEUNER)) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Combos (${state.mealCombos.size})", maxLines = 1, softWrap = false)
                            }
                        }
                        item(key = "act_shopping") {
                            FilledTonalButton(
                                onClick = { showShoppingSheet = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Courses (${state.shoppingItems.size})", maxLines = 1, softWrap = false)
                            }
                        }
                        item(key = "act_fridge") {
                            FilledTonalButton(
                                onClick = { showFridgeSheet = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Kitchen, contentDescription = null, modifier = Modifier.size(16.dp), tint = PulseOrange)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Frigo (${state.fridgeItems.size})", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                if (state.macroSuggestions.isNotEmpty()) {
                    item(key = "nut_macro_gap", contentType = "macro_gap") {
                        MacroGapSuggestionsCard(
                            suggestions = state.macroSuggestions,
                            onAddSuggestion = { sug, slot ->
                                onAction(NutritionAction.LogGapSuggestion(sug, slot))
                            }
                        )
                    }
                }

                if (state.plannedLogs.isNotEmpty()) {
                    item(key = "nut_planned", contentType = "planned_meals") {
                        PlannedMealsCard(
                            plannedLogs = state.plannedLogs,
                            targets = state.targets,
                            onConfirmConsumed = { id -> onAction(NutritionAction.ConfirmPlannedMeal(id)) },
                            onDeletePlanned = { id -> onAction(NutritionAction.DeleteLogEntry(id)) }
                        )
                    }
                }

                items(
                    items = MealSlot.entries,
                    key = { it.name },
                    contentType = { "meal_slot" }
                ) { slot ->
                    val slotLogs = state.logsBySlot[slot].orEmpty()
                    val slotKcal = slotLogs.sumOf { it.nutrition.kcal }.roundToInt()
                    val (slotIcon, slotColor) = when (slot) {
                        MealSlot.PETIT_DEJEUNER -> Icons.Rounded.WbSunny to FatsAmber
                        MealSlot.DEJEUNER -> Icons.Rounded.Restaurant to PulseOrange
                        MealSlot.COLLATION -> Icons.Rounded.Cookie to CarbsViolet
                        MealSlot.DINER -> Icons.Rounded.NightsStay to MicroTeal
                        MealSlot.EAU -> Icons.Rounded.WaterDrop to WaterCyan
                        MealSlot.BOISSON -> Icons.Rounded.LocalDrink to CarbsViolet
                    }
                    val slotSubtitle = when {
                        slot == MealSlot.EAU -> {
                            "${NumberFormatters.formatMlOrCl(state.totals.waterMl)} / ${NumberFormatters.formatMlOrCl(state.targets.waterMl)} (${NumberFormatters.formatPercent(state.percentages.waterPct)})"
                        }
                        slotLogs.isEmpty() && slot == MealSlot.BOISSON -> "Aucune boisson (Coca, jus, café, lait...)"
                        slotLogs.isEmpty() -> "Aucun ajout"
                        slot == MealSlot.BOISSON -> {
                            val drinkCl = (slotLogs.sumOf { it.amountGramsOrMl } / 10.0).roundToInt()
                            "$drinkCl cl · $slotKcal kcal · ${slotLogs.size} boisson(s)"
                        }
                        else -> "$slotKcal kcal · ${slotLogs.size} élément(s)"
                    }
                    VitalCard(
                        modifier = Modifier.animateItem(),
                        borderColor = if (slotLogs.isNotEmpty() || (slot == MealSlot.EAU && state.totals.waterMl > 0)) {
                            slotColor.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(slotColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = slotIcon,
                                        contentDescription = null,
                                        tint = slotColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = slot.labelFr,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = slotSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (slotLogs.isNotEmpty() || (slot == MealSlot.EAU && state.totals.waterMl > 0)) {
                                            slotColor
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val isMealWithCombos = slot != MealSlot.BOISSON && slot != MealSlot.EAU
                                if (slotLogs.isNotEmpty() && isMealWithCombos) {
                                    IconButton(
                                        onClick = {
                                            comboNameInput = "${slot.labelFr} habituel"
                                            saveComboForSlot = slot
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.BookmarkAdd,
                                            contentDescription = "Enregistrer en combo",
                                            tint = WaterCyan
                                        )
                                    }
                                } else if (slotLogs.isEmpty() && isMealWithCombos) {
                                    TextButton(
                                        onClick = { onAction(NutritionAction.CopyYesterdayMeals(slot)) }
                                    ) {
                                        Text("Hier")
                                    }
                                }
                                TextButton(
                                    onClick = { onAction(NutritionAction.OpenFoodPicker(slot)) }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ajouter")
                                }
                            }
                        }

                        if (slot == MealSlot.EAU) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { onAction(NutritionAction.AddWater(250, null)) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("+25 cl robinet")
                                }
                                FilledTonalButton(
                                    onClick = { onAction(NutritionAction.AddWater(500, null)) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("+50 cl robinet")
                                }
                                OutlinedButton(
                                    onClick = { showBottleWaterDialog = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp), tint = WaterCyan)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bouteille...")
                                }
                            }
                        }

                        if (slotLogs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            slotLogs.forEach { entry ->
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                LoggedFoodRow(
                                    entry = entry,
                                    pct = NutritionCalculator.computeDailyPercentages(entry.nutrition, state.targets),
                                    onDelete = { onAction(NutritionAction.DeleteLogEntry(entry.id)) }
                                )
                            }
                        }
                    }
                }
            }

            var showOcrScannerOverlay by remember { mutableStateOf(false) }
            var ocrAppliedNutrition by remember { mutableStateOf<NutritionPer100?>(null) }

            when (val sheet = state.sheetState) {
                NutritionSheetState.None -> Unit
                is NutritionSheetState.ScanBarcode -> {
                    BarcodeScannerDialog(
                        onDismiss = { onAction(NutritionAction.OpenFoodPicker(sheet.defaultMealSlot)) },
                        onBarcodeScanned = { scannedCode ->
                            onAction(NutritionAction.LookupBarcode(scannedCode, sheet.defaultMealSlot))
                        }
                    )
                }
                is NutritionSheetState.ScanMealPhoto -> {
                    MealPhotoScannerDialog(
                        defaultSlot = sheet.defaultMealSlot,
                        allFoods = state.allFoods,
                        targets = state.targets,
                        isAnalyzing = state.isAnalyzingMealPhoto,
                        analysisResult = state.mealPhotoResult,
                        hasGeminiKey = state.hasGeminiKey,
                        onAnalyzeBitmap = { bmp -> onAction(NutritionAction.AnalyzeMealPhoto(bmp)) },
                        onSaveGeminiKey = { key -> onAction(NutritionAction.SaveGeminiVisionKey(key)) },
                        onConfirmItems = { items, chosenSlot ->
                            onAction(NutritionAction.ConfirmMealPhotoItems(items, chosenSlot))
                        },
                        onDismiss = { onAction(NutritionAction.CloseSheets) }
                    )
                }
                is NutritionSheetState.PickFood -> {
                    FoodPickerAndPortionSheet(
                        state = state,
                        defaultSlot = sheet.defaultMealSlot,
                        onAction = onAction,
                        launchBarcodeOnOpen = launchBarcodeOnOpen,
                        onBarcodeHandled = onBarcodeHandled
                    )
                }
                NutritionSheetState.CreateCustomFood -> {
                    if (showOcrScannerOverlay) {
                        NutritionOcrScannerDialog(
                            onDismiss = { showOcrScannerOverlay = false },
                            onApplyParsedNutrition = { parsed ->
                                ocrAppliedNutrition = parsed
                                showOcrScannerOverlay = false
                            }
                        )
                    } else {
                        CreateCustomFoodSheet(
                            initialBarcode = state.prefillCustomBarcode.orEmpty(),
                            ocrApplied = ocrAppliedNutrition,
                            onConsumeOcr = { ocrAppliedNutrition = null },
                            onLaunchOcrScanner = { showOcrScannerOverlay = true },
                            onDismiss = {
                                ocrAppliedNutrition = null
                                onAction(NutritionAction.CloseSheets)
                            },
                            onSave = {
                                ocrAppliedNutrition = null
                                onAction(NutritionAction.CreateCustomFood(it))
                            }
                        )
                    }
                }
            }

            if (showShoppingSheet) {
                ShoppingListBottomSheet(
                    items = state.shoppingItems,
                    exclusions = state.shoppingExclusions,
                    selectedDays = state.shoppingDaysAhead,
                    onDismiss = { showShoppingSheet = false },
                    onGenerate = { days, seed -> onAction(NutritionAction.GenerateShoppingList(days, seed)) },
                    onAddManual = { n, q -> onAction(NutritionAction.AddManualShoppingItem(n, q)) },
                    onToggleItem = { id, checked -> onAction(NutritionAction.ToggleShoppingItem(id, checked)) },
                    onClearChecked = { onAction(NutritionAction.ClearCheckedShopping) },
                    onDeleteItem = { id -> onAction(NutritionAction.DeleteShoppingItem(id)) },
                    onReplaceItem = { item -> onAction(NutritionAction.ReplaceShoppingItem(item)) },
                    onExcludeAndReplace = { item -> onAction(NutritionAction.ExcludeAndReplaceShoppingItem(item)) },
                    onUpdateQuantity = { id, qty -> onAction(NutritionAction.UpdateShoppingItemQuantity(id, qty)) },
                    onToggleExclusion = { term -> onAction(NutritionAction.ToggleShoppingExclusion(term)) },
                    onAddExclusion = { term -> onAction(NutritionAction.AddShoppingExclusion(term)) }
                )
            }

            if (showFridgeSheet) {
                FridgeRecipesBottomSheet(
                    pantryItems = state.fridgeItems,
                    recipes = state.fridgeRecipes,
                    allFoods = state.allFoods,
                    targets = state.targets,
                    onDismiss = { showFridgeSheet = false },
                    onAddPantryItem = { name, amount, isLiq ->
                        onAction(NutritionAction.AddFridgeIngredient(name, amount, isLiq))
                    },
                    onUpdatePantryAmount = { name, amt ->
                        onAction(NutritionAction.UpdateFridgeIngredientAmount(name, amt))
                    },
                    onRemovePantryItem = { onAction(NutritionAction.RemoveFridgeIngredient(it)) },
                    onClearPantry = { onAction(NutritionAction.ClearFridgeIngredients) },
                    onLogRecipe = { recipe, slot, mult, overrides ->
                        onAction(NutritionAction.LogFridgeRecipe(recipe, slot, mult, overrides))
                        showFridgeSheet = false
                    },
                    onAddMissingToShopping = { missing ->
                        onAction(NutritionAction.AddMissingRecipeItemsToShopping(missing))
                    }
                )
            }

            state.selectedNutrientFocus?.let { focus ->
                NutrientFocusBottomSheet(
                    focus = focus,
                    totals = state.totals,
                    targets = state.targets,
                    suggestions = state.nutrientSuggestions,
                    onDismiss = { onAction(NutritionAction.CloseNutrientFocus) },
                    onQuickAdd = { sug, slot -> onAction(NutritionAction.LogGapSuggestion(sug, slot)) },
                    onCustomizeFood = { food, slot ->
                        onAction(NutritionAction.OpenFoodPicker(slot))
                        onAction(NutritionAction.SelectFoodForDraft(food, slot))
                    }
                )
            }

            if (showBottleWaterDialog) {
                BottleWaterDialog(
                    onDismiss = { showBottleWaterDialog = false },
                    onConfirm = { ml, bottleName ->
                        onAction(NutritionAction.AddWater(deltaMl = ml, bottleName = bottleName))
                        showBottleWaterDialog = false
                    }
                )
            }
        }
    }
}

@Composable
private fun LoggedFoodRow(
    entry: FoodLogEntry,
    pct: com.vitalpulse.app.domain.model.DailyPercentages,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (entry.brandSnapshot.isNotBlank()) {
                    "${entry.foodNameSnapshot} · ${entry.brandSnapshot}"
                } else entry.foodNameSnapshot,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${entry.quantityLabel} · ${entry.nutrition.kcal.roundToInt()} kcal (${NumberFormatters.formatPercent(pct.kcalPct)} du jour)",
                style = MaterialTheme.typography.bodySmall,
                color = PulseOrange
            )
            Text(
                text = "P ${NumberFormatters.formatClean(entry.nutrition.proteinG)}g (${NumberFormatters.formatPercent(pct.proteinPct)}) · " +
                    "G ${NumberFormatters.formatClean(entry.nutrition.carbsG)}g (${NumberFormatters.formatPercent(pct.carbsPct)}) · " +
                    "L ${NumberFormatters.formatClean(entry.nutrition.fatsG)}g (${NumberFormatters.formatPercent(pct.fatsPct)})" +
                    if (entry.nutrition.calciumMg >= 25.0) " · Ca ${NumberFormatters.formatPercent(pct.calciumPct)}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Supprimer l'aliment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FoodPickerAndPortionSheet(
    state: NutritionUiState,
    defaultSlot: MealSlot,
    onAction: (NutritionAction) -> Unit,
    launchBarcodeOnOpen: Boolean = false,
    onBarcodeHandled: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var barcodeInput by remember { mutableStateOf("") }
    var showBarcodeRow by remember { mutableStateOf(false) }
    var pickerTab by remember { mutableIntStateOf(0) }
    var localQuery by rememberSaveable { mutableStateOf(state.searchQuery) }

    LaunchedEffect(launchBarcodeOnOpen) {
        if (launchBarcodeOnOpen) {
            onBarcodeHandled()
            onAction(NutritionAction.OpenBarcodeScanner(defaultSlot))
        }
    }

    ModalBottomSheet(
        onDismissRequest = { onAction(NutritionAction.CloseSheets) },
        sheetState = sheetState
    ) {
        val draft = state.draftSelection
        if (draft == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.90f)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aliments, marques & combos",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onAction(NutritionAction.OpenMealPhotoScanner(defaultSlot)) }) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = "Photo d'assiette",
                                tint = ProteinEmerald
                            )
                        }
                        IconButton(onClick = { onAction(NutritionAction.OpenBarcodeScanner(defaultSlot)) }) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = "Scanner le code-barres par caméra",
                                tint = PulseOrange
                            )
                        }
                        IconButton(onClick = { showBarcodeRow = !showBarcodeRow }) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Saisir code-barres EAN")
                        }
                        TextButton(onClick = { onAction(NutritionAction.OpenCreateCustomFood()) }) {
                            Text("+ Perso")
                        }
                        IconButton(onClick = { onAction(NutritionAction.CloseSheets) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                        }
                    }
                }

                TabRow(selectedTabIndex = pickerTab) {
                    Tab(
                        selected = pickerTab == 0,
                        onClick = { pickerTab = 0 },
                        text = { Text("Aliments & Marques") }
                    )
                    Tab(
                        selected = pickerTab == 1,
                        onClick = { pickerTab = 1 },
                        text = { Text("Combos (${state.mealCombos.size})") }
                    )
                }

                if (pickerTab == 1) {
                    MealCombosPickerList(
                        combos = state.mealCombos,
                        defaultSlot = defaultSlot,
                        targets = state.targets,
                        onSelectCombo = { combo -> onAction(NutritionAction.LogMealCombo(combo, defaultSlot)) },
                        onDeleteCombo = { comboId -> onAction(NutritionAction.DeleteMealCombo(comboId)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .nestedScroll(consumeSheetDrag)
                    )
                } else {
                    AnimatedVisibility(visible = showBarcodeRow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = barcodeInput,
                                onValueChange = { barcodeInput = it },
                                label = { Text("Code-barres EAN (ex 3154230801234)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                enabled = barcodeInput.isNotBlank() && !state.isSearchingRemote,
                                onClick = { onAction(NutritionAction.LookupBarcode(barcodeInput)) }
                            ) {
                                Text("OK")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = localQuery,
                        onValueChange = {
                            localQuery = it
                            onAction(NutritionAction.SetSearchQuery(it))
                        },
                        label = { Text("Produit, marque ou magasin (Lidl, Carrefour, Aldi…)") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (localQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        localQuery = ""
                                        onAction(NutritionAction.SetSearchQuery(""))
                                    }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Effacer la recherche")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onAction(NutritionAction.SearchOpenFoodFacts) }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onAction(NutritionAction.SearchOpenFoodFacts) },
                            enabled = !state.isSearchingRemote,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isSearchingRemote) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Recherche OpenFoodFacts...")
                            } else {
                                Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Chercher en ligne", maxLines = 1)
                            }
                        }
                        FilledTonalButton(onClick = { onAction(NutritionAction.OpenBarcodeScanner(defaultSlot)) }) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scanner")
                        }
                    }

                    if (!state.remoteError.isNullOrBlank()) {
                        Text(
                            text = state.remoteError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        if (!state.prefillCustomBarcode.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    onAction(NutritionAction.OpenCreateCustomFood(state.prefillCustomBarcode))
                                }
                            ) {
                                Text("Créer ce produit (${state.prefillCustomBarcode})")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "all", contentType = "cat_chip") {
                            FilterChip(
                                selected = state.selectedCategory == null,
                                onClick = { onAction(NutritionAction.SelectCategory(null)) },
                                label = { Text("Tout") }
                            )
                        }
                        items(
                            items = FoodCategory.entries,
                            key = { it.name },
                            contentType = { "cat_chip" }
                        ) { cat ->
                            FilterChip(
                                selected = state.selectedCategory == cat,
                                onClick = { onAction(NutritionAction.SelectCategory(cat)) },
                                label = { Text(cat.labelFr) }
                            )
                        }
                    }

                    val filteredLocal = state.filteredLocalFoods

                    Text(
                        text = "${state.allFoods.size} produits enregistrés (${filteredLocal.size} affichés)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .nestedScroll(consumeSheetDrag),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        if (state.remoteResults.isNotEmpty()) {
                            item(key = "remote_hdr", contentType = "header") {
                                Text(
                                    text = "Résultats en ligne OpenFoodFacts",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WaterCyan,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                            items(
                                items = state.remoteResults,
                                key = { "off_${it.externalKey ?: it.name}_${it.brand}" },
                                contentType = { "food_row" }
                            ) { food ->
                                FoodResultRow(
                                    food = food,
                                    onSelect = { onAction(NutritionAction.SelectFoodForDraft(food, defaultSlot)) },
                                    onToggleFav = {}
                                )
                            }
                        }

                        items(
                            items = filteredLocal,
                            key = { it.id },
                            contentType = { "food_row" }
                        ) { food ->
                            FoodResultRow(
                                food = food,
                                onSelect = { onAction(NutritionAction.SelectFoodForDraft(food, defaultSlot)) },
                                onToggleFav = { onAction(NutritionAction.ToggleFavorite(food)) }
                            )
                        }
                    }
                }
            }
        } else {
            FoodPortionCalculatorContent(
                draft = draft,
                state = state,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun MealCombosPickerList(
    combos: List<MealCombo>,
    defaultSlot: MealSlot,
    targets: com.vitalpulse.app.domain.model.DailyTargets,
    onSelectCombo: (MealCombo) -> Unit,
    onDeleteCombo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (combos.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Aucun combo enregistré", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Appuyez sur l'icône signet d'un repas rempli dans Nutrition pour le sauvegarder comme combo réutilisable.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        items(combos, key = { it.id }) { combo ->
            val totals = remember(combo) { MealComboCalculator.computeComboTotals(combo) }
            val pcts = remember(totals, targets) { NutritionCalculator.computeDailyPercentages(totals, targets) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(combo.name, style = MaterialTheme.typography.titleMedium)
                            if (combo.description.isNotBlank()) {
                                Text(
                                    combo.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteCombo(combo.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer ce combo")
                        }
                    }
                    Text(
                        text = combo.ingredients.joinToString(" + ") { "${it.foodName} (${it.quantityLabel})" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${totals.kcal.roundToInt()} kcal (${NumberFormatters.formatPercent(pcts.kcalPct)}) · " +
                            "P ${NumberFormatters.formatClean(totals.proteinG)}g · " +
                            "G ${NumberFormatters.formatClean(totals.carbsG)}g · " +
                            "L ${NumberFormatters.formatClean(totals.fatsG)}g",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProteinEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = { onSelectCombo(combo) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ajouter tout dans ${defaultSlot.labelFr}")
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodResultRow(
    food: FoodItem,
    onSelect: () -> Unit,
    onToggleFav: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onSelect)
        ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = food.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (food.brand.isNotBlank()) append("${food.brand} · ")
                        append("${food.per100.kcal.roundToInt()} kcal/100${if (food.isLiquid) "ml" else "g"}")
                        append(" · ${food.defaultServingName}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (food.id > 0L) {
                IconButton(onClick = onToggleFav) {
                    Icon(
                        imageVector = if (food.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favori",
                        tint = if (food.isFavorite) FatsAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodPortionCalculatorContent(
    draft: FoodDraftSelection,
    state: NutritionUiState,
    onAction: (NutritionAction) -> Unit
) {
    val preview = state.impactPreview
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .nestedScroll(consumeSheetDrag)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onAction(NutritionAction.ClearDraft) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour à la recherche")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.food.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (draft.food.brand.isNotBlank()) {
                    Text(
                        text = draft.food.brand,
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseOrange
                    )
                }
            }
            IconButton(onClick = { onAction(NutritionAction.CloseSheets) }) {
                Icon(Icons.Rounded.Close, contentDescription = "Fermer")
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MealSlot.entries.forEach { slot ->
                FilterChip(
                    selected = draft.mealSlot == slot,
                    onClick = { onAction(NutritionAction.UpdateDraftMealSlot(slot)) },
                    label = { Text(slot.labelFr) }
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val units = if (draft.food.isLiquid) {
                listOf(QuantityInputUnit.CENTILITERS, QuantityInputUnit.GRAMS_OR_ML, QuantityInputUnit.PORTION)
            } else {
                listOf(QuantityInputUnit.PORTION, QuantityInputUnit.GRAMS_OR_ML)
            }
            units.forEach { u ->
                FilterChip(
                    selected = draft.inputUnit == u,
                    onClick = { onAction(NutritionAction.UpdateDraftQuantity(draft.quantityText, u)) },
                    label = { Text(u.labelFr) }
                )
            }
        }

        OutlinedTextField(
            value = draft.quantityText,
            onValueChange = { onAction(NutritionAction.UpdateDraftQuantity(it)) },
            label = {
                Text(
                    when (draft.inputUnit) {
                        QuantityInputUnit.PORTION -> "Nombre (${draft.food.defaultServingName})"
                        QuantityInputUnit.CENTILITERS -> "Volume en cl (ex : 30)"
                        QuantityInputUnit.GRAMS_OR_ML -> "Quantité en ${if (draft.food.isLiquid) "ml" else "g"}"
                    }
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val quickPresets = when (draft.inputUnit) {
            QuantityInputUnit.PORTION -> listOf("0.5", "1", "2", "3")
            QuantityInputUnit.CENTILITERS -> listOf("15", "20", "25", "30", "50")
            QuantityInputUnit.GRAMS_OR_ML -> listOf("50", "100", "150", "200", "300")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickPresets.forEach { p ->
                val suffix = when (draft.inputUnit) {
                    QuantityInputUnit.PORTION -> "×"
                    QuantityInputUnit.CENTILITERS -> " cl"
                    QuantityInputUnit.GRAMS_OR_ML -> if (draft.food.isLiquid) " ml" else " g"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAction(NutritionAction.UpdateDraftQuantity(p)) }
                ) {
                    Text(
                        text = "$p$suffix",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (preview != null) {
            val add = preview.addedNutrition
            val addPct = preview.addedPct
            val projPct = preview.projectedPct
            VitalCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                borderColor = PulseOrange.copy(alpha = 0.45f)
            ) {
                Text(
                    text = "Apport calculé (${draft.displayLabel} · ${NumberFormatters.formatClean(draft.computedAmountGramsOrMl)} ${if (draft.food.isLiquid) "ml" else "g"})",
                    style = MaterialTheme.typography.titleSmall,
                    color = PulseOrange
                )
                Spacer(modifier = Modifier.height(8.dp))
                ImpactRow("Énergie", "${add.kcal.roundToInt()} kcal", addPct.kcalPct, projPct.kcalPct)
                ImpactRow("Protéines", "${NumberFormatters.formatClean(add.proteinG)} g", addPct.proteinPct, projPct.proteinPct)
                ImpactRow("Glucides", "${NumberFormatters.formatClean(add.carbsG)} g", addPct.carbsPct, projPct.carbsPct)
                ImpactRow("dont Sucres", "${NumberFormatters.formatClean(add.sugarsG)} g", addPct.sugarsPct, projPct.sugarsPct)
                ImpactRow("Lipides", "${NumberFormatters.formatClean(add.fatsG)} g", addPct.fatsPct, projPct.fatsPct)
                ImpactRow("dont Saturés", "${NumberFormatters.formatClean(add.saturatedFatsG)} g", addPct.saturatedFatsPct, projPct.saturatedFatsPct)
                ImpactRow("Fibres", "${NumberFormatters.formatClean(add.fiberG)} g", addPct.fiberPct, projPct.fiberPct)
                ImpactRow("Sel", "${NumberFormatters.formatClean(add.saltG, 2)} g", addPct.saltPct, projPct.saltPct)
                if (add.calciumMg > 1.0) {
                    ImpactRow("Calcium", "${add.calciumMg.roundToInt()} mg", addPct.calciumPct, projPct.calciumPct)
                }
                if (add.ironMg > 0.05) {
                    ImpactRow("Fer", "${NumberFormatters.formatClean(add.ironMg, 2)} mg", addPct.ironPct, projPct.ironPct)
                }
                if (add.vitaminCMg > 0.5) {
                    ImpactRow("Vitamine C", "${NumberFormatters.formatClean(add.vitaminCMg)} mg", addPct.vitaminCPct, projPct.vitaminCPct)
                }
                if (add.potassiumMg > 10.0) {
                    ImpactRow("Potassium", "${add.potassiumMg.roundToInt()} mg", addPct.potassiumPct, projPct.potassiumPct)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Planifier sans compter aujourd'hui", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Sert à préparer le planning & la liste de courses",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = draft.isPlanned,
                onCheckedChange = { onAction(NutritionAction.ToggleDraftPlanned(it)) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lier aussi en tâche To-Do aujourd'hui", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Synchronise cet aliment dans l'onglet Aujourd'hui",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = draft.alsoCreateTodoTask,
                onCheckedChange = { onAction(NutritionAction.ToggleDraftAlsoCreateTask(it)) }
            )
        }

        Button(
            onClick = { onAction(NutritionAction.ConfirmAddDraft) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(if (draft.isPlanned) "Planifier ce repas" else "Ajouter au journal Nutrition")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ImpactRow(
    label: String,
    amountText: String,
    addedPct: Double,
    projectedTotalPct: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amountText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "+${NumberFormatters.formatPercent(addedPct)} → ${NumberFormatters.formatPercent(projectedTotalPct)}/j",
            style = MaterialTheme.typography.labelSmall,
            color = WaterCyan
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCustomFoodSheet(
    initialBarcode: String = "",
    ocrApplied: NutritionPer100? = null,
    onConsumeOcr: () -> Unit = {},
    onLaunchOcrScanner: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (FoodItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcodeText by remember(initialBarcode) { mutableStateOf(initialBarcode) }
    var isLiquid by remember { mutableStateOf(false) }
    var servingName by remember { mutableStateOf("1 portion (100 g)") }
    var servingAmt by remember { mutableStateOf("100") }
    var kcal by remember { mutableStateOf("250") }
    var prot by remember { mutableStateOf("12") }
    var carbs by remember { mutableStateOf("20") }
    var fats by remember { mutableStateOf("12") }
    var fiber by remember { mutableStateOf("2") }
    var salt by remember { mutableStateOf("1.0") }

    LaunchedEffect(ocrApplied) {
        if (ocrApplied != null) {
            if (ocrApplied.kcal > 0.0) kcal = NumberFormatters.formatClean(ocrApplied.kcal)
            if (ocrApplied.proteinG > 0.0) prot = NumberFormatters.formatClean(ocrApplied.proteinG)
            if (ocrApplied.carbsG > 0.0) carbs = NumberFormatters.formatClean(ocrApplied.carbsG)
            if (ocrApplied.fatsG > 0.0) fats = NumberFormatters.formatClean(ocrApplied.fatsG)
            if (ocrApplied.fiberG > 0.0) fiber = NumberFormatters.formatClean(ocrApplied.fiberG)
            if (ocrApplied.saltG > 0.0) salt = NumberFormatters.formatClean(ocrApplied.saltG, 2)
            onConsumeOcr()
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Créer un aliment / marque",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = onLaunchOcrScanner) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lire étiquette")
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom de l'aliment") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = brand,
                onValueChange = { brand = it },
                label = { Text("Marque (optionnel)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Est une boisson (ml / cl) ?")
                Switch(checked = isLiquid, onCheckedChange = { isLiquid = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = servingName,
                    onValueChange = { servingName = it },
                    label = { Text("Nom portion") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = servingAmt,
                    onValueChange = { servingAmt = it },
                    label = { Text("Poids/Vol (g/ml)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Text("Valeurs pour 100 g / 100 ml", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("kcal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = prot,
                    onValueChange = { prot = it },
                    label = { Text("Prot (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = carbs,
                    onValueChange = { carbs = it },
                    label = { Text("Gluc (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fats,
                    onValueChange = { fats = it },
                    label = { Text("Lip (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fiber,
                    onValueChange = { fiber = it },
                    label = { Text("Fibres (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = salt,
                    onValueChange = { salt = it },
                    label = { Text("Sel (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        fun num(s: String) = s.replace(',', '.').toDoubleOrNull() ?: 0.0
                        onSave(
                            FoodItem(
                                name = name.trim(),
                                brand = brand.trim(),
                                barcode = barcodeText.trim().takeIf { it.isNotBlank() },
                                category = FoodCategory.PERSO,
                                isLiquid = isLiquid,
                                defaultServingName = servingName.ifBlank { "1 portion" },
                                defaultServingAmount = num(servingAmt).coerceAtLeast(1.0),
                                hydrationContributionFactor = if (isLiquid) 0.9 else 0.0,
                                per100 = NutritionPer100(
                                    kcal = num(kcal),
                                    proteinG = num(prot),
                                    carbsG = num(carbs),
                                    fatsG = num(fats),
                                    fiberG = num(fiber),
                                    saltG = num(salt)
                                ),
                                isFavorite = true,
                                source = FoodSource.CUSTOM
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

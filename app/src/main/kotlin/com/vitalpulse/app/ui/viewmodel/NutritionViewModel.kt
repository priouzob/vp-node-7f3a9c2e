package com.vitalpulse.app.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.health.HealthConnectManager
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.VitalPulseExtrasRepository
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.data.vision.MealPhotoAnalysisResult
import com.vitalpulse.app.data.vision.MealPhotoAnalyzer
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.FridgeRecipeEngine
import com.vitalpulse.app.domain.calculator.FridgeRecipeSuggestion
import com.vitalpulse.app.domain.calculator.MacroGapSuggester
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.sumStrictWaterNutrition
import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.FoodSource
import com.vitalpulse.app.domain.model.FridgePantryItem
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutrientFocus
import com.vitalpulse.app.domain.model.NutrientImpactPreview
import com.vitalpulse.app.domain.model.NutritionPer100
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

enum class QuantityInputUnit(val labelFr: String) {
    PORTION("Portions / Unités"),
    GRAMS_OR_ML("g / ml"),
    CENTILITERS("cl")
}

data class FoodDraftSelection(
    val food: FoodItem,
    val mealSlot: MealSlot,
    val inputUnit: QuantityInputUnit,
    val quantityText: String,
    val isPlanned: Boolean = false,
    val alsoCreateTodoTask: Boolean = false
) {
    val computedAmountGramsOrMl: Double
        get() {
            val qty = quantityText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            return when (inputUnit) {
                QuantityInputUnit.PORTION -> qty * food.defaultServingAmount
                QuantityInputUnit.GRAMS_OR_ML -> qty
                QuantityInputUnit.CENTILITERS -> qty * 10.0
            }
        }

    val displayLabel: String
        get() {
            val qty = quantityText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            return when (inputUnit) {
                QuantityInputUnit.PORTION -> "${NumberFormatters.formatClean(qty)} × ${food.defaultServingName}"
                QuantityInputUnit.GRAMS_OR_ML -> "${NumberFormatters.formatClean(qty)} ${if (food.isLiquid) "ml" else "g"}"
                QuantityInputUnit.CENTILITERS -> "${NumberFormatters.formatClean(qty)} cl"
            }
        }
}

sealed interface NutritionSheetState {
    data object None : NutritionSheetState
    data class PickFood(val defaultMealSlot: MealSlot) : NutritionSheetState
    data class ScanBarcode(val defaultMealSlot: MealSlot) : NutritionSheetState
    data class ScanMealPhoto(val defaultMealSlot: MealSlot) : NutritionSheetState
    data object CreateCustomFood : NutritionSheetState
}

data class NutritionUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    val logs: List<FoodLogEntry> = emptyList(),
    val plannedLogs: List<FoodLogEntry> = emptyList(),
    val totals: NutritionTotals = NutritionTotals(),
    val percentages: DailyPercentages = DailyPercentages(),
    val allFoods: List<FoodItem> = emptyList(),
    val mealCombos: List<MealCombo> = emptyList(),
    val macroSuggestions: List<MacroGapSuggestion> = emptyList(),
    val selectedNutrientFocus: NutrientFocus? = null,
    val nutrientSuggestions: List<MacroGapSuggestion> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val shoppingExclusions: List<String> = emptyList(),
    val shoppingDaysAhead: Int = 7,
    val fridgeItems: List<FridgePantryItem> = emptyList(),
    val fridgeRecipes: List<FridgeRecipeSuggestion> = emptyList(),
    val isRestDay: Boolean = false,
    val restDayCyclingActive: Boolean = false,
    val healthActivity: HealthDailyActivity = HealthDailyActivity(),
    val searchQuery: String = "",
    val selectedCategory: FoodCategory? = null,
    val remoteResults: List<FoodItem> = emptyList(),
    val isSearchingRemote: Boolean = false,
    val remoteError: String? = null,
    val prefillCustomBarcode: String? = null,
    val sheetState: NutritionSheetState = NutritionSheetState.None,
    val draftSelection: FoodDraftSelection? = null,
    val impactPreview: NutrientImpactPreview? = null,
    val isAnalyzingMealPhoto: Boolean = false,
    val mealPhotoResult: MealPhotoAnalysisResult? = null,
    val hasGeminiKey: Boolean = false,
    val precomputedFilteredLocalFoods: List<FoodItem>? = null
) {
    val filteredLocalFoods: List<FoodItem>
        get() = precomputedFilteredLocalFoods ?: FoodSearchMatcher.filterAndRank(
            foods = allFoods,
            query = searchQuery,
            selectedCategory = selectedCategory
        )

    val logsBySlot: Map<MealSlot, List<FoodLogEntry>>
        get() = MealSlot.entries.associateWith { slot -> logs.filter { it.mealSlot == slot } }
}

sealed interface NutritionAction {
    data class SelectDate(val date: LocalDate) : NutritionAction
    data class SetSearchQuery(val query: String) : NutritionAction
    data class SelectCategory(val category: FoodCategory?) : NutritionAction
    data object SearchOpenFoodFacts : NutritionAction
    data class LookupBarcode(val barcode: String, val preferredSlot: MealSlot? = null) : NutritionAction
    data class OpenFoodPicker(val mealSlot: MealSlot) : NutritionAction
    data class OpenBarcodeScanner(val mealSlot: MealSlot) : NutritionAction
    data class OpenMealPhotoScanner(val mealSlot: MealSlot) : NutritionAction
    data class AnalyzeMealPhoto(val bitmap: Bitmap) : NutritionAction
    data class ConfirmMealPhotoItems(val items: List<Pair<FoodItem, Double>>, val mealSlot: MealSlot) : NutritionAction
    data class SaveGeminiVisionKey(val apiKey: String) : NutritionAction
    data class OpenCreateCustomFood(val prefillBarcode: String? = null) : NutritionAction
    data object CloseSheets : NutritionAction
    data class SelectFoodForDraft(val food: FoodItem, val mealSlot: MealSlot) : NutritionAction
    data class UpdateDraftQuantity(val quantityText: String, val unit: QuantityInputUnit? = null) : NutritionAction
    data class UpdateDraftMealSlot(val mealSlot: MealSlot) : NutritionAction
    data object ClearDraft : NutritionAction
    data object ConfirmAddDraft : NutritionAction
    data class ToggleFavorite(val food: FoodItem) : NutritionAction
    data class DeleteLogEntry(val entryId: Long) : NutritionAction
    data class CreateCustomFood(val food: FoodItem) : NutritionAction
    data class CopyYesterdayMeals(val slotFilter: MealSlot? = null) : NutritionAction
    data class LogMealCombo(val combo: MealCombo, val mealSlot: MealSlot) : NutritionAction
    data class SaveSlotAsCombo(val mealSlot: MealSlot, val comboName: String) : NutritionAction
    data class DeleteMealCombo(val comboId: Long) : NutritionAction
    data class ToggleDraftPlanned(val isPlanned: Boolean) : NutritionAction
    data class ToggleDraftAlsoCreateTask(val alsoCreate: Boolean) : NutritionAction
    data class ConfirmPlannedMeal(val entryId: Long) : NutritionAction
    data class LogGapSuggestion(val suggestion: MacroGapSuggestion, val mealSlot: MealSlot) : NutritionAction
    data class GenerateShoppingList(val daysAhead: Int = 7, val variationSeed: Long = System.currentTimeMillis()) : NutritionAction
    data class AddManualShoppingItem(val name: String, val quantityText: String) : NutritionAction
    data class ToggleShoppingItem(val id: Long, val checked: Boolean) : NutritionAction
    data object ClearCheckedShopping : NutritionAction
    data class DeleteShoppingItem(val id: Long) : NutritionAction
    data class ReplaceShoppingItem(val item: ShoppingItem) : NutritionAction
    data class ExcludeAndReplaceShoppingItem(val item: ShoppingItem) : NutritionAction
    data class UpdateShoppingItemQuantity(val id: Long, val newQtyText: String) : NutritionAction
    data class ToggleShoppingExclusion(val term: String) : NutritionAction
    data class AddShoppingExclusion(val term: String) : NutritionAction
    data class OpenNutrientFocus(val focus: NutrientFocus) : NutritionAction
    data object CloseNutrientFocus : NutritionAction
    data class AddFridgeIngredient(
        val name: String,
        val amountGramsOrMl: Double? = null,
        val isLiquid: Boolean = false
    ) : NutritionAction
    data class UpdateFridgeIngredientAmount(val name: String, val amountGramsOrMl: Double) : NutritionAction
    data class RemoveFridgeIngredient(val name: String) : NutritionAction
    data object ClearFridgeIngredients : NutritionAction
    data class LogFridgeRecipe(
        val recipe: FridgeRecipeSuggestion,
        val slot: MealSlot,
        val portionMultiplier: Double = 1.0,
        val ingredientOverrides: Map<Int, Double> = emptyMap()
    ) : NutritionAction
    data class AddMissingRecipeItemsToShopping(val names: List<String>) : NutritionAction
    data class AddWater(val deltaMl: Int, val bottleName: String? = null) : NutritionAction
    data object RefreshOnResume : NutritionAction
}

sealed interface NutritionEvent {
    data class ShowMessage(val message: String) : NutritionEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NutritionViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val extrasRepository: VitalPulseExtrasRepository,
    private val configStore: SecureUpdaterConfigStore,
    private val mealPhotoAnalyzer: MealPhotoAnalyzer,
    private val healthConnectManager: HealthConnectManager
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private var lastAutoToday: LocalDate = _selectedDate.value
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<FoodCategory?>(null)
    private val _remoteResults = MutableStateFlow<List<FoodItem>>(emptyList())
    private val _isSearchingRemote = MutableStateFlow(false)
    private val _remoteError = MutableStateFlow<String?>(null)
    private val _prefillCustomBarcode = MutableStateFlow<String?>(null)
    private val _sheetState = MutableStateFlow<NutritionSheetState>(NutritionSheetState.None)
    private val _draftSelection = MutableStateFlow<FoodDraftSelection?>(null)
    private val _selectedNutrientFocus = MutableStateFlow<NutrientFocus?>(null)
    private val _shoppingDaysAhead = MutableStateFlow(7)
    private val _isAnalyzingMealPhoto = MutableStateFlow(false)
    private val _mealPhotoResult = MutableStateFlow<MealPhotoAnalysisResult?>(null)
    private var autoSearchJob: Job? = null

    private val _events = Channel<NutritionEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val logsFlow = _selectedDate.flatMapLatest { date ->
        repository.observeLogsForDate(date)
    }

    private val overrideFlow = _selectedDate.flatMapLatest { date ->
        repository.observeDayOverride(date)
    }

    private val healthCombinedFlow = combine(
        configStore.healthDailyMap,
        configStore.healthActivity
    ) { map, meta -> map to meta }

    private val extrasFlow = combine(
        overrideFlow,
        extrasRepository.observeShoppingItems(),
        healthCombinedFlow,
        configStore.shoppingExclusions,
        _shoppingDaysAhead
    ) { dayOverride, shopping, (healthMap, healthMeta), exclusions, shoppingDays ->
        NutritionExtrasBundle(
            isRestDay = dayOverride?.isRestDay == true,
            shoppingItems = shopping,
            healthMap = healthMap,
            healthMeta = healthMeta,
            shoppingExclusions = exclusions,
            shoppingDaysAhead = shoppingDays
        )
    }

    private val dataFlow = combine(
        _selectedDate,
        repository.observeProfile(),
        logsFlow,
        repository.observeAllFoods(),
        repository.observeMealCombos()
    ) { date, profile, logs, foods, combos ->
        NutritionDataBundle(date, profile, logs, foods, combos)
    }

    private val summaryInputsFlow = combine(
        _selectedNutrientFocus,
        configStore.fridgePantryItems,
        configStore.workoutLogs
    ) { nutrientFocus, fridge, workoutLogs ->
        SummaryExtraInputs(nutrientFocus, fridge, workoutLogs)
    }

    private val nutritionSummaryFlow = combine(
        dataFlow,
        extrasFlow,
        summaryInputsFlow
    ) { data, extras, inputs ->
        val date = data.date
        val profile = data.profile
        val consumedLogs = data.logs.filter { !it.isPlanned }
        val plannedLogs = data.logs.filter { it.isPlanned }
        val foods = data.foods
        val combos = data.combos

        val dayHealth = configStore.resolveHealthForDate(
            map = extras.healthMap,
            fallbackMeta = extras.healthMeta,
            date = date,
            today = LocalDate.now()
        )
        val workoutKcalForDate = inputs.workoutLogs
            .filter { it.dateEpochDay == date.toEpochDay() }
            .sumOf { it.estimatedKcalBurned }
        val effectiveExtraKcal = dayHealth.activeKcal +
            if (dayHealth.activeKcal == 0) workoutKcalForDate else 0

        val targets = NutritionCalculator.calculateDailyTargets(
            profile = profile,
            isRestDay = extras.isRestDay,
            extraActiveKcal = effectiveExtraKcal
        )
        val totals = consumedLogs.sumStrictWaterNutrition()
        val pcts = NutritionCalculator.computeDailyPercentages(totals, targets)
        val suggestions = MacroGapSuggester.suggestOptions(
            targets = targets,
            currentTotals = totals,
            foods = foods,
            combos = combos,
            limit = 3,
            exclusions = extras.shoppingExclusions
        )
        val focusSuggestions = inputs.nutrientFocus?.let { focus ->
            MacroGapSuggester.suggestForNutrient(
                focus = focus,
                targets = targets,
                currentTotals = totals,
                foods = foods,
                limit = 15,
                exclusions = extras.shoppingExclusions
            )
        } ?: emptyList()

        val fridgeRecipes = if (inputs.fridgeItems.isNotEmpty()) {
            FridgeRecipeEngine.suggestRecipesFromPantry(
                pantryItems = inputs.fridgeItems,
                allFoods = foods,
                profile = profile,
                targets = targets,
                exclusions = extras.shoppingExclusions
            )
        } else {
            emptyList()
        }

        ComputedNutritionSummary(
            selectedDate = date,
            profile = profile,
            targets = targets,
            consumedLogs = consumedLogs,
            plannedLogs = plannedLogs,
            totals = totals,
            percentages = pcts,
            allFoods = foods,
            mealCombos = combos,
            macroSuggestions = suggestions,
            selectedNutrientFocus = inputs.nutrientFocus,
            nutrientSuggestions = focusSuggestions,
            extras = extras,
            healthActivity = dayHealth,
            fridgeItems = inputs.fridgeItems,
            fridgeRecipes = fridgeRecipes
        )
    }.flowOn(Dispatchers.Default)

    private val searchFlow = combine(
        _searchQuery,
        _selectedCategory,
        _remoteResults,
        _isSearchingRemote,
        _remoteError
    ) { query, cat, remote, searching, err ->
        SearchBundle(query, cat, remote, searching, err)
    }

    private val filteredSearchFlow = combine(
        searchFlow,
        repository.observeAllFoods()
    ) { search, foods ->
        val filteredLocal = FoodSearchMatcher.filterAndRank(
            foods = foods,
            query = search.query,
            selectedCategory = search.category,
            maxResults = 120
        )
        ComputedSearchState(search = search, filteredLocalFoods = filteredLocal)
    }.flowOn(Dispatchers.Default)

    private val photoFlow = combine(
        _isAnalyzingMealPhoto,
        _mealPhotoResult,
        configStore.hasGeminiKey
    ) { analyzing, photoRes, hasKey ->
        MealPhotoBundle(analyzing, photoRes, hasKey)
    }

    private val sheetAndPrefillFlow = combine(
        _sheetState,
        _draftSelection,
        _prefillCustomBarcode,
        photoFlow
    ) { sheet, draft, barcode, photo ->
        UiOverlayBundle(
            sheet = sheet,
            draft = draft,
            prefillBarcode = barcode,
            photo = photo
        )
    }

    val uiState: StateFlow<NutritionUiState> = combine(
        nutritionSummaryFlow,
        filteredSearchFlow,
        sheetAndPrefillFlow
    ) { summary, searchState, overlay ->
        val impact = overlay.draft?.let { draft ->
            NutritionCalculator.computeImpactPreview(
                currentToday = summary.totals,
                food = draft.food,
                amountGramsOrMl = draft.computedAmountGramsOrMl,
                targets = summary.targets
            )
        }

        NutritionUiState(
            selectedDate = summary.selectedDate,
            targets = summary.targets,
            logs = summary.consumedLogs,
            plannedLogs = summary.plannedLogs,
            totals = summary.totals,
            percentages = summary.percentages,
            allFoods = summary.allFoods,
            mealCombos = summary.mealCombos,
            macroSuggestions = summary.macroSuggestions,
            selectedNutrientFocus = summary.selectedNutrientFocus,
            nutrientSuggestions = summary.nutrientSuggestions,
            shoppingItems = summary.extras.shoppingItems,
            shoppingExclusions = summary.extras.shoppingExclusions,
            shoppingDaysAhead = summary.extras.shoppingDaysAhead,
            fridgeItems = summary.fridgeItems,
            fridgeRecipes = summary.fridgeRecipes,
            isRestDay = summary.extras.isRestDay,
            restDayCyclingActive = summary.profile.restDayCalorieCyclingEnabled &&
                summary.profile.customCaloriesKcal == null,
            healthActivity = summary.healthActivity,
            searchQuery = searchState.search.query,
            selectedCategory = searchState.search.category,
            remoteResults = searchState.search.remote,
            isSearchingRemote = searchState.search.searching,
            remoteError = searchState.search.error,
            prefillCustomBarcode = overlay.prefillBarcode,
            sheetState = overlay.sheet,
            draftSelection = overlay.draft,
            impactPreview = impact,
            isAnalyzingMealPhoto = overlay.photo.analyzing,
            mealPhotoResult = overlay.photo.result,
            hasGeminiKey = overlay.photo.hasGeminiKey,
            precomputedFilteredLocalFoods = searchState.filteredLocalFoods
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(30_000),
            initialValue = NutritionUiState()
        )

    fun onAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.SelectDate,
            NutritionAction.RefreshOnResume,
            is NutritionAction.SetSearchQuery,
            is NutritionAction.SelectCategory,
            is NutritionAction.OpenFoodPicker,
            is NutritionAction.OpenBarcodeScanner,
            is NutritionAction.OpenMealPhotoScanner,
            is NutritionAction.AnalyzeMealPhoto,
            is NutritionAction.ConfirmMealPhotoItems,
            is NutritionAction.SaveGeminiVisionKey,
            is NutritionAction.OpenCreateCustomFood,
            NutritionAction.CloseSheets -> handleNavigationAndSheetAction(action)
            is NutritionAction.SelectFoodForDraft,
            is NutritionAction.UpdateDraftQuantity,
            is NutritionAction.UpdateDraftMealSlot,
            is NutritionAction.ToggleDraftPlanned,
            is NutritionAction.ToggleDraftAlsoCreateTask,
            NutritionAction.ClearDraft,
            NutritionAction.ConfirmAddDraft,
            is NutritionAction.ToggleFavorite,
            is NutritionAction.DeleteLogEntry,
            is NutritionAction.CreateCustomFood -> handleDraftAndLogAction(action)
            NutritionAction.SearchOpenFoodFacts,
            is NutritionAction.LookupBarcode,
            is NutritionAction.CopyYesterdayMeals,
            is NutritionAction.LogMealCombo,
            is NutritionAction.SaveSlotAsCombo,
            is NutritionAction.DeleteMealCombo -> handleRemoteAndComboAction(action)
            is NutritionAction.ConfirmPlannedMeal,
            is NutritionAction.LogGapSuggestion,
            is NutritionAction.GenerateShoppingList,
            is NutritionAction.AddManualShoppingItem,
            is NutritionAction.ToggleShoppingItem,
            NutritionAction.ClearCheckedShopping,
            is NutritionAction.DeleteShoppingItem,
            is NutritionAction.ReplaceShoppingItem,
            is NutritionAction.ExcludeAndReplaceShoppingItem,
            is NutritionAction.UpdateShoppingItemQuantity,
            is NutritionAction.ToggleShoppingExclusion,
            is NutritionAction.AddShoppingExclusion,
            is NutritionAction.OpenNutrientFocus,
            NutritionAction.CloseNutrientFocus,
            is NutritionAction.AddFridgeIngredient,
            is NutritionAction.UpdateFridgeIngredientAmount,
            is NutritionAction.RemoveFridgeIngredient,
            NutritionAction.ClearFridgeIngredients,
            is NutritionAction.LogFridgeRecipe,
            is NutritionAction.AddMissingRecipeItemsToShopping,
            is NutritionAction.AddWater -> handleShoppingAndPlanAction(action)
        }
    }

    private fun handleNavigationAndSheetAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.SelectDate -> {
                _selectedDate.value = action.date
                val today = LocalDate.now()
                if (!action.date.isAfter(today) && !action.date.isBefore(today.minusDays(30))) {
                    viewModelScope.launch { healthConnectManager.refreshDateActivity(action.date) }
                }
            }
            NutritionAction.RefreshOnResume -> {
                val nowToday = LocalDate.now()
                if (nowToday != lastAutoToday) {
                    if (_selectedDate.value == lastAutoToday) {
                        _selectedDate.value = nowToday
                    }
                    lastAutoToday = nowToday
                }
                viewModelScope.launch { healthConnectManager.refreshRecentDays(daysBack = 7) }
            }
            is NutritionAction.SetSearchQuery -> {
                _searchQuery.value = action.query
                _remoteError.value = null
                autoSearchJob?.cancel()
                val trimmed = action.query.trim()
                if (trimmed.isEmpty()) {
                    _remoteResults.value = emptyList()
                    _isSearchingRemote.value = false
                } else if (trimmed.length >= 3) {
                    autoSearchJob = viewModelScope.launch {
                        delay(450L)
                        val localMatches = withContext(Dispatchers.Default) {
                            FoodSearchMatcher.filterAndRank(uiState.value.allFoods, trimmed)
                        }
                        if (_searchQuery.value.trim() == trimmed && localMatches.isEmpty()) {
                            runRemoteSearch()
                        }
                    }
                }
            }
            is NutritionAction.SelectCategory -> _selectedCategory.value = action.category
            is NutritionAction.OpenFoodPicker -> {
                _selectedNutrientFocus.value = null
                _sheetState.value = NutritionSheetState.PickFood(action.mealSlot)
            }
            is NutritionAction.OpenBarcodeScanner -> {
                _remoteError.value = null
                _prefillCustomBarcode.value = null
                _sheetState.value = NutritionSheetState.ScanBarcode(action.mealSlot)
            }
            is NutritionAction.OpenMealPhotoScanner -> {
                _selectedNutrientFocus.value = null
                _mealPhotoResult.value = null
                _isAnalyzingMealPhoto.value = false
                _sheetState.value = NutritionSheetState.ScanMealPhoto(action.mealSlot)
            }
            is NutritionAction.AnalyzeMealPhoto -> viewModelScope.launch {
                _isAnalyzingMealPhoto.value = true
                _mealPhotoResult.value = mealPhotoAnalyzer.analyzeMealBitmap(
                    bitmap = action.bitmap,
                    allFoods = uiState.value.allFoods
                )
                _isAnalyzingMealPhoto.value = false
            }
            is NutritionAction.ConfirmMealPhotoItems -> viewModelScope.launch {
                val curDate = _selectedDate.value
                var count = 0
                action.items.forEach { (food, gramsOrMl) ->
                    val amount = gramsOrMl.coerceAtLeast(1.0)
                    val unit = if (food.isLiquid) "ml" else "g"
                    val label = "${NumberFormatters.formatClean(amount)} $unit"
                    repository.logFoodIntake(
                        date = curDate,
                        mealSlot = action.mealSlot,
                        food = food,
                        amountGramsOrMl = amount,
                        quantityLabel = label
                    )
                    count++
                }
                _sheetState.value = NutritionSheetState.None
                _mealPhotoResult.value = null
                _events.send(NutritionEvent.ShowMessage("$count aliment(s) de la photo ajoutés !"))
            }
            is NutritionAction.SaveGeminiVisionKey -> {
                configStore.saveGeminiApiKey(action.apiKey)
            }
            is NutritionAction.OpenCreateCustomFood -> {
                _prefillCustomBarcode.value = action.prefillBarcode
                _sheetState.value = NutritionSheetState.CreateCustomFood
            }
            NutritionAction.CloseSheets -> {
                _sheetState.value = NutritionSheetState.None
                _draftSelection.value = null
                _prefillCustomBarcode.value = null
                _mealPhotoResult.value = null
                _isAnalyzingMealPhoto.value = false
            }
            else -> Unit
        }
    }

    private fun handleDraftAndLogAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.SelectFoodForDraft -> initDraftForFood(action.food, action.mealSlot)
            is NutritionAction.UpdateDraftQuantity -> updateDraftQuantity(action.quantityText, action.unit)
            is NutritionAction.UpdateDraftMealSlot -> {
                _draftSelection.value = _draftSelection.value?.copy(mealSlot = action.mealSlot)
            }
            is NutritionAction.ToggleDraftPlanned -> {
                _draftSelection.value = _draftSelection.value?.copy(isPlanned = action.isPlanned)
            }
            is NutritionAction.ToggleDraftAlsoCreateTask -> {
                _draftSelection.value = _draftSelection.value?.copy(alsoCreateTodoTask = action.alsoCreate)
            }
            NutritionAction.ClearDraft -> _draftSelection.value = null
            NutritionAction.ConfirmAddDraft -> viewModelScope.launch { confirmAddDraft() }
            is NutritionAction.ToggleFavorite -> viewModelScope.launch {
                if (action.food.id > 0L) repository.toggleFoodFavorite(action.food.id, !action.food.isFavorite)
            }
            is NutritionAction.DeleteLogEntry -> viewModelScope.launch {
                repository.deleteFoodLogEntry(action.entryId, _selectedDate.value)
                _events.send(NutritionEvent.ShowMessage("Entrée supprimée"))
            }
            is NutritionAction.CreateCustomFood -> viewModelScope.launch { saveAndSelectCustomFood(action.food) }
            else -> Unit
        }
    }

    private fun initDraftForFood(food: FoodItem, mealSlot: MealSlot) {
        val resolvedSlot = FoodSearchMatcher.resolveDrinkTargetSlot(food, mealSlot)
        val defaultUnit = when {
            food.isLiquid && (food.defaultServingAmount % 10.0 == 0.0) -> QuantityInputUnit.CENTILITERS
            food.defaultServingAmount != 100.0 -> QuantityInputUnit.PORTION
            else -> QuantityInputUnit.GRAMS_OR_ML
        }
        val defaultQty = when (defaultUnit) {
            QuantityInputUnit.PORTION -> "1"
            QuantityInputUnit.CENTILITERS -> NumberFormatters.formatClean(food.defaultServingAmount / 10.0)
            QuantityInputUnit.GRAMS_OR_ML -> NumberFormatters.formatClean(food.defaultServingAmount)
        }
        _draftSelection.value = FoodDraftSelection(
            food = food,
            mealSlot = resolvedSlot,
            inputUnit = defaultUnit,
            quantityText = defaultQty,
            isPlanned = _selectedDate.value.isAfter(LocalDate.now())
        )
    }

    private fun updateDraftQuantity(quantityText: String, unit: QuantityInputUnit?) {
        val cur = _draftSelection.value ?: return
        val newUnit = unit ?: cur.inputUnit
        val newQty = if (unit != null && unit != cur.inputUnit) {
            val currentGramsOrMl = cur.computedAmountGramsOrMl
            when (newUnit) {
                QuantityInputUnit.PORTION ->
                    NumberFormatters.formatClean((currentGramsOrMl / cur.food.defaultServingAmount).coerceAtLeast(0.5))
                QuantityInputUnit.CENTILITERS ->
                    NumberFormatters.formatClean((currentGramsOrMl / 10.0).coerceAtLeast(1.0))
                QuantityInputUnit.GRAMS_OR_ML ->
                    NumberFormatters.formatClean(currentGramsOrMl.coerceAtLeast(10.0))
            }
        } else {
            quantityText
        }
        _draftSelection.value = cur.copy(inputUnit = newUnit, quantityText = newQty)
    }

    private suspend fun confirmAddDraft() {
        val draft = _draftSelection.value ?: return
        val amount = draft.computedAmountGramsOrMl
        if (amount <= 0.0) {
            _events.send(NutritionEvent.ShowMessage("Indiquez une quantité valide"))
            return
        }
        val entryId = repository.logFoodIntake(
            date = _selectedDate.value,
            mealSlot = draft.mealSlot,
            food = draft.food,
            amountGramsOrMl = amount,
            quantityLabel = draft.displayLabel,
            isPlanned = draft.isPlanned
        )
        if (draft.alsoCreateTodoTask) {
            val savedFood = if (draft.food.id == 0L) repository.cacheRemoteFood(draft.food) else draft.food
            val unit = if (savedFood.isLiquid) "ml" else "g"
            repository.addCustomTaskInstance(
                DailyTaskInstance(
                    dateEpochDay = _selectedDate.value.toEpochDay(),
                    title = "${savedFood.name} (${draft.displayLabel})",
                    category = TaskCategory.ALIMENTATION,
                    taskType = TaskType.NUTRITION,
                    currentValue = if (draft.isPlanned) 0.0 else amount,
                    targetValue = amount,
                    unit = unit,
                    stepValue = amount,
                    linkedFoodId = savedFood.id.takeIf { it > 0L },
                    linkedFoodName = savedFood.name,
                    linkedFoodAmountGramsOrMl = amount,
                    linkedMealSlot = draft.mealSlot,
                    linkedFoodEntryId = entryId,
                    isCompleted = !draft.isPlanned,
                    completedAtMillis = if (draft.isPlanned) null else System.currentTimeMillis()
                )
            )
        }
        _draftSelection.value = null
        _sheetState.value = NutritionSheetState.None
        val verb = if (draft.isPlanned) "planifié" else "ajouté"
        val extra = if (draft.alsoCreateTodoTask) " + lié en To-Do" else ""
        _events.send(NutritionEvent.ShowMessage("${draft.food.name} $verb (${draft.displayLabel})$extra"))
    }

    private suspend fun saveAndSelectCustomFood(food: FoodItem) {
        val id = repository.saveCustomFood(food)
        val saved = food.copy(id = id)
        val autoSlot = FoodSearchMatcher.resolveDrinkTargetSlot(saved, MealSlot.COLLATION)
        _sheetState.value = NutritionSheetState.PickFood(autoSlot)
        _draftSelection.value = FoodDraftSelection(
            food = saved,
            mealSlot = autoSlot,
            inputUnit = if (saved.isLiquid) QuantityInputUnit.CENTILITERS else QuantityInputUnit.PORTION,
            quantityText = if (saved.isLiquid) {
                NumberFormatters.formatClean(saved.defaultServingAmount / 10.0)
            } else "1"
        )
        _events.send(NutritionEvent.ShowMessage("Aliment enregistré dans Mes aliments"))
    }

    private fun handleRemoteAndComboAction(action: NutritionAction) {
        when (action) {
            NutritionAction.SearchOpenFoodFacts -> viewModelScope.launch { runRemoteSearch() }
            is NutritionAction.LookupBarcode -> viewModelScope.launch {
                runBarcodeLookup(action.barcode, action.preferredSlot)
            }
            is NutritionAction.CopyYesterdayMeals -> viewModelScope.launch {
                val curDate = _selectedDate.value
                val count = repository.copyMealsFromPreviousDay(
                    sourceDate = curDate.minusDays(1),
                    targetDate = curDate,
                    slotFilter = action.slotFilter
                )
                val msg = if (count > 0) "$count élément(s) copié(s) depuis la veille" else "Aucun repas enregistré la veille"
                _events.send(NutritionEvent.ShowMessage(msg))
            }
            is NutritionAction.LogMealCombo -> viewModelScope.launch {
                val count = repository.logMealCombo(_selectedDate.value, action.mealSlot, action.combo)
                _sheetState.value = NutritionSheetState.None
                _draftSelection.value = null
                _events.send(NutritionEvent.ShowMessage("Combo « ${action.combo.name} » ajouté ($count éléments)"))
            }
            is NutritionAction.SaveSlotAsCombo -> viewModelScope.launch {
                val saved = repository.saveDaySlotAsCombo(
                    date = _selectedDate.value,
                    mealSlot = action.mealSlot,
                    comboName = action.comboName
                )
                val msg = if (saved) {
                    "Combo « ${action.comboName.trim()} » enregistré !"
                } else {
                    "Ajoutez au moins un aliment dans ce repas d'abord"
                }
                _events.send(NutritionEvent.ShowMessage(msg))
            }
            is NutritionAction.DeleteMealCombo -> viewModelScope.launch {
                repository.deleteMealCombo(action.comboId)
                _events.send(NutritionEvent.ShowMessage("Combo supprimé"))
            }
            else -> Unit
        }
    }

    private suspend fun runRemoteSearch() {
        val query = _searchQuery.value.trim()
        if (query.length < 2) {
            _remoteError.value = "Saisissez au moins 2 caractères pour rechercher sur OpenFoodFacts"
            return
        }
        _isSearchingRemote.value = true
        _remoteError.value = null
        repository.searchOpenFoodFacts(query).fold(
            onSuccess = { items ->
                _remoteResults.value = items
                if (items.isEmpty()) _remoteError.value = "Aucun produit trouvé pour \"$query\""
            },
            onFailure = { err -> _remoteError.value = err.message ?: "Erreur réseau OpenFoodFacts" }
        )
        _isSearchingRemote.value = false
    }

    private suspend fun runBarcodeLookup(barcode: String, preferredSlot: MealSlot? = null) {
        _isSearchingRemote.value = true
        _remoteError.value = null
        val fallbackSlot = preferredSlot ?: MealSlot.DEJEUNER
        repository.lookupBarcodeOpenFoodFacts(barcode).fold(
            onSuccess = { item ->
                if (item != null) {
                    _remoteResults.value = listOf(item)
                    val slot = FoodSearchMatcher.resolveDrinkTargetSlot(item, preferredSlot ?: MealSlot.DEJEUNER)
                    _prefillCustomBarcode.value = null
                    _sheetState.value = NutritionSheetState.PickFood(slot)
                    initDraftForFood(item, slot)
                } else {
                    _prefillCustomBarcode.value = barcode
                    _remoteError.value = "Code-barres $barcode introuvable — vous pouvez le créer en 1 tap."
                    _sheetState.value = NutritionSheetState.PickFood(fallbackSlot)
                }
            },
            onFailure = { err ->
                _prefillCustomBarcode.value = barcode
                _remoteError.value = err.message ?: "Erreur recherche code-barres ($barcode)"
                _sheetState.value = NutritionSheetState.PickFood(fallbackSlot)
            }
        )
        _isSearchingRemote.value = false
    }

    private fun handleShoppingAndPlanAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.ConfirmPlannedMeal -> viewModelScope.launch {
                extrasRepository.confirmPlannedMealConsumed(action.entryId, _selectedDate.value) {
                    repository.evaluateDailyLinkedGoals(it)
                }
                _events.send(NutritionEvent.ShowMessage("Repas planifié validé dans vos apports !"))
            }
            is NutritionAction.LogGapSuggestion -> viewModelScope.launch {
                val sug = action.suggestion
                if (sug.combo != null) {
                    repository.logMealCombo(_selectedDate.value, action.mealSlot, sug.combo)
                } else if (sug.food != null) {
                    val slot = FoodSearchMatcher.resolveDrinkTargetSlot(sug.food, action.mealSlot)
                    repository.logFoodIntake(
                        date = _selectedDate.value,
                        mealSlot = slot,
                        food = sug.food,
                        amountGramsOrMl = sug.amountGramsOrMl,
                        quantityLabel = sug.servingLabel
                    )
                }
                _events.send(NutritionEvent.ShowMessage("${sug.title} ajouté pour vos macros !"))
            }
            is NutritionAction.GenerateShoppingList -> viewModelScope.launch {
                _shoppingDaysAhead.value = action.daysAhead
                val count = extrasRepository.generateShoppingListFromPlanning(
                    startDate = _selectedDate.value,
                    daysAhead = action.daysAhead,
                    exclusions = configStore.shoppingExclusions.value,
                    variationSeed = action.variationSeed
                )
                val msg = if (count > 0) {
                    "$count produits & plats générés selon votre profil (${action.daysAhead} j)"
                } else {
                    "Aucun produit compatible avec vos exclusions"
                }
                _events.send(NutritionEvent.ShowMessage(msg))
            }
            is NutritionAction.AddManualShoppingItem -> viewModelScope.launch {
                extrasRepository.addManualShoppingItem(action.name, action.quantityText)
            }
            is NutritionAction.ToggleShoppingItem -> viewModelScope.launch {
                extrasRepository.toggleShoppingItem(action.id, action.checked)
            }
            NutritionAction.ClearCheckedShopping -> viewModelScope.launch {
                extrasRepository.clearCheckedShoppingItems()
            }
            is NutritionAction.DeleteShoppingItem -> viewModelScope.launch {
                extrasRepository.deleteShoppingItem(action.id)
            }
            is NutritionAction.ReplaceShoppingItem -> viewModelScope.launch {
                val rep = extrasRepository.replaceShoppingItem(
                    item = action.item,
                    exclusions = configStore.shoppingExclusions.value,
                    daysAhead = _shoppingDaysAhead.value
                )
                val msg = if (rep != null) "Remplacé par ${rep.name}" else "Aucune autre alternative trouvée"
                _events.send(NutritionEvent.ShowMessage(msg))
            }
            is NutritionAction.ExcludeAndReplaceShoppingItem -> viewModelScope.launch {
                val cleanTerm = action.item.name.trim()
                configStore.addShoppingExclusion(cleanTerm)
                val updatedExclusions = configStore.shoppingExclusions.value
                val rep = extrasRepository.replaceShoppingItem(
                    item = action.item,
                    exclusions = updatedExclusions,
                    daysAhead = _shoppingDaysAhead.value
                )
                val msg = if (rep != null) {
                    "« $cleanTerm » exclu · remplacé par ${rep.name}"
                } else {
                    "« $cleanTerm » exclu des prochaines listes"
                }
                _events.send(NutritionEvent.ShowMessage(msg))
            }
            is NutritionAction.UpdateShoppingItemQuantity -> viewModelScope.launch {
                extrasRepository.updateShoppingItemQuantity(action.id, action.newQtyText)
            }
            is NutritionAction.ToggleShoppingExclusion -> {
                configStore.toggleShoppingExclusion(action.term)
            }
            is NutritionAction.AddShoppingExclusion -> {
                configStore.addShoppingExclusion(action.term)
            }
            is NutritionAction.OpenNutrientFocus -> {
                _selectedNutrientFocus.value = action.focus
            }
            NutritionAction.CloseNutrientFocus -> {
                _selectedNutrientFocus.value = null
            }
            is NutritionAction.AddFridgeIngredient -> {
                configStore.addFridgePantryItem(
                    name = action.name,
                    amountGramsOrMl = action.amountGramsOrMl,
                    isLiquid = action.isLiquid
                )
            }
            is NutritionAction.UpdateFridgeIngredientAmount -> {
                configStore.updateFridgePantryItemAmount(action.name, action.amountGramsOrMl)
            }
            is NutritionAction.RemoveFridgeIngredient -> {
                configStore.removeFridgeIngredient(action.name)
            }
            NutritionAction.ClearFridgeIngredients -> {
                configStore.clearFridgeIngredients()
            }
            is NutritionAction.LogFridgeRecipe -> viewModelScope.launch {
                val curDate = _selectedDate.value
                val mult = action.portionMultiplier.coerceIn(0.25, 4.0)
                val currentTargets = uiState.value.targets
                val recomputed = FridgeRecipeEngine.recomputeRecipeWithQuantities(
                    recipe = action.recipe,
                    overrideAmounts = action.ingredientOverrides,
                    targets = currentTargets
                )
                recomputed.ingredients.forEach { ing ->
                    val scaledAmount = (ing.amountGramsOrMl * mult).coerceAtLeast(1.0)
                    val factor = (100.0 / ing.amountGramsOrMl.coerceAtLeast(1.0))
                    val nut = ing.nutrition
                    val food = ing.resolvedFood ?: FoodItem(
                        name = ing.labelFr,
                        brand = "Recette Frigo",
                        category = FoodCategory.PLAT_PREPARE,
                        isLiquid = ing.isLiquid,
                        defaultServingName = ing.labelFr,
                        defaultServingAmount = ing.amountGramsOrMl,
                        hydrationContributionFactor = if (ing.isLiquid) 0.85 else 0.0,
                        per100 = NutritionPer100(
                            kcal = nut.kcal * factor,
                            proteinG = nut.proteinG * factor,
                            carbsG = nut.carbsG * factor,
                            sugarsG = nut.sugarsG * factor,
                            fatsG = nut.fatsG * factor,
                            saturatedFatsG = nut.saturatedFatsG * factor,
                            fiberG = nut.fiberG * factor,
                            saltG = nut.saltG * factor,
                            calciumMg = nut.calciumMg * factor,
                            ironMg = nut.ironMg * factor,
                            vitaminCMg = nut.vitaminCMg * factor,
                            potassiumMg = nut.potassiumMg * factor
                        ),
                        source = FoodSource.CUSTOM
                    )
                    val unitLabel = if (ing.isLiquid) "ml" else "g"
                    val baseTitle = ing.labelFr.substringBefore(" (").trim()
                    val fullLabel = "$baseTitle (${NumberFormatters.formatClean(scaledAmount)} $unitLabel)"
                    repository.logFoodIntake(
                        date = curDate,
                        mealSlot = action.slot,
                        food = food,
                        amountGramsOrMl = scaledAmount,
                        quantityLabel = fullLabel
                    )
                }
                _events.send(NutritionEvent.ShowMessage("Recette « ${action.recipe.title} » ajoutée (${action.slot.labelFr}) !"))
            }
            is NutritionAction.AddMissingRecipeItemsToShopping -> viewModelScope.launch {
                action.names.forEach { missingName ->
                    extrasRepository.addManualShoppingItem(missingName, "1 unité")
                }
                _events.send(NutritionEvent.ShowMessage("${action.names.size} ingrédient(s) ajouté(s) aux Courses"))
            }
            is NutritionAction.AddWater -> viewModelScope.launch {
                repository.addWaterIntake(_selectedDate.value, action.deltaMl, action.bottleName)
            }
            else -> Unit
        }
    }

    private data class NutritionExtrasBundle(
        val isRestDay: Boolean,
        val shoppingItems: List<ShoppingItem>,
        val healthMap: Map<Long, HealthDailyActivity>,
        val healthMeta: HealthDailyActivity,
        val shoppingExclusions: List<String>,
        val shoppingDaysAhead: Int
    )

    private data class SummaryExtraInputs(
        val nutrientFocus: NutrientFocus?,
        val fridgeItems: List<FridgePantryItem>,
        val workoutLogs: List<com.vitalpulse.app.domain.model.WorkoutSessionLog>
    )

    private data class ComputedNutritionSummary(
        val selectedDate: LocalDate,
        val profile: UserProfile,
        val targets: DailyTargets,
        val consumedLogs: List<FoodLogEntry>,
        val plannedLogs: List<FoodLogEntry>,
        val totals: NutritionTotals,
        val percentages: DailyPercentages,
        val allFoods: List<FoodItem>,
        val mealCombos: List<MealCombo>,
        val macroSuggestions: List<MacroGapSuggestion>,
        val selectedNutrientFocus: NutrientFocus?,
        val nutrientSuggestions: List<MacroGapSuggestion>,
        val extras: NutritionExtrasBundle,
        val healthActivity: HealthDailyActivity,
        val fridgeItems: List<FridgePantryItem>,
        val fridgeRecipes: List<FridgeRecipeSuggestion>
    )

    private data class ComputedSearchState(
        val search: SearchBundle,
        val filteredLocalFoods: List<FoodItem>
    )

    private data class MealPhotoBundle(
        val analyzing: Boolean,
        val result: MealPhotoAnalysisResult?,
        val hasGeminiKey: Boolean
    )

    private data class UiOverlayBundle(
        val sheet: NutritionSheetState,
        val draft: FoodDraftSelection?,
        val prefillBarcode: String?,
        val photo: MealPhotoBundle
    )

    private data class NutritionDataBundle(
        val date: LocalDate,
        val profile: UserProfile,
        val logs: List<FoodLogEntry>,
        val foods: List<FoodItem>,
        val combos: List<MealCombo>
    )

    private data class SearchBundle(
        val query: String,
        val category: FoodCategory?,
        val remote: List<FoodItem>,
        val searching: Boolean,
        val error: String?
    )
}

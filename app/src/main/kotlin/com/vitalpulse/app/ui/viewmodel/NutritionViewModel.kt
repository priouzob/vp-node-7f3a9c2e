package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.VitalPulseExtrasRepository
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.MacroGapSuggester
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.FoodCategory
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.MacroGapSuggestion
import com.vitalpulse.app.domain.model.MealCombo
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutrientImpactPreview
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.ShoppingItem
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val shoppingItems: List<ShoppingItem> = emptyList(),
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
    val impactPreview: NutrientImpactPreview? = null
) {
    val filteredLocalFoods: List<FoodItem>
        get() = FoodSearchMatcher.filterAndRank(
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
    data class GenerateShoppingList(val daysAhead: Int = 7) : NutritionAction
    data class AddManualShoppingItem(val name: String, val quantityText: String) : NutritionAction
    data class ToggleShoppingItem(val id: Long, val checked: Boolean) : NutritionAction
    data object ClearCheckedShopping : NutritionAction
    data class DeleteShoppingItem(val id: Long) : NutritionAction
}

sealed interface NutritionEvent {
    data class ShowMessage(val message: String) : NutritionEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NutritionViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val extrasRepository: VitalPulseExtrasRepository,
    configStore: SecureUpdaterConfigStore
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<FoodCategory?>(null)
    private val _remoteResults = MutableStateFlow<List<FoodItem>>(emptyList())
    private val _isSearchingRemote = MutableStateFlow(false)
    private val _remoteError = MutableStateFlow<String?>(null)
    private val _prefillCustomBarcode = MutableStateFlow<String?>(null)
    private val _sheetState = MutableStateFlow<NutritionSheetState>(NutritionSheetState.None)
    private val _draftSelection = MutableStateFlow<FoodDraftSelection?>(null)
    private var autoSearchJob: Job? = null

    private val _events = Channel<NutritionEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val logsFlow = _selectedDate.flatMapLatest { date ->
        repository.observeLogsForDate(date)
    }

    private val overrideFlow = _selectedDate.flatMapLatest { date ->
        repository.observeDayOverride(date)
    }

    private val extrasFlow = combine(
        overrideFlow,
        extrasRepository.observeShoppingItems(),
        configStore.healthActivity
    ) { dayOverride, shopping, health ->
        NutritionExtrasBundle(dayOverride?.isRestDay == true, shopping, health)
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

    private val searchFlow = combine(
        _searchQuery,
        _selectedCategory,
        _remoteResults,
        _isSearchingRemote,
        _remoteError
    ) { query, cat, remote, searching, err ->
        SearchBundle(query, cat, remote, searching, err)
    }

    private val sheetAndPrefillFlow = combine(
        _sheetState,
        _draftSelection,
        _prefillCustomBarcode
    ) { sheet, draft, barcode ->
        Triple(sheet, draft, barcode)
    }

    val uiState: StateFlow<NutritionUiState> = combine(
        dataFlow,
        extrasFlow,
        searchFlow,
        sheetAndPrefillFlow
    ) { data, extras, search, uiPair ->
        val (sheet, draft, prefillBarcode) = uiPair
        val date = data.date
        val profile = data.profile
        val consumedLogs = data.logs.filter { !it.isPlanned }
        val plannedLogs = data.logs.filter { it.isPlanned }
        val foods = data.foods
        val combos = data.combos

        val targets = NutritionCalculator.calculateDailyTargets(
            profile = profile,
            isRestDay = extras.isRestDay,
            extraActiveKcal = extras.healthActivity.activeKcal
        )
        val totals = consumedLogs.fold(NutritionTotals()) { acc, item -> acc + item.nutrition }
        val pcts = NutritionCalculator.computeDailyPercentages(totals, targets)
        val suggestions = MacroGapSuggester.suggestOptions(
            targets = targets,
            currentTotals = totals,
            foods = foods,
            combos = combos,
            limit = 3
        )
        val impact = draft?.let {
            NutritionCalculator.computeImpactPreview(
                currentToday = totals,
                food = it.food,
                amountGramsOrMl = it.computedAmountGramsOrMl,
                targets = targets
            )
        }

        NutritionUiState(
            selectedDate = date,
            targets = targets,
            logs = consumedLogs,
            plannedLogs = plannedLogs,
            totals = totals,
            percentages = pcts,
            allFoods = foods,
            mealCombos = combos,
            macroSuggestions = suggestions,
            shoppingItems = extras.shoppingItems,
            isRestDay = extras.isRestDay,
            restDayCyclingActive = profile.restDayCalorieCyclingEnabled && profile.customCaloriesKcal == null,
            healthActivity = extras.healthActivity,
            searchQuery = search.query,
            selectedCategory = search.category,
            remoteResults = search.remote,
            isSearchingRemote = search.searching,
            remoteError = search.error,
            prefillCustomBarcode = prefillBarcode,
            sheetState = sheet,
            draftSelection = draft,
            impactPreview = impact
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NutritionUiState()
    )

    fun onAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.SelectDate,
            is NutritionAction.SetSearchQuery,
            is NutritionAction.SelectCategory,
            is NutritionAction.OpenFoodPicker,
            is NutritionAction.OpenBarcodeScanner,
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
            is NutritionAction.DeleteShoppingItem -> handleShoppingAndPlanAction(action)
        }
    }

    private fun handleNavigationAndSheetAction(action: NutritionAction) {
        when (action) {
            is NutritionAction.SelectDate -> _selectedDate.value = action.date
            is NutritionAction.SetSearchQuery -> {
                _searchQuery.value = action.query
                _remoteError.value = null
                autoSearchJob?.cancel()
                val trimmed = action.query.trim()
                if (trimmed.length >= 3 && FoodSearchMatcher.filterAndRank(uiState.value.allFoods, trimmed).isEmpty()) {
                    autoSearchJob = viewModelScope.launch {
                        delay(450L)
                        if (_searchQuery.value.trim() == trimmed && uiState.value.filteredLocalFoods.isEmpty()) {
                            runRemoteSearch()
                        }
                    }
                }
            }
            is NutritionAction.SelectCategory -> _selectedCategory.value = action.category
            is NutritionAction.OpenFoodPicker -> _sheetState.value = NutritionSheetState.PickFood(action.mealSlot)
            is NutritionAction.OpenBarcodeScanner -> {
                _remoteError.value = null
                _prefillCustomBarcode.value = null
                _sheetState.value = NutritionSheetState.ScanBarcode(action.mealSlot)
            }
            is NutritionAction.OpenCreateCustomFood -> {
                _prefillCustomBarcode.value = action.prefillBarcode
                _sheetState.value = NutritionSheetState.CreateCustomFood
            }
            NutritionAction.CloseSheets -> {
                _sheetState.value = NutritionSheetState.None
                _draftSelection.value = null
                _prefillCustomBarcode.value = null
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
            mealSlot = mealSlot,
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
        _sheetState.value = NutritionSheetState.PickFood(
            if (saved.isLiquid) MealSlot.BOISSON else MealSlot.COLLATION
        )
        _draftSelection.value = FoodDraftSelection(
            food = saved,
            mealSlot = if (saved.isLiquid) MealSlot.BOISSON else MealSlot.COLLATION,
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
                    val slot = preferredSlot ?: if (item.isLiquid) MealSlot.BOISSON else MealSlot.DEJEUNER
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
                    repository.logFoodIntake(
                        date = _selectedDate.value,
                        mealSlot = action.mealSlot,
                        food = sug.food,
                        amountGramsOrMl = sug.amountGramsOrMl,
                        quantityLabel = sug.servingLabel
                    )
                }
                _events.send(NutritionEvent.ShowMessage("${sug.title} ajouté pour vos macros !"))
            }
            is NutritionAction.GenerateShoppingList -> viewModelScope.launch {
                val count = extrasRepository.generateShoppingListFromPlanning(_selectedDate.value, action.daysAhead)
                val msg = if (count > 0) {
                    "$count ingrédient(s) généré(s) depuis votre planning"
                } else {
                    "Aucun repas planifié ou aliment lié sur la période"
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
            else -> Unit
        }
    }

    private data class NutritionExtrasBundle(
        val isRestDay: Boolean,
        val shoppingItems: List<ShoppingItem>,
        val healthActivity: HealthDailyActivity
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

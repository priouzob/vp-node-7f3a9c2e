package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.health.HealthConnectManager
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.GitHubUpdaterRepository
import com.vitalpulse.app.data.repository.VitalPulseExtrasRepository
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.FoodSearchMatcher
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.SchedulePlannerEngine
import com.vitalpulse.app.domain.calculator.pureWaterMl
import com.vitalpulse.app.domain.calculator.sumStrictWaterNutrition
import com.vitalpulse.app.domain.model.DailyPercentages
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.MealSlot
import com.vitalpulse.app.domain.model.NutritionTotals
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskProgressionSuggestion
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeekDaySummary
import com.vitalpulse.app.domain.model.WeekMask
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt

sealed interface TodaySheetState {
    data object None : TodaySheetState
    data object AddTask : TodaySheetState
    data class EditTask(val task: DailyTaskInstance) : TodaySheetState
    data class DuplicateTask(val task: DailyTaskInstance) : TodaySheetState
}

enum class TaskFilterTab(val labelFr: String) {
    TOUT("Tout"),
    A_FAIRE("À faire"),
    HYDRATATION_NUTRITION("Eau & Repas"),
    SPORT("Sport")
}

data class WorkoutRestTimerState(
    val label: String = "Repos série",
    val totalSeconds: Int = 60,
    val remainingSeconds: Int = 60,
    val isRunning: Boolean = false
)

data class TodayUiState(
    val isLoading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(),
    val profile: UserProfile = UserProfile(),
    val targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    val intakeTotals: NutritionTotals = NutritionTotals(),
    val percentages: DailyPercentages = DailyPercentages(),
    val tasks: List<DailyTaskInstance> = emptyList(),
    val filterTab: TaskFilterTab = TaskFilterTab.TOUT,
    val dayOverride: DayOverride? = null,
    val weekSummaries: List<WeekDaySummary> = emptyList(),
    val foods: List<FoodItem> = emptyList(),
    val foodMacroHints: Map<Long, String> = emptyMap(),
    val progressionSuggestions: Map<Long, TaskProgressionSuggestion> = emptyMap(),
    val restTimer: WorkoutRestTimerState? = null,
    val sheetState: TodaySheetState = TodaySheetState.None,
    val hasAvailableUpdate: Boolean = false,
    val healthActivity: HealthDailyActivity = HealthDailyActivity(),
    val restDayCyclingActive: Boolean = false
) {
    val filteredTasks: List<DailyTaskInstance>
        get() = when (filterTab) {
            TaskFilterTab.TOUT -> tasks
            TaskFilterTab.A_FAIRE -> tasks.filter { !it.isCompleted && !it.isSkippedForRest }
            TaskFilterTab.HYDRATATION_NUTRITION -> tasks.filter {
                it.category == TaskCategory.HYDRATATION || it.category == TaskCategory.ALIMENTATION
            }
            TaskFilterTab.SPORT -> tasks.filter { it.category == TaskCategory.SPORT }
        }
}

sealed interface TodayAction {
    data class SelectDate(val date: LocalDate) : TodayAction
    data class SelectFilter(val filter: TaskFilterTab) : TodayAction
    data class AddWater(val deltaMl: Int, val bottleName: String? = null) : TodayAction
    data class AdjustSteps(val deltaSteps: Long) : TodayAction
    data class SetSteps(val steps: Long) : TodayAction
    data object SyncHealthConnect : TodayAction
    data object RefreshOnResume : TodayAction
    data class OnHealthPermissionsResult(val granted: Set<String>) : TodayAction
    data class ToggleTask(val taskId: Long) : TodayAction
    data class IncrementTask(val taskId: Long, val delta: Double) : TodayAction
    data class DeleteTask(val taskId: Long) : TodayAction
    data class ToggleRestDay(val isRestDay: Boolean) : TodayAction
    data class OpenSheet(val sheet: TodaySheetState) : TodayAction
    data object CloseSheet : TodayAction
    data class CreateTask(
        val title: String,
        val notes: String,
        val category: TaskCategory,
        val taskType: TaskType,
        val targetValue: Double,
        val unit: String,
        val stepValue: Double,
        val linkedFood: FoodItem?,
        val linkedFoodAmount: Double?,
        val skipOnRestDays: Boolean,
        val scheduledTime: String?,
        val recurringMask: Int
    ) : TodayAction
    data class DuplicateTaskToDates(
        val source: DailyTaskInstance,
        val targetDates: List<LocalDate>,
        val newTitle: String?,
        val newTargetValue: Double?,
        val progressiveDelta: Double
    ) : TodayAction
    data class UpdateTask(val updated: DailyTaskInstance) : TodayAction
    data class ApplyProgressionSuggestion(val task: DailyTaskInstance, val suggestedTarget: Double) : TodayAction
    data class DismissProgressionSuggestion(val taskId: Long) : TodayAction
    data class StartRestTimer(val label: String, val seconds: Int) : TodayAction
    data object ToggleRestTimerPause : TodayAction
    data class AdjustRestTimer(val deltaSeconds: Int) : TodayAction
    data object StopRestTimer : TodayAction
    data class AddWorkoutSet(val taskId: Long, val value: Double, val note: String = "") : TodayAction
    data class RemoveLastWorkoutSet(val taskId: Long) : TodayAction
}

sealed interface TodayEvent {
    data class ShowMessage(val message: String) : TodayEvent
    data class RestTimerFinished(val label: String) : TodayEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val extrasRepository: VitalPulseExtrasRepository,
    updaterRepository: GitHubUpdaterRepository,
    private val configStore: SecureUpdaterConfigStore,
    private val healthConnectManager: HealthConnectManager
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private var lastAutoToday: LocalDate = _selectedDate.value
    private val _filterTab = MutableStateFlow(TaskFilterTab.TOUT)
    private val _sheetState = MutableStateFlow<TodaySheetState>(TodaySheetState.None)
    private val _dismissedProgressionIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _restTimer = MutableStateFlow<WorkoutRestTimerState?>(null)
    private var timerJob: Job? = null

    private val _events = Channel<TodayEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    val requiredHealthPermissions: Set<String>
        get() = healthConnectManager.requiredPermissions

    init {
        viewModelScope.launch {
            healthConnectManager.refreshTodayActivity()
        }
    }

    private val dayDataFlow = _selectedDate.flatMapLatest { date ->
        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        val historyStart = date.minusDays(21)
        combine(
            repository.observeTasksForDate(date),
            repository.observeLogsForDate(date),
            repository.observeDayOverride(date),
            repository.observeTasksInRange(weekStart, weekEnd),
            repository.observeLogsInRange(weekStart, weekEnd),
            repository.observeOverridesInRange(weekStart, weekEnd),
            repository.observeTasksInRange(historyStart, date.minusDays(1))
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            DayBundle(
                date = date,
                weekStart = weekStart,
                tasks = arr[0] as List<DailyTaskInstance>,
                logs = arr[1] as List<FoodLogEntry>,
                override = arr[2] as DayOverride?,
                weekTasks = arr[3] as List<DailyTaskInstance>,
                weekLogs = arr[4] as List<FoodLogEntry>,
                weekOverrides = arr[5] as List<DayOverride>,
                recentHistory = arr[6] as List<DailyTaskInstance>
            )
        }
    }

    private val healthCombinedFlow = combine(
        configStore.healthDailyMap,
        configStore.healthActivity,
        configStore.workoutLogs
    ) { healthMap, healthMeta, workoutLogs ->
        Triple(healthMap, healthMeta, workoutLogs)
    }

    private val todayHeavyFlow = combine(
        dayDataFlow,
        repository.observeProfile(),
        repository.observeAllFoods(),
        _dismissedProgressionIds,
        healthCombinedFlow
    ) { day, profile, foods, dismissedIds, (healthMap, healthMeta, workoutLogs) ->
        val today = LocalDate.now()
        val health = configStore.resolveHealthForDate(
            map = healthMap,
            fallbackMeta = healthMeta,
            date = day.date,
            today = today
        )
        val isRestDay = day.override?.isRestDay == true
        val workoutKcalForDate = workoutLogs
            .filter { it.dateEpochDay == day.date.toEpochDay() }
            .sumOf { it.estimatedKcalBurned }
        val effectiveExtraKcal = health.activeKcal + if (health.activeKcal == 0) workoutKcalForDate else 0

        val targets = NutritionCalculator.calculateDailyTargets(
            profile = profile,
            isRestDay = isRestDay,
            extraActiveKcal = effectiveExtraKcal
        )
        val consumedLogs = day.logs.filter { !it.isPlanned }
        val totals = consumedLogs.sumStrictWaterNutrition()
        val pcts = NutritionCalculator.computeDailyPercentages(totals, targets)

        val neededFoodIds = day.tasks.mapNotNull { it.linkedFoodId }.toHashSet()
        val foodById = if (neededFoodIds.isEmpty()) {
            emptyMap()
        } else {
            foods.filter { it.id in neededFoodIds }.associateBy { it.id }
        }
        val hints = buildFoodMacroHints(day.tasks, foodById, targets)

        val overridesByDay = day.weekOverrides.associateBy { it.dateEpochDay }
        val weekSummaries = (0L..6L).map { offset ->
            val d = day.weekStart.plusDays(offset)
            val epoch = d.toEpochDay()
            val dTasks = day.weekTasks.filter { it.dateEpochDay == epoch && !it.isSkippedForRest }
            val dLogs = day.weekLogs.filter { !it.isPlanned && it.dateEpochDay == epoch }
            WeekDaySummary(
                dateEpochDay = epoch,
                isRestDay = overridesByDay[epoch]?.isRestDay == true,
                totalTasks = dTasks.size,
                completedTasks = dTasks.count { it.isCompleted },
                waterMl = dLogs.sumOf { it.pureWaterMl() },
                kcal = dLogs.sumOf { it.nutrition.kcal }.roundToInt()
            )
        }

        val suggestions = buildMap {
            for (task in day.tasks) {
                if (task.id !in dismissedIds) {
                    SchedulePlannerEngine.detectProgressionSuggestion(task, day.recentHistory)?.let {
                        put(task.id, it)
                    }
                }
            }
        }

        TodayUiState(
            isLoading = false,
            selectedDate = day.date,
            profile = profile,
            targets = targets,
            intakeTotals = totals,
            percentages = pcts,
            tasks = day.tasks,
            dayOverride = day.override,
            weekSummaries = weekSummaries,
            foods = foods,
            foodMacroHints = hints,
            progressionSuggestions = suggestions,
            healthActivity = health,
            restDayCyclingActive = profile.restDayCalorieCyclingEnabled && profile.customCaloriesKcal == null
        )
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)

    private val fastUiMetaFlow = combine(
        _filterTab,
        _sheetState,
        _restTimer,
        updaterRepository.checkState
    ) { filter, sheet, timer, updateState ->
        MetaBundle(filter, sheet, emptySet(), timer, updateState)
    }

    val uiState: StateFlow<TodayUiState> = combine(
        todayHeavyFlow,
        fastUiMetaFlow
    ) { baseState, fastMeta ->
        baseState.copy(
            filterTab = fastMeta.filter,
            sheetState = fastMeta.sheet,
            restTimer = fastMeta.timer,
            hasAvailableUpdate = fastMeta.updateState is UpdateCheckState.UpdateAvailable
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = TodayUiState()
    )

    fun onAction(action: TodayAction) {
        when (action) {
            is TodayAction.SelectDate -> {
                _selectedDate.value = action.date
                val today = LocalDate.now()
                if (!action.date.isAfter(today) && !action.date.isBefore(today.minusDays(30))) {
                    viewModelScope.launch { healthConnectManager.refreshDateActivity(action.date) }
                }
            }
            is TodayAction.SelectFilter -> _filterTab.value = action.filter
            is TodayAction.OpenSheet -> _sheetState.value = action.sheet
            TodayAction.CloseSheet -> _sheetState.value = TodaySheetState.None
            is TodayAction.AddWater -> viewModelScope.launch {
                repository.addWaterIntake(_selectedDate.value, action.deltaMl, action.bottleName)
            }
            is TodayAction.AdjustSteps -> {
                val targetDate = _selectedDate.value
                if (targetDate.isAfter(LocalDate.now())) {
                    viewModelScope.launch {
                        _events.send(TodayEvent.ShowMessage("Journée future : les pas ne peuvent pas encore être ajoutés."))
                    }
                } else {
                    configStore.adjustManualStepsForDate(targetDate, action.deltaSteps)
                }
            }
            is TodayAction.SetSteps -> {
                val targetDate = _selectedDate.value
                if (targetDate.isAfter(LocalDate.now())) {
                    viewModelScope.launch {
                        _events.send(TodayEvent.ShowMessage("Journée future : les pas ne peuvent pas encore être saisis."))
                    }
                } else {
                    configStore.setManualStepsForDate(targetDate, action.steps)
                }
            }
            TodayAction.SyncHealthConnect -> viewModelScope.launch {
                val targetDate = _selectedDate.value
                val today = LocalDate.now()
                if (targetDate.isAfter(today)) {
                    _events.send(TodayEvent.ShowMessage("Journée future : aucun pas à synchroniser."))
                    return@launch
                }
                val res = if (targetDate == today) {
                    healthConnectManager.refreshRecentDays(daysBack = 7)
                } else {
                    healthConnectManager.refreshDateActivity(targetDate)
                }
                val msg = when {
                    !res.sdkAvailable -> "Health Connect non disponible — ajoutez vos pas manuellement ci-dessus."
                    !res.permissionsGranted -> "Autorisez Health Connect pour synchroniser automatiquement vos pas."
                    else -> "${res.steps} pas synchronisés (+${res.activeKcal} kcal actives)"
                }
                _events.send(TodayEvent.ShowMessage(msg))
            }
            TodayAction.RefreshOnResume -> {
                val nowToday = LocalDate.now()
                if (nowToday != lastAutoToday) {
                    if (_selectedDate.value == lastAutoToday) {
                        _selectedDate.value = nowToday
                    }
                    lastAutoToday = nowToday
                }
                viewModelScope.launch {
                    healthConnectManager.refreshRecentDays(daysBack = 7)
                }
            }
            is TodayAction.OnHealthPermissionsResult -> viewModelScope.launch {
                val targetDate = _selectedDate.value
                healthConnectManager.refreshRecentDays(daysBack = 7)
                if (targetDate.isBefore(LocalDate.now().minusDays(6))) {
                    healthConnectManager.refreshDateActivity(targetDate)
                }
            }
            is TodayAction.ToggleTask -> viewModelScope.launch {
                repository.toggleTaskCompleted(action.taskId)
            }
            is TodayAction.IncrementTask -> viewModelScope.launch {
                repository.incrementTask(action.taskId, action.delta)
            }
            is TodayAction.DeleteTask -> viewModelScope.launch {
                repository.deleteTaskInstance(action.taskId)
                _events.send(TodayEvent.ShowMessage("Tâche supprimée"))
            }
            is TodayAction.ToggleRestDay -> viewModelScope.launch {
                repository.setDayRestOverride(_selectedDate.value, action.isRestDay)
                val msg = if (action.isRestDay) {
                    "Jour de repos activé (sport mis en pause)"
                } else {
                    "Journée active rétablie"
                }
                _events.send(TodayEvent.ShowMessage(msg))
            }
            is TodayAction.CreateTask -> viewModelScope.launch {
                val date = _selectedDate.value
                if (action.recurringMask != 0) {
                    val template = TaskTemplate(
                        title = action.title.trim(),
                        notes = action.notes.trim(),
                        category = action.category,
                        taskType = action.taskType,
                        targetValue = action.targetValue.coerceAtLeast(1.0),
                        unit = action.unit.ifBlank { "fois" },
                        stepValue = action.stepValue.coerceAtLeast(1.0),
                        quickPresets = buildPresets(action.taskType, action.stepValue),
                        linkedFoodId = action.linkedFood?.id,
                        linkedFoodName = action.linkedFood?.name,
                        linkedFoodAmountGramsOrMl = action.linkedFoodAmount,
                        linkedMealSlot = action.linkedFood?.let {
                            FoodSearchMatcher.resolveDrinkTargetSlot(it, MealSlot.COLLATION)
                        } ?: MealSlot.COLLATION,
                        daysOfWeekMask = action.recurringMask,
                        skipOnRestDays = action.skipOnRestDays,
                        scheduledTime = action.scheduledTime?.takeIf { it.isNotBlank() }
                    )
                    repository.saveTemplate(template)
                    repository.ensureTasksGeneratedForDate(date)
                } else {
                    val inst = DailyTaskInstance(
                        dateEpochDay = date.toEpochDay(),
                        title = action.title.trim(),
                        notes = action.notes.trim(),
                        category = action.category,
                        taskType = action.taskType,
                        targetValue = action.targetValue.coerceAtLeast(1.0),
                        unit = action.unit.ifBlank { "fois" },
                        stepValue = action.stepValue.coerceAtLeast(1.0),
                        quickPresets = buildPresets(action.taskType, action.stepValue),
                        linkedFoodId = action.linkedFood?.id,
                        linkedFoodName = action.linkedFood?.name,
                        linkedFoodAmountGramsOrMl = action.linkedFoodAmount,
                        linkedMealSlot = action.linkedFood?.let {
                            FoodSearchMatcher.resolveDrinkTargetSlot(it, MealSlot.COLLATION)
                        } ?: MealSlot.COLLATION,
                        skipOnRestDays = action.skipOnRestDays,
                        scheduledTime = action.scheduledTime?.takeIf { it.isNotBlank() }
                    )
                    repository.addCustomTaskInstance(inst)
                }
                _sheetState.value = TodaySheetState.None
                _events.send(TodayEvent.ShowMessage("Tâche ajoutée"))
            }
            is TodayAction.DuplicateTaskToDates -> viewModelScope.launch {
                val count = repository.duplicateTaskToDates(
                    source = action.source,
                    targetDates = action.targetDates,
                    newTitle = action.newTitle,
                    newTargetValue = action.newTargetValue,
                    progressiveStepDeltaPerDay = action.progressiveDelta
                )
                _sheetState.value = TodaySheetState.None
                _events.send(TodayEvent.ShowMessage("Dupliquée sur $count jour(s)"))
            }
            is TodayAction.UpdateTask -> viewModelScope.launch {
                repository.updateTaskInstance(action.updated)
                _sheetState.value = TodaySheetState.None
                _events.send(TodayEvent.ShowMessage("Tâche mise à jour"))
            }
            is TodayAction.ApplyProgressionSuggestion -> viewModelScope.launch {
                repository.applyTaskProgressionSuggestion(action.task, action.suggestedTarget)
                _dismissedProgressionIds.value = _dismissedProgressionIds.value + action.task.id
                _events.send(TodayEvent.ShowMessage("Cible augmentée avec succès !"))
            }
            is TodayAction.DismissProgressionSuggestion -> {
                _dismissedProgressionIds.value = _dismissedProgressionIds.value + action.taskId
            }
            is TodayAction.StartRestTimer -> {
                startRestTimer(action.label, action.seconds)
            }
            TodayAction.ToggleRestTimerPause -> {
                val cur = _restTimer.value ?: return
                if (cur.isRunning) {
                    timerJob?.cancel()
                    _restTimer.value = cur.copy(isRunning = false)
                } else {
                    startRestTimer(cur.label, cur.remainingSeconds, totalOverride = cur.totalSeconds)
                }
            }
            is TodayAction.AdjustRestTimer -> {
                val cur = _restTimer.value ?: return
                val nextRem = (cur.remainingSeconds + action.deltaSeconds).coerceIn(5, 600)
                val nextTotal = maxOf(cur.totalSeconds, nextRem)
                _restTimer.value = cur.copy(totalSeconds = nextTotal, remainingSeconds = nextRem)
            }
            TodayAction.StopRestTimer -> {
                timerJob?.cancel()
                _restTimer.value = null
            }
            is TodayAction.AddWorkoutSet -> viewModelScope.launch {
                val curDate = _selectedDate.value
                extrasRepository.addWorkoutSet(action.taskId, action.value, action.note) {
                    repository.evaluateDailyLinkedGoals(it)
                }
                _events.send(TodayEvent.ShowMessage("Série ajoutée (+${NumberFormatters.formatClean(action.value)})"))
                repository.ensureTasksGeneratedForDate(curDate)
            }
            is TodayAction.RemoveLastWorkoutSet -> viewModelScope.launch {
                extrasRepository.removeLastWorkoutSet(action.taskId) {
                    repository.evaluateDailyLinkedGoals(it)
                }
            }
        }
    }

    private fun startRestTimer(label: String, seconds: Int, totalOverride: Int? = null) {
        timerJob?.cancel()
        val safeSec = seconds.coerceIn(5, 600)
        val total = totalOverride ?: safeSec
        _restTimer.value = WorkoutRestTimerState(
            label = label,
            totalSeconds = total,
            remainingSeconds = safeSec,
            isRunning = true
        )
        timerJob = viewModelScope.launch {
            while (_restTimer.value?.isRunning == true) {
                delay(1000L)
                val cur = _restTimer.value
                if (cur != null && cur.isRunning) {
                    val next = cur.remainingSeconds - 1
                    if (next <= 0) {
                        _restTimer.value = null
                        _events.send(TodayEvent.RestTimerFinished(cur.label))
                    } else {
                        _restTimer.value = cur.copy(remainingSeconds = next)
                    }
                }
            }
        }
    }

    private fun buildFoodMacroHints(
        tasks: List<DailyTaskInstance>,
        foodById: Map<Long, FoodItem>,
        targets: DailyTargets
    ): Map<Long, String> = buildMap {
        tasks.forEach { task ->
            val food = task.linkedFoodId?.let { foodById[it] } ?: return@forEach
            val amount = task.linkedFoodAmountGramsOrMl ?: task.targetValue
            val nut = NutritionCalculator.computeFoodNutrition(food, amount)
            val nutPct = NutritionCalculator.computeDailyPercentages(nut, targets)
            put(
                task.id,
                buildString {
                    append("${nut.kcal.roundToInt()} kcal (${NumberFormatters.formatPercent(nutPct.kcalPct)})")
                    append(" · P ${NumberFormatters.formatClean(nut.proteinG)}g (${NumberFormatters.formatPercent(nutPct.proteinPct)})")
                    append(" · G ${NumberFormatters.formatClean(nut.carbsG)}g")
                    append(" · L ${NumberFormatters.formatClean(nut.fatsG)}g (${NumberFormatters.formatPercent(nutPct.fatsPct)})")
                    if (nut.calciumMg > 10.0) {
                        append(" · Ca ${NumberFormatters.formatPercent(nutPct.calciumPct)}")
                    }
                }
            )
        }
    }

    private fun buildPresets(type: TaskType, step: Double): List<Double> = when (type) {
        TaskType.HYDRATION -> listOf(200.0, 250.0, 330.0, 500.0)
        TaskType.INCREMENTAL -> listOf(1.0, step, step * 2).distinct().sorted()
        else -> emptyList()
    }

    private data class DayBundle(
        val date: LocalDate,
        val weekStart: LocalDate,
        val tasks: List<DailyTaskInstance>,
        val logs: List<FoodLogEntry>,
        val override: DayOverride?,
        val weekTasks: List<DailyTaskInstance>,
        val weekLogs: List<FoodLogEntry>,
        val weekOverrides: List<DayOverride>,
        val recentHistory: List<DailyTaskInstance>
    )

    private data class MetaBundle(
        val filter: TaskFilterTab,
        val sheet: TodaySheetState,
        val dismissedIds: Set<Long>,
        val timer: WorkoutRestTimerState?,
        val updateState: UpdateCheckState
    )
}

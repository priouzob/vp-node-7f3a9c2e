package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.pureWaterMl
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekDaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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

sealed interface PlannerSheetState {
    data object None : PlannerSheetState
    data object DuplicateDay : PlannerSheetState
    data class EditTask(val task: DailyTaskInstance) : PlannerSheetState
    data class DuplicateTask(val task: DailyTaskInstance) : PlannerSheetState
    data object SaveBlueprint : PlannerSheetState
    data class ApplyBlueprint(val blueprint: DayBlueprint) : PlannerSheetState
    data class EditTemplate(val template: TaskTemplate?) : PlannerSheetState
}

data class PlannerUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val weekStart: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val weekSummaries: List<WeekDaySummary> = emptyList(),
    val dayTasks: List<DailyTaskInstance> = emptyList(),
    val dayOverride: DayOverride? = null,
    val templates: List<TaskTemplate> = emptyList(),
    val blueprints: List<DayBlueprint> = emptyList(),
    val foods: List<FoodItem> = emptyList(),
    val sheetState: PlannerSheetState = PlannerSheetState.None
)

sealed interface PlannerAction {
    data class SelectDate(val date: LocalDate) : PlannerAction
    data class ShiftWeek(val weeksDelta: Long) : PlannerAction
    data class ToggleRestDay(val isRestDay: Boolean) : PlannerAction
    data class OpenSheet(val sheet: PlannerSheetState) : PlannerAction
    data object CloseSheet : PlannerAction
    data class DuplicateDay(
        val targetDates: List<LocalDate>,
        val includeSportTasks: Boolean,
        val sportMultiplier: Double
    ) : PlannerAction
    data class DuplicateTask(
        val source: DailyTaskInstance,
        val targetDates: List<LocalDate>,
        val newTitle: String?,
        val newTargetValue: Double?,
        val progressiveDelta: Double
    ) : PlannerAction
    data class SaveBlueprint(val name: String, val description: String) : PlannerAction
    data class ApplyBlueprint(val blueprint: DayBlueprint, val targetDates: List<LocalDate>) : PlannerAction
    data class DeleteBlueprint(val blueprintId: Long) : PlannerAction
    data class SaveTemplate(val template: TaskTemplate) : PlannerAction
    data class DeleteTemplate(val templateId: Long) : PlannerAction
    data class DeleteTask(val taskId: Long) : PlannerAction
    data class UpdateTask(val updated: DailyTaskInstance) : PlannerAction
}

sealed interface PlannerEvent {
    data class ShowMessage(val message: String) : PlannerEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val repository: VitalPulseRepository
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _sheetState = MutableStateFlow<PlannerSheetState>(PlannerSheetState.None)
    private val _events = Channel<PlannerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val rangeFlow = _selectedDate.flatMapLatest { date ->
        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        combine(
            repository.observeTasksForDate(date),
            repository.observeDayOverride(date),
            repository.observeTasksInRange(weekStart, weekEnd),
            repository.observeLogsInRange(weekStart, weekEnd),
            repository.observeOverridesInRange(weekStart, weekEnd)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            WeekBundle(
                selectedDate = date,
                weekStart = weekStart,
                dayTasks = arr[0] as List<DailyTaskInstance>,
                dayOverride = arr[1] as DayOverride?,
                weekTasks = arr[2] as List<DailyTaskInstance>,
                weekLogs = arr[3] as List<FoodLogEntry>,
                weekOverrides = arr[4] as List<DayOverride>
            )
        }
    }

    val uiState: StateFlow<PlannerUiState> = combine(
        rangeFlow,
        repository.observeTemplates(),
        repository.observeBlueprints(),
        repository.observeAllFoods(),
        _sheetState
    ) { bundle, templates, blueprints, foods, sheet ->
        val overridesByDay = bundle.weekOverrides.associateBy { it.dateEpochDay }
        val summaries = (0L..6L).map { offset ->
            val d = bundle.weekStart.plusDays(offset)
            val epoch = d.toEpochDay()
            val dTasks = bundle.weekTasks.filter { it.dateEpochDay == epoch && !it.isSkippedForRest }
            val dLogs = bundle.weekLogs.filter { it.dateEpochDay == epoch }
            WeekDaySummary(
                dateEpochDay = epoch,
                isRestDay = overridesByDay[epoch]?.isRestDay == true,
                totalTasks = dTasks.size,
                completedTasks = dTasks.count { it.isCompleted },
                waterMl = dLogs.sumOf { it.pureWaterMl() },
                kcal = dLogs.sumOf { it.nutrition.kcal }.roundToInt()
            )
        }
        PlannerUiState(
            selectedDate = bundle.selectedDate,
            weekStart = bundle.weekStart,
            weekSummaries = summaries,
            dayTasks = bundle.dayTasks,
            dayOverride = bundle.dayOverride,
            templates = templates,
            blueprints = blueprints,
            foods = foods,
            sheetState = sheet
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(30_000),
            initialValue = PlannerUiState()
        )

    fun onAction(action: PlannerAction) {
        when (action) {
            is PlannerAction.SelectDate -> {
                _selectedDate.value = action.date
                viewModelScope.launch { repository.ensureTasksGeneratedForDate(action.date) }
            }
            is PlannerAction.ShiftWeek -> {
                val target = _selectedDate.value.plusWeeks(action.weeksDelta)
                _selectedDate.value = target
                viewModelScope.launch { repository.ensureTasksGeneratedForDate(target) }
            }
            is PlannerAction.ToggleRestDay -> viewModelScope.launch {
                repository.setDayRestOverride(_selectedDate.value, action.isRestDay)
                _events.send(
                    PlannerEvent.ShowMessage(
                        if (action.isRestDay) "Jour de repos configuré" else "Journée active configurée"
                    )
                )
            }
            is PlannerAction.OpenSheet -> _sheetState.value = action.sheet
            PlannerAction.CloseSheet -> _sheetState.value = PlannerSheetState.None
            is PlannerAction.DuplicateDay -> viewModelScope.launch {
                val inserted = repository.duplicateDayToDates(
                    sourceDate = _selectedDate.value,
                    targetDates = action.targetDates,
                    includeSportTasks = action.includeSportTasks,
                    sportMultiplier = action.sportMultiplier
                )
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("$inserted tâche(s) étendue(s) sur le planning"))
            }
            is PlannerAction.DuplicateTask -> viewModelScope.launch {
                val count = repository.duplicateTaskToDates(
                    source = action.source,
                    targetDates = action.targetDates,
                    newTitle = action.newTitle,
                    newTargetValue = action.newTargetValue,
                    progressiveStepDeltaPerDay = action.progressiveDelta
                )
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("Tâche adaptée et copiée sur $count jour(s)"))
            }
            is PlannerAction.SaveBlueprint -> viewModelScope.launch {
                repository.saveDayAsBlueprint(_selectedDate.value, action.name, action.description)
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("Modèle \"${action.name}\" sauvegardé"))
            }
            is PlannerAction.ApplyBlueprint -> viewModelScope.launch {
                repository.applyBlueprintToDates(action.blueprint, action.targetDates)
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("Modèle appliqué sur ${action.targetDates.size} jour(s)"))
            }
            is PlannerAction.DeleteBlueprint -> viewModelScope.launch {
                repository.deleteBlueprint(action.blueprintId)
            }
            is PlannerAction.SaveTemplate -> viewModelScope.launch {
                repository.saveTemplate(action.template)
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("Routine récurrente enregistrée"))
            }
            is PlannerAction.DeleteTemplate -> viewModelScope.launch {
                repository.deleteTemplate(action.templateId)
            }
            is PlannerAction.DeleteTask -> viewModelScope.launch {
                repository.deleteTaskInstance(action.taskId)
            }
            is PlannerAction.UpdateTask -> viewModelScope.launch {
                repository.updateTaskInstance(action.updated)
                _sheetState.value = PlannerSheetState.None
                _events.send(PlannerEvent.ShowMessage("Tâche mise à jour"))
            }
        }
    }

    private data class WeekBundle(
        val selectedDate: LocalDate,
        val weekStart: LocalDate,
        val dayTasks: List<DailyTaskInstance>,
        val dayOverride: DayOverride?,
        val weekTasks: List<DailyTaskInstance>,
        val weekLogs: List<FoodLogEntry>,
        val weekOverrides: List<DayOverride>
    )
}

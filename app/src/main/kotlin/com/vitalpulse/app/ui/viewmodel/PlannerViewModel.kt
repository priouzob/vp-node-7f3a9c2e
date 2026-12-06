package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.WorkoutPlannerEngine
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseDefinition
import com.vitalpulse.app.domain.model.FoodItem
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.GeneratedWorkoutPlan
import com.vitalpulse.app.domain.model.GeneratedWorkoutSession
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.SportCoachConfig
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeekDaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val sheetState: PlannerSheetState = PlannerSheetState.None,
    val profile: UserProfile = UserProfile(),
    val targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    val sportEquipment: EquipmentMode = EquipmentMode.BODYWEIGHT,
    val sportIntent: SportIntent = SportIntent.AUTO_GUIDE,
    val sportFocus: MuscleFocus = MuscleFocus.FULL_BODY,
    val sportDaysPerWeek: Int = 3,
    val sportDurationMinutes: Int = 35,
    val workoutPlan: GeneratedWorkoutPlan? = null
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
    data class UpdateSportConfig(
        val equipment: EquipmentMode,
        val intent: SportIntent,
        val focus: MuscleFocus,
        val daysPerWeek: Int,
        val durationMinutes: Int
    ) : PlannerAction
    data object RegenerateSportPlan : PlannerAction
    data class SwapSportExercise(val dayNumber: Int, val exerciseId: String) : PlannerAction
    data class SendSessionToToday(val session: GeneratedWorkoutSession) : PlannerAction
    data class ScheduleSportWeek(val plan: GeneratedWorkoutPlan) : PlannerAction
    data class AddSingleExerciseToToday(val exercise: ExerciseDefinition) : PlannerAction
    data class CreateSportGoal(val session: GeneratedWorkoutSession) : PlannerAction
}

sealed interface PlannerEvent {
    data class ShowMessage(val message: String) : PlannerEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val configStore: SecureUpdaterConfigStore
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _sheetState = MutableStateFlow<PlannerSheetState>(PlannerSheetState.None)
    private val _variationSeed = MutableStateFlow(0L)
    private val _sessionOverrides = MutableStateFlow<Map<Int, GeneratedWorkoutSession>>(emptyMap())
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

    private val sportFlow = combine(
        repository.observeProfile(),
        configStore.sportCoachConfig,
        _variationSeed,
        _sessionOverrides
    ) { profile, cfg, seed, overrides ->
        val targets = NutritionCalculator.calculateDailyTargets(profile)
        val rawPlan = WorkoutPlannerEngine.generateProgram(
            profile = profile,
            targets = targets,
            equipment = cfg.equipment,
            intent = cfg.intent,
            focus = cfg.focus,
            daysPerWeek = cfg.daysPerWeek,
            durationMinutes = cfg.durationMinutes,
            variationSeed = seed
        )
        val patchedPlan = if (overrides.isEmpty()) {
            rawPlan
        } else {
            rawPlan.copy(
                sessions = rawPlan.sessions.map { sess ->
                    overrides[sess.dayNumber] ?: sess
                }
            )
        }
        SportBundle(
            profile = profile,
            targets = targets,
            config = cfg,
            plan = patchedPlan
        )
    }

    private val overlayAndSportFlow = combine(_sheetState, sportFlow) { sheet, sport ->
        sheet to sport
    }

    val uiState: StateFlow<PlannerUiState> = combine(
        rangeFlow,
        repository.observeTemplates(),
        repository.observeBlueprints(),
        repository.observeAllFoods(),
        overlayAndSportFlow
    ) { bundle, templates, blueprints, foods, (sheet, sport) ->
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
                waterMl = dLogs.sumOf { it.nutrition.waterMl },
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
            sheetState = sheet,
            profile = sport.profile,
            targets = sport.targets,
            sportEquipment = sport.config.equipment,
            sportIntent = sport.config.intent,
            sportFocus = sport.config.focus,
            sportDaysPerWeek = sport.config.daysPerWeek,
            sportDurationMinutes = sport.config.durationMinutes,
            workoutPlan = sport.plan
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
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
            is PlannerAction.UpdateSportConfig -> {
                configStore.saveSportCoachConfig(
                    SportCoachConfig(
                        equipment = action.equipment,
                        intent = action.intent,
                        focus = action.focus,
                        daysPerWeek = action.daysPerWeek,
                        durationMinutes = action.durationMinutes
                    )
                )
                _sessionOverrides.value = emptyMap()
            }
            PlannerAction.RegenerateSportPlan -> {
                _variationSeed.update { it + 1L }
                _sessionOverrides.value = emptyMap()
            }
            is PlannerAction.SwapSportExercise -> {
                val curPlan = uiState.value.workoutPlan ?: return
                val targetSess = curPlan.sessions.firstOrNull { it.dayNumber == action.dayNumber } ?: return
                val swapped = WorkoutPlannerEngine.swapSingleExercise(
                    session = targetSess,
                    targetExerciseId = action.exerciseId,
                    equipment = uiState.value.sportEquipment,
                    effectiveIntent = curPlan.effectiveIntent,
                    profile = uiState.value.profile
                )
                _sessionOverrides.update { it + (action.dayNumber to swapped) }
            }
            is PlannerAction.SendSessionToToday -> viewModelScope.launch {
                val today = LocalDate.now()
                val epochDay = today.toEpochDay()
                action.session.exercises.forEachIndexed { idx, item ->
                    val ex = item.exercise
                    val isMin = ex.defaultUnit == "min"
                    val target = if (isMin) item.targetPerSet.toDouble() else (item.sets * item.targetPerSet).toDouble()
                    val step = if (isMin) item.targetPerSet.toDouble() else item.targetPerSet.toDouble()
                    repository.addCustomTaskInstance(
                        DailyTaskInstance(
                            dateEpochDay = epochDay,
                            title = ex.name,
                            notes = "${item.sets}×${item.targetPerSet} ${item.unit} · Repos ${item.restSeconds}s — ${ex.cueFr}",
                            category = TaskCategory.SPORT,
                            taskType = if (isMin) TaskType.CHECKBOX else TaskType.INCREMENTAL,
                            targetValue = target,
                            unit = item.unit,
                            stepValue = step,
                            quickPresets = if (isMin) emptyList() else listOf(step, step * 2),
                            skipOnRestDays = true,
                            sortOrder = 200 + idx
                        )
                    )
                }
                _events.send(PlannerEvent.ShowMessage("Séance « ${action.session.title} » envoyée à Aujourd'hui !"))
            }
            is PlannerAction.ScheduleSportWeek -> viewModelScope.launch {
                action.plan.sessions.forEachIndexed { idx, session ->
                    val summary = session.exercises.joinToString(" · ") {
                        "${it.exercise.name} (${it.sets}×${it.targetPerSet}${it.unit})"
                    }
                    repository.saveTemplate(
                        TaskTemplate(
                            title = "${session.title} (~${session.estimatedMinutes} min)",
                            notes = summary,
                            category = TaskCategory.SPORT,
                            taskType = TaskType.CHECKBOX,
                            targetValue = 1.0,
                            unit = "séance",
                            daysOfWeekMask = session.weekMaskBit,
                            skipOnRestDays = true,
                            sortOrder = 150 + idx
                        )
                    )
                }
                repository.ensureTasksGeneratedForDate(_selectedDate.value)
                repository.ensureTasksGeneratedForDate(LocalDate.now())
                _events.send(PlannerEvent.ShowMessage("Programme ${action.plan.daysPerWeek} j/sem ajouté aux routines !"))
            }
            is PlannerAction.AddSingleExerciseToToday -> viewModelScope.launch {
                val ex = action.exercise
                val isMin = ex.defaultUnit == "min"
                val setsDefault = if (isMin) 1 else 3
                val target = ex.baseQuantity * setsDefault
                repository.addCustomTaskInstance(
                    DailyTaskInstance(
                        dateEpochDay = LocalDate.now().toEpochDay(),
                        title = ex.name,
                        notes = ex.cueFr,
                        category = TaskCategory.SPORT,
                        taskType = if (isMin) TaskType.CHECKBOX else TaskType.INCREMENTAL,
                        targetValue = target,
                        unit = ex.defaultUnit,
                        stepValue = ex.stepValue,
                        quickPresets = if (isMin) emptyList() else listOf(ex.baseQuantity, ex.baseQuantity * 2),
                        skipOnRestDays = true,
                        sortOrder = 250
                    )
                )
                _events.send(PlannerEvent.ShowMessage("« ${ex.name} » ajouté à Aujourd'hui"))
            }
            is PlannerAction.CreateSportGoal -> viewModelScope.launch {
                repository.saveGoal(
                    GoalItem(
                        title = "Tenir : ${action.session.title}",
                        description = "${action.session.exercises.size} exercices · ~${action.session.estimatedKcalBurned} kcal/séance",
                        category = GoalCategory.SPORT,
                        goalType = GoalType.NUMERIC_TARGET,
                        currentValue = 0.0,
                        targetValue = 12.0,
                        unit = "séances",
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
                _events.send(PlannerEvent.ShowMessage("Objectif Sport ajouté dans l'onglet Objectifs !"))
            }
        }
    }

    private data class SportBundle(
        val profile: UserProfile,
        val targets: DailyTargets,
        val config: SportCoachConfig,
        val plan: GeneratedWorkoutPlan
    )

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

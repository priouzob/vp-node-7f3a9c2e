package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.WorkoutPlannerEngine
import com.vitalpulse.app.domain.model.CompletedExerciseLog
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseDefinition
import com.vitalpulse.app.domain.model.GeneratedWorkoutPlan
import com.vitalpulse.app.domain.model.GeneratedWorkoutSession
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.PlannedExerciseItem
import com.vitalpulse.app.domain.model.SportCoachConfig
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WorkoutSessionLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

data class LiveExerciseProgress(
    val completedSets: Int = 0,
    val targetReps: Int = 12,
    val loadKg: Double = 0.0
)

data class SportRestTimerState(
    val label: String = "",
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val isRunning: Boolean = false
)

data class SportUiState(
    val profile: UserProfile = UserProfile(),
    val targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    val config: SportCoachConfig = SportCoachConfig(),
    val workoutPlan: GeneratedWorkoutPlan? = null,
    val selectedDayNumber: Int = 1,
    val activeSession: GeneratedWorkoutSession? = null,
    val liveProgress: Map<String, LiveExerciseProgress> = emptyMap(),
    val restTimer: SportRestTimerState = SportRestTimerState(),
    val workoutLogs: List<WorkoutSessionLog> = emptyList(),
    val weeklyWorkoutsCount: Int = 0,
    val weeklyKcalBurned: Int = 0,
    val weeklyMinutesTrained: Int = 0
)

sealed interface SportAction {
    data class UpdateConfig(
        val equipment: EquipmentMode,
        val intent: SportIntent,
        val focus: MuscleFocus,
        val daysPerWeek: Int,
        val durationMinutes: Int
    ) : SportAction
    data object RegeneratePlan : SportAction
    data class SelectProgramDay(val dayNumber: Int) : SportAction
    data class SwapExercise(val dayNumber: Int, val exerciseId: String) : SportAction
    data class StartSession(val session: GeneratedWorkoutSession) : SportAction
    data class AddCatalogExerciseToActiveSession(val exercise: ExerciseDefinition) : SportAction
    data class RemoveExerciseFromActiveSession(val exerciseId: String) : SportAction
    data class CompleteSet(
        val exerciseId: String,
        val exerciseName: String,
        val defaultSets: Int,
        val defaultReps: Int,
        val restSeconds: Int
    ) : SportAction
    data class UndoSet(val exerciseId: String) : SportAction
    data class AdjustExerciseReps(val exerciseId: String, val delta: Int, val baseReps: Int) : SportAction
    data class AdjustExerciseLoad(val exerciseId: String, val deltaKg: Double) : SportAction
    data class StartRestTimer(val label: String, val seconds: Int) : SportAction
    data object ToggleRestTimerPause : SportAction
    data class AddRestTimerSeconds(val extra: Int) : SportAction
    data object StopRestTimer : SportAction
    data object FinishActiveWorkout : SportAction
    data class CreateSportGoal(val session: GeneratedWorkoutSession) : SportAction
    data class ScheduleWeekToRoutines(val plan: GeneratedWorkoutPlan) : SportAction
    data class DeleteWorkoutLog(val logId: Long) : SportAction
}

sealed interface SportEvent {
    data class ShowMessage(val message: String) : SportEvent
    data class NavigateToSubTab(val index: Int) : SportEvent
    data object RestTimerFinished : SportEvent
}

@HiltViewModel
class SportViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val configStore: SecureUpdaterConfigStore
) : ViewModel() {

    private val _variationSeed = MutableStateFlow(0L)
    private val _selectedDayNumber = MutableStateFlow(1)
    private val _swappedSessions = MutableStateFlow<Map<Int, GeneratedWorkoutSession>>(emptyMap())
    private val _customLiveSession = MutableStateFlow<GeneratedWorkoutSession?>(null)
    private val _liveProgress = MutableStateFlow<Map<String, LiveExerciseProgress>>(emptyMap())
    private val _restTimer = MutableStateFlow(SportRestTimerState())
    private var timerJob: Job? = null

    private val _events = Channel<SportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val coachCoreFlow = combine(
        repository.observeProfile(),
        configStore.sportCoachConfig,
        _variationSeed,
        _selectedDayNumber,
        _swappedSessions
    ) { profile, cfg, seed, selectedDay, swaps ->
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
        val patchedPlan = if (swaps.isEmpty()) {
            rawPlan
        } else {
            rawPlan.copy(
                sessions = rawPlan.sessions.map { sess -> swaps[sess.dayNumber] ?: sess }
            )
        }
        val safeDay = selectedDay.coerceIn(1, patchedPlan.daysPerWeek.coerceAtLeast(1))
        CoachCoreBundle(profile, targets, cfg, patchedPlan, safeDay)
    }.flowOn(Dispatchers.Default)

    private val weeklyWorkoutLogsFlow = configStore.workoutLogs.map { logs ->
        val weekFields = WeekFields.of(Locale.FRANCE)
        val today = LocalDate.now()
        val curWeek = today.get(weekFields.weekOfWeekBasedYear())
        val curYear = today.get(weekFields.weekBasedYear())
        val weekLogs = logs.filter { log ->
            val d = LocalDate.ofEpochDay(log.dateEpochDay)
            d.get(weekFields.weekOfWeekBasedYear()) == curWeek && d.get(weekFields.weekBasedYear()) == curYear
        }
        Triple(logs, weekLogs.size, weekLogs.sumOf { it.estimatedKcalBurned } to weekLogs.sumOf { it.durationMinutes })
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<SportUiState> = combine(
        coachCoreFlow,
        _customLiveSession,
        _liveProgress,
        _restTimer,
        weeklyWorkoutLogsFlow
    ) { core, customLive, progress, timer, logsTriple ->
        val defaultSession = core.plan.sessions.firstOrNull { it.dayNumber == core.selectedDay }
            ?: core.plan.sessions.firstOrNull()
        val effectiveLive = customLive ?: defaultSession
        val (logs, weeklyCount, weeklyKcalAndMin) = logsTriple

        SportUiState(
            profile = core.profile,
            targets = core.targets,
            config = core.cfg,
            workoutPlan = core.plan,
            selectedDayNumber = core.selectedDay,
            activeSession = effectiveLive,
            liveProgress = progress,
            restTimer = timer,
            workoutLogs = logs,
            weeklyWorkoutsCount = weeklyCount,
            weeklyKcalBurned = weeklyKcalAndMin.first,
            weeklyMinutesTrained = weeklyKcalAndMin.second
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(30_000),
            initialValue = SportUiState()
        )

    fun onAction(action: SportAction) {
        when (action) {
            is SportAction.UpdateConfig -> {
                configStore.saveSportCoachConfig(
                    SportCoachConfig(
                        equipment = action.equipment,
                        intent = action.intent,
                        focus = action.focus,
                        daysPerWeek = action.daysPerWeek,
                        durationMinutes = action.durationMinutes
                    )
                )
                _swappedSessions.value = emptyMap()
                _customLiveSession.value = null
                _liveProgress.value = emptyMap()
            }
            SportAction.RegeneratePlan -> {
                _variationSeed.update { it + 1L }
                _swappedSessions.value = emptyMap()
                _customLiveSession.value = null
                _liveProgress.value = emptyMap()
            }
            is SportAction.SelectProgramDay -> {
                _selectedDayNumber.value = action.dayNumber
                _customLiveSession.value = null
                _liveProgress.value = emptyMap()
            }
            is SportAction.SwapExercise -> {
                val cur = uiState.value
                val targetSess = cur.workoutPlan?.sessions?.firstOrNull { it.dayNumber == action.dayNumber } ?: return
                val swapped = WorkoutPlannerEngine.swapSingleExercise(
                    session = targetSess,
                    targetExerciseId = action.exerciseId,
                    equipment = cur.config.equipment,
                    effectiveIntent = cur.workoutPlan.effectiveIntent,
                    profile = cur.profile
                )
                _swappedSessions.update { it + (action.dayNumber to swapped) }
                if (_customLiveSession.value?.dayNumber == action.dayNumber) {
                    _customLiveSession.value = swapped
                }
            }
            is SportAction.StartSession -> {
                _selectedDayNumber.value = action.session.dayNumber
                _customLiveSession.value = action.session
                _liveProgress.value = emptyMap()
                viewModelScope.launch { _events.send(SportEvent.NavigateToSubTab(1)) }
            }
            is SportAction.AddCatalogExerciseToActiveSession -> {
                val cur = uiState.value
                val base = _customLiveSession.value ?: cur.activeSession ?: GeneratedWorkoutSession(
                    dayNumber = 1,
                    dayLabel = "Libre",
                    title = "Séance personnalisée",
                    weekMaskBit = 0,
                    estimatedMinutes = 30,
                    estimatedKcalBurned = 220,
                    exercises = emptyList()
                )
                if (base.exercises.any { it.exercise.id == action.exercise.id }) {
                    viewModelScope.launch {
                        _events.send(SportEvent.ShowMessage("« ${action.exercise.name} » est déjà dans votre séance"))
                    }
                    return
                }
                val ex = action.exercise
                val sets = if (ex.defaultUnit == "min") 1 else 3
                val reps = ex.baseQuantity.roundToInt()
                val restSec = if (ex.isCompound) 90 else 60
                val newItem = PlannedExerciseItem(
                    exercise = ex,
                    sets = sets,
                    targetPerSet = reps,
                    unit = ex.defaultUnit,
                    restSeconds = restSec,
                    noteFr = "$sets × $reps ${ex.defaultUnit} · Repos ${restSec}s · ${ex.cueFr}"
                )
                val updatedList = base.exercises + newItem
                val newMinutes = (updatedList.size * 7).coerceIn(15, 75)
                val avgMet = updatedList.map { it.exercise.metValue }.average().takeIf { !it.isNaN() } ?: 5.5
                val newKcal = (avgMet * cur.profile.weightKg.coerceIn(40.0, 200.0) * (newMinutes / 60.0) * 0.88).roundToInt()
                _customLiveSession.value = base.copy(
                    exercises = updatedList,
                    estimatedMinutes = newMinutes,
                    estimatedKcalBurned = newKcal
                )
                viewModelScope.launch {
                    _events.send(SportEvent.ShowMessage("« ${ex.name} » ajouté à votre séance active !"))
                }
            }
            is SportAction.RemoveExerciseFromActiveSession -> {
                val base = _customLiveSession.value ?: uiState.value.activeSession ?: return
                val filtered = base.exercises.filterNot { it.exercise.id == action.exerciseId }
                _customLiveSession.value = base.copy(exercises = filtered)
            }
            is SportAction.CompleteSet -> {
                _liveProgress.update { map ->
                    val old = map[action.exerciseId] ?: LiveExerciseProgress(
                        completedSets = 0,
                        targetReps = action.defaultReps
                    )
                    val nextSets = (old.completedSets + 1).coerceAtMost(action.defaultSets.coerceAtLeast(1) + 4)
                    map + (action.exerciseId to old.copy(completedSets = nextSets))
                }
                if (action.restSeconds > 0) {
                    launchRestTimer(action.exerciseName, action.restSeconds)
                }
            }
            is SportAction.UndoSet -> {
                _liveProgress.update { map ->
                    val old = map[action.exerciseId] ?: return@update map
                    map + (action.exerciseId to old.copy(completedSets = (old.completedSets - 1).coerceAtLeast(0)))
                }
            }
            is SportAction.AdjustExerciseReps -> {
                _liveProgress.update { map ->
                    val old = map[action.exerciseId] ?: LiveExerciseProgress(targetReps = action.baseReps)
                    val next = (old.targetReps + action.delta).coerceIn(1, 200)
                    map + (action.exerciseId to old.copy(targetReps = next))
                }
            }
            is SportAction.AdjustExerciseLoad -> {
                _liveProgress.update { map ->
                    val old = map[action.exerciseId] ?: LiveExerciseProgress()
                    val next = ((old.loadKg + action.deltaKg).coerceIn(0.0, 400.0) * 2.0).roundToInt() / 2.0
                    map + (action.exerciseId to old.copy(loadKg = next))
                }
            }
            is SportAction.StartRestTimer -> launchRestTimer(action.label, action.seconds)
            SportAction.ToggleRestTimerPause -> {
                val cur = _restTimer.value
                if (cur.isRunning) {
                    timerJob?.cancel()
                    _restTimer.update { it.copy(isRunning = false) }
                } else if (cur.remainingSeconds > 0) {
                    resumeTimer()
                }
            }
            is SportAction.AddRestTimerSeconds -> {
                _restTimer.update { cur ->
                    val updatedRem = (cur.remainingSeconds + action.extra).coerceAtLeast(1)
                    val updatedTot = maxOf(cur.totalSeconds, updatedRem)
                    cur.copy(remainingSeconds = updatedRem, totalSeconds = updatedTot)
                }
            }
            SportAction.StopRestTimer -> {
                timerJob?.cancel()
                _restTimer.value = SportRestTimerState()
            }
            SportAction.FinishActiveWorkout -> finishActiveWorkout()
            is SportAction.CreateSportGoal -> viewModelScope.launch {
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
                _events.send(SportEvent.ShowMessage("Objectif Sport ajouté dans l'onglet Objectifs !"))
            }
            is SportAction.ScheduleWeekToRoutines -> viewModelScope.launch {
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
                repository.ensureTasksGeneratedForDate(LocalDate.now())
                _events.send(SportEvent.ShowMessage("Programme ${action.plan.daysPerWeek} j/sem synchronisé avec Planning !"))
            }
            is SportAction.DeleteWorkoutLog -> configStore.deleteWorkoutLog(action.logId)
        }
    }

    private fun finishActiveWorkout() {
        val state = uiState.value
        val session = state.activeSession ?: return
        val progress = state.liveProgress
        val completedSetsTotal = session.exercises.sumOf { item ->
            val p = progress[item.exercise.id]
            p?.completedSets ?: item.sets
        }
        val plannedSetsTotal = session.exercises.sumOf { it.sets }.coerceAtLeast(1)
        val completionRatio = if (progress.isEmpty()) {
            1.0
        } else {
            val done = session.exercises.sumOf { progress[it.exercise.id]?.completedSets ?: 0 }
            (done.toDouble() / plannedSetsTotal.toDouble()).coerceIn(0.25, 1.3)
        }
        val kcalBurned = (session.estimatedKcalBurned * completionRatio).roundToInt().coerceAtLeast(45)
        val duration = (session.estimatedMinutes * completionRatio).roundToInt().coerceAtLeast(10)

        val exLogs = session.exercises.map { item ->
            val p = progress[item.exercise.id]
            val setsDone = if (progress.isEmpty()) item.sets else (p?.completedSets ?: 0)
            CompletedExerciseLog(
                exerciseId = item.exercise.id,
                name = item.exercise.name,
                completedSets = setsDone,
                repsPerSet = p?.targetReps ?: item.targetPerSet,
                loadKg = p?.loadKg ?: 0.0,
                unit = item.unit
            )
        }.filter { it.completedSets > 0 }

        val log = WorkoutSessionLog(
            dateEpochDay = LocalDate.now().toEpochDay(),
            completedAtMillis = System.currentTimeMillis(),
            sessionTitle = session.title,
            equipment = state.config.equipment,
            durationMinutes = duration,
            estimatedKcalBurned = kcalBurned,
            totalSetsCompleted = if (progress.isEmpty()) completedSetsTotal else exLogs.sumOf { it.completedSets },
            exerciseLogs = exLogs
        )
        configStore.recordWorkoutLog(log)
        timerJob?.cancel()
        _restTimer.value = SportRestTimerState()
        _liveProgress.value = emptyMap()
        _customLiveSession.value = null

        viewModelScope.launch {
            _events.send(SportEvent.ShowMessage("Séance terminée ! +$kcalBurned kcal brûlées ajoutées au bilan du jour."))
            _events.send(SportEvent.NavigateToSubTab(3))
        }
    }

    private fun launchRestTimer(label: String, seconds: Int) {
        timerJob?.cancel()
        val safeSec = seconds.coerceIn(10, 600)
        _restTimer.value = SportRestTimerState(
            label = label,
            remainingSeconds = safeSec,
            totalSeconds = safeSec,
            isRunning = true
        )
        resumeTimer()
    }

    private fun resumeTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            _restTimer.update { it.copy(isRunning = true) }
            while (_restTimer.value.remainingSeconds > 0 && _restTimer.value.isRunning) {
                delay(1_000L)
                val cur = _restTimer.value
                if (!cur.isRunning) break
                val next = (cur.remainingSeconds - 1).coerceAtLeast(0)
                _restTimer.value = cur.copy(remainingSeconds = next, isRunning = next > 0)
                if (next == 0) {
                    _events.send(SportEvent.RestTimerFinished)
                    break
                }
            }
        }
    }

    private data class CoachCoreBundle(
        val profile: UserProfile,
        val targets: DailyTargets,
        val cfg: SportCoachConfig,
        val plan: GeneratedWorkoutPlan,
        val selectedDay: Int
    )
}

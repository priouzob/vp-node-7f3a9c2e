package com.vitalpulse.app.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.calculator.ExerciseCatalog
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.WorkoutPlannerEngine
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseDefinition
import com.vitalpulse.app.domain.model.ExerciseMuscleGroup
import com.vitalpulse.app.domain.model.GeneratedWorkoutPlan
import com.vitalpulse.app.domain.model.GeneratedWorkoutSession
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.PlannedExerciseItem
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.WorkoutSessionLog
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.WorkoutRestTimerCard
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import com.vitalpulse.app.ui.viewmodel.LiveExerciseProgress
import com.vitalpulse.app.ui.viewmodel.SportAction
import com.vitalpulse.app.ui.viewmodel.SportEvent
import com.vitalpulse.app.ui.viewmodel.SportUiState
import com.vitalpulse.app.ui.viewmodel.SportViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SportScreen(
    viewModel: SportViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SportEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is SportEvent.NavigateToSubTab -> selectedSubTab = event.index
                SportEvent.RestTimerFinished -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar("Repos terminé — prêt pour la série suivante !")
                }
            }
        }
    }

    SportScreenContent(
        state = state,
        selectedSubTab = selectedSubTab,
        onSelectSubTab = { selectedSubTab = it },
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

@Composable
fun SportScreenContent(
    state: SportUiState,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    snackbarHostState: SnackbarHostState,
    onAction: (SportAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Studio Sport",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${state.config.equipment.labelFr} · ${state.weeklyWorkoutsCount} séance(s) cette semaine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = PulseOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${state.weeklyKcalBurned} kcal/sem",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                TabRow(selectedTabIndex = selectedSubTab) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { onSelectSubTab(0) },
                        text = { Text("Coach", maxLines = 1, softWrap = false) }
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { onSelectSubTab(1) },
                        text = { Text("Séance", maxLines = 1, softWrap = false) }
                    )
                    Tab(
                        selected = selectedSubTab == 2,
                        onClick = { onSelectSubTab(2) },
                        text = { Text("Exos", maxLines = 1, softWrap = false) }
                    )
                    Tab(
                        selected = selectedSubTab == 3,
                        onClick = { onSelectSubTab(3) },
                        text = { Text("Suivi", maxLines = 1, softWrap = false) }
                    )
                }
            }

            when (selectedSubTab) {
                0 -> CoachProgramSubTab(
                    state = state,
                    onAction = onAction,
                    onBrowseExercises = { onSelectSubTab(2) }
                )
                1 -> ActiveWorkoutSubTab(
                    state = state,
                    onAction = onAction,
                    onBrowseExercises = { onSelectSubTab(2) }
                )
                2 -> ExerciseLibrarySubTab(
                    initialEquipment = state.config.equipment,
                    onAddToActive = { ex ->
                        onAction(SportAction.AddCatalogExerciseToActiveSession(ex))
                    }
                )
                else -> WorkoutHistorySubTab(
                    state = state,
                    onDeleteLog = { id -> onAction(SportAction.DeleteWorkoutLog(id)) },
                    onStartTraining = { onSelectSubTab(1) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachProgramSubTab(
    state: SportUiState,
    onAction: (SportAction) -> Unit,
    onBrowseExercises: () -> Unit
) {
    val plan = state.workoutPlan
    val activeDaySession = plan?.sessions?.firstOrNull { it.dayNumber == state.selectedDayNumber }
        ?: plan?.sessions?.firstOrNull()
    var showConfigCard by rememberSaveable { mutableStateOf(true) }
    var showSessionTips by rememberSaveable { mutableStateOf(false) }

    val weightGap = state.profile.targetWeightKg - state.profile.weightKg
    val gapText = when {
        weightGap >= 0.8 -> "+${NumberFormatters.formatClean(weightGap)} kg à prendre"
        weightGap <= -0.8 -> "${NumberFormatters.formatClean(weightGap)} kg à perdre"
        else -> "Maintien à ${NumberFormatters.formatClean(state.profile.weightKg)} kg"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "coach_hero") {
            VitalCard(
                borderColor = ProteinEmerald.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = PulseOrange,
                            modifier = Modifier.padding(12.dp).size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan?.headlineFr ?: "Programme Sport Adaptatif",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${NumberFormatters.formatClean(state.profile.weightKg)} kg → ${NumberFormatters.formatClean(state.profile.targetWeightKg)} kg ($gapText)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ProteinEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (plan != null) {
                    if (plan.rationaleFr.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = plan.rationaleFr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Synergie Nutrition : ${plan.nutritionSyncTipFr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(onClick = { onAction(SportAction.RegeneratePlan) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Varier les exos")
                    }
                    OutlinedButton(onClick = onBrowseExercises) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Catalogue (${ExerciseCatalog.exercises.size})")
                    }
                }
            }
        }

        item(key = "coach_preferences") {
            VitalCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showConfigCard = !showConfigCard },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Personnaliser matériel & objectif",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${state.config.intent.labelFr} · ${state.config.focus.labelFr} · ${state.config.daysPerWeek}j × ${state.config.durationMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (showConfigCard) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = showConfigCard) {
                    val cfg = state.config
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("1. Votre matériel disponible", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EquipmentMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = cfg.equipment == mode,
                                    onClick = {
                                        onAction(SportAction.UpdateConfig(mode, cfg.intent, cfg.focus, cfg.daysPerWeek, cfg.durationMinutes))
                                    },
                                    label = { Text(mode.labelFr, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Text("2. Discipline / Objectif", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SportIntent.entries.forEach { itemIntent ->
                                FilterChip(
                                    selected = cfg.intent == itemIntent,
                                    onClick = {
                                        onAction(SportAction.UpdateConfig(cfg.equipment, itemIntent, cfg.focus, cfg.daysPerWeek, cfg.durationMinutes))
                                    },
                                    label = { Text(itemIntent.labelFr, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Text("3. Zone ciblée", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MuscleFocus.entries.forEach { itemFocus ->
                                FilterChip(
                                    selected = cfg.focus == itemFocus,
                                    onClick = {
                                        onAction(SportAction.UpdateConfig(cfg.equipment, cfg.intent, itemFocus, cfg.daysPerWeek, cfg.durationMinutes))
                                    },
                                    label = { Text(itemFocus.labelFr, maxLines = 1, softWrap = false) }
                                )
                            }
                        }

                        Text("4. Fréquence & Durée", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(2, 3, 4, 5).forEach { d ->
                                FilterChip(
                                    selected = cfg.daysPerWeek == d,
                                    onClick = {
                                        onAction(SportAction.UpdateConfig(cfg.equipment, cfg.intent, cfg.focus, d, cfg.durationMinutes))
                                    },
                                    label = { Text("$d j/sem", maxLines = 1, softWrap = false) }
                                )
                            }
                            listOf(20, 35, 50).forEach { mins ->
                                FilterChip(
                                    selected = cfg.durationMinutes == mins,
                                    onClick = {
                                        onAction(SportAction.UpdateConfig(cfg.equipment, cfg.intent, cfg.focus, cfg.daysPerWeek, mins))
                                    },
                                    label = { Text("$mins min", maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (plan != null && activeDaySession != null) {
            item(key = "program_day_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Séances de votre semaine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(plan.sessions, key = { "prog_day_${it.dayNumber}" }) { sess ->
                            FilterChip(
                                selected = sess.dayNumber == activeDaySession.dayNumber,
                                onClick = { onAction(SportAction.SelectProgramDay(sess.dayNumber)) },
                                label = { Text("${sess.dayLabel} · J${sess.dayNumber}", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            }

            item(key = "program_active_day_card") {
                VitalCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = PulseOrange.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = activeDaySession.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "~${activeDaySession.estimatedMinutes} min · ${activeDaySession.exercises.size} exercices",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = PulseOrange, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "~${activeDaySession.estimatedKcalBurned} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (activeDaySession.warmupFr.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSessionTips = !showSessionTips }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Échauffement, progression & récup",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = if (showSessionTips) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(visible = showSessionTips) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Échauffement : ${activeDaySession.warmupFr}", style = MaterialTheme.typography.bodySmall)
                                    Text("Progression : ${activeDaySession.progressionTipFr}", style = MaterialTheme.typography.bodySmall, color = ProteinEmerald)
                                    Text(activeDaySession.postWorkoutNutritionFr, style = MaterialTheme.typography.bodySmall, color = WaterCyan)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onAction(SportAction.StartSession(activeDaySession)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Démarrer cette séance maintenant")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { onAction(SportAction.CreateSportGoal(activeDaySession)) }) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Objectif Sport")
                        }
                        OutlinedButton(onClick = { onAction(SportAction.ScheduleWeekToRoutines(plan)) }) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Synchro Planning")
                        }
                    }
                }
            }

            items(activeDaySession.exercises, key = { "coach_${activeDaySession.dayNumber}_${it.exercise.id}" }) { item ->
                CoachExercisePreviewCard(
                    item = item,
                    onSwap = { onAction(SportAction.SwapExercise(activeDaySession.dayNumber, item.exercise.id)) },
                    onAddToLive = { onAction(SportAction.AddCatalogExerciseToActiveSession(item.exercise)) }
                )
            }
        }
    }
}

@Composable
private fun ActiveWorkoutSubTab(
    state: SportUiState,
    onAction: (SportAction) -> Unit,
    onBrowseExercises: () -> Unit
) {
    val session = state.activeSession
    val plan = state.workoutPlan

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.restTimer.totalSeconds > 0) {
            item(key = "live_rest_timer") {
                WorkoutRestTimerCard(
                    label = state.restTimer.label.ifBlank { "Récupération" },
                    remainingSeconds = state.restTimer.remainingSeconds,
                    totalSeconds = state.restTimer.totalSeconds,
                    isRunning = state.restTimer.isRunning,
                    onTogglePause = { onAction(SportAction.ToggleRestTimerPause) },
                    onAddSeconds = { onAction(SportAction.AddRestTimerSeconds(it)) },
                    onStop = { onAction(SportAction.StopRestTimer) }
                )
            }
        }

        if (plan != null) {
            item(key = "live_session_switcher") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(plan.sessions, key = { "live_sw_${it.dayNumber}" }) { sess ->
                        FilterChip(
                            selected = sess.dayNumber == session?.dayNumber,
                            onClick = { onAction(SportAction.StartSession(sess)) },
                            label = { Text("${sess.dayLabel} · J${sess.dayNumber}", maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }

        if (session == null || session.exercises.isEmpty()) {
            item(key = "live_empty") {
                VitalCard {
                    Text("Aucune séance active", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choisissez une séance dans l'onglet Coach ou ajoutez des exercices du catalogue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onBrowseExercises) {
                        Text("Choisir des exercices")
                    }
                }
            }
        } else {
            val totalPlannedSets = session.exercises.sumOf { it.sets }.coerceAtLeast(1)
            val completedSets = session.exercises.sumOf { exItem ->
                state.liveProgress[exItem.exercise.id]?.completedSets ?: 0
            }

            item(key = "live_header") {
                VitalCard(borderColor = PulseOrange.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$completedSets / $totalPlannedSets séries · ~${session.estimatedKcalBurned} kcal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onBrowseExercises) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exo")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (completedSets.toFloat() / totalPlannedSets.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                        color = ProteinEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }

            items(session.exercises, key = { "live_ex_${it.exercise.id}" }) { item ->
                val prog = state.liveProgress[item.exercise.id] ?: LiveExerciseProgress(
                    completedSets = 0,
                    targetReps = item.targetPerSet,
                    loadKg = 0.0
                )
                LiveExerciseCard(
                    item = item,
                    progress = prog,
                    allowLoadKg = state.config.equipment != EquipmentMode.BODYWEIGHT && item.unit == "reps",
                    onCompleteSet = {
                        onAction(
                            SportAction.CompleteSet(
                                exerciseId = item.exercise.id,
                                exerciseName = item.exercise.name,
                                defaultSets = item.sets,
                                defaultReps = prog.targetReps,
                                restSeconds = item.restSeconds
                            )
                        )
                    },
                    onUndoSet = { onAction(SportAction.UndoSet(item.exercise.id)) },
                    onAdjustReps = { delta ->
                        onAction(SportAction.AdjustExerciseReps(item.exercise.id, delta, item.targetPerSet))
                    },
                    onAdjustLoad = { deltaKg ->
                        onAction(SportAction.AdjustExerciseLoad(item.exercise.id, deltaKg))
                    },
                    onStartTimer = {
                        onAction(SportAction.StartRestTimer(item.exercise.name, item.restSeconds))
                    },
                    onRemove = {
                        onAction(SportAction.RemoveExerciseFromActiveSession(item.exercise.id))
                    }
                )
            }

            item(key = "live_finish") {
                Button(
                    onClick = { onAction(SportAction.FinishActiveWorkout) },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Terminer & Enregistrer la séance (~${session.estimatedKcalBurned} kcal)")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveExerciseCard(
    item: PlannedExerciseItem,
    progress: LiveExerciseProgress,
    allowLoadKg: Boolean,
    onCompleteSet: () -> Unit,
    onUndoSet: () -> Unit,
    onAdjustReps: (Int) -> Unit,
    onAdjustLoad: (Double) -> Unit,
    onStartTimer: () -> Unit,
    onRemove: () -> Unit
) {
    val isDone = progress.completedSets >= item.sets
    VitalCard(
        borderColor = if (isDone) ProteinEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.exercise.muscleGroup.labelFr,
                    style = MaterialTheme.typography.labelSmall,
                    color = muscleColor(item.exercise.muscleGroup),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = item.exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.exercise.cueFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onStartTimer) {
                    Icon(Icons.Rounded.Timer, contentDescription = "Chrono repos", tint = PulseOrange)
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Close, contentDescription = "Retirer de la séance", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${progress.completedSets} / ${item.sets} séries validées · Cible ${progress.targetReps} ${item.unit}" +
                if (progress.loadKg > 0.0) " · ${NumberFormatters.formatClean(progress.loadKg)} kg" else "",
            style = MaterialTheme.typography.labelLarge,
            color = if (isDone) ProteinEmerald else PulseOrange
        )
        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Adjust reps stepper
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onAdjustReps(-1) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Moins", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${progress.targetReps} ${item.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(onClick = { onAdjustReps(1) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Plus", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (allowLoadKg) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onAdjustLoad(-2.5) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Remove, contentDescription = "-2.5 kg", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${NumberFormatters.formatClean(progress.loadKg)} kg",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(onClick = { onAdjustLoad(2.5) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "+2.5 kg", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCompleteSet,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isDone) "+1 série bonus" else "Valider série ${progress.completedSets + 1}",
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (progress.completedSets > 0) {
                OutlinedButton(onClick = onUndoSet) {
                    Text("-1")
                }
            }
        }
    }
}

@Composable
private fun CoachExercisePreviewCard(
    item: PlannedExerciseItem,
    onSwap: () -> Unit,
    onAddToLive: () -> Unit
) {
    VitalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val mColor = muscleColor(item.exercise.muscleGroup)
                    Surface(
                        color = mColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.exercise.muscleGroup.labelFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = mColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = item.exercise.equipment.labelFr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val repText = if (item.exercise.defaultUnit == "min") {
                    "${item.targetPerSet} min"
                } else {
                    "${item.sets} séries × ${item.targetPerSet} ${item.unit}"
                }
                Text(
                    text = "$repText · Repos ${item.restSeconds} s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PulseOrange,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = item.exercise.cueFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onSwap) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Remplacer", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onAddToLive) {
                    Icon(Icons.Rounded.Add, contentDescription = "Ajouter à la séance active", tint = ProteinEmerald)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseLibrarySubTab(
    initialEquipment: EquipmentMode,
    onAddToActive: (ExerciseDefinition) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var eqFilter by rememberSaveable { mutableStateOf(initialEquipment) }
    var muscleFilter by rememberSaveable { mutableStateOf<ExerciseMuscleGroup?>(null) }

    val filtered = remember(query, eqFilter, muscleFilter) {
        WorkoutPlannerEngine.filterExercisesForCatalog(query, eqFilter, muscleFilter)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "cat_search_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Rechercher parmi ${ExerciseCatalog.exercises.size} exercices...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EquipmentMode.entries.forEach { mode ->
                        FilterChip(
                            selected = eqFilter == mode,
                            onClick = { eqFilter = mode },
                            label = { Text(mode.labelFr, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "m_all") {
                        FilterChip(
                            selected = muscleFilter == null,
                            onClick = { muscleFilter = null },
                            label = { Text("Tous (${filtered.size})", maxLines = 1, softWrap = false) }
                        )
                    }
                    items(ExerciseMuscleGroup.entries, key = { it.name }) { group ->
                        FilterChip(
                            selected = muscleFilter == group,
                            onClick = { muscleFilter = if (muscleFilter == group) null else group },
                            label = { Text(group.labelFr, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }

        items(filtered, key = { "lib_${it.id}" }) { ex ->
            VitalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${ex.muscleGroup.labelFr} · ${ex.equipment.labelFr} · MET ${ex.metValue}",
                            style = MaterialTheme.typography.labelSmall,
                            color = muscleColor(ex.muscleGroup)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ex.cueFr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = { onAddToActive(ex) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Séance", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutHistorySubTab(
    state: SportUiState,
    onDeleteLog: (Long) -> Unit,
    onStartTraining: () -> Unit
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hist_summary") {
            VitalCard(borderColor = WaterCyan.copy(alpha = 0.4f)) {
                Text("Bilan hebdomadaire Sport", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SportKpiColumn("Séances", "${state.weeklyWorkoutsCount}", ProteinEmerald)
                    SportKpiColumn("Temps", "${state.weeklyMinutesTrained} min", WaterCyan)
                    SportKpiColumn("Dépense", "${state.weeklyKcalBurned} kcal", PulseOrange)
                }
            }
        }

        if (state.workoutLogs.isEmpty()) {
            item(key = "hist_empty") {
                VitalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aucune séance enregistrée", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Terminez une séance dans l'onglet Séance pour suivre votre progression et créditer les kcal dépensées.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onStartTraining, modifier = Modifier.fillMaxWidth()) {
                        Text("Démarrer ma première séance")
                    }
                }
            }
        } else {
            items(state.workoutLogs, key = { "wlog_${it.id}" }) { log ->
                WorkoutHistoryCard(log = log, dateFmt = dateFmt, onDelete = { onDeleteLog(log.id) })
            }
        }
    }
}

@Composable
private fun WorkoutHistoryCard(
    log: WorkoutSessionLog,
    dateFmt: DateTimeFormatter,
    onDelete: () -> Unit
) {
    val dateLabel = LocalDate.ofEpochDay(log.dateEpochDay)
        .format(dateFmt)
        .replaceFirstChar { it.titlecase(Locale.FRENCH) }
    VitalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(log.sessionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "$dateLabel · ${log.durationMinutes} min · ${log.totalSetsCompleted} séries · ${log.estimatedKcalBurned} kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = PulseOrange
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer l'entrée")
            }
        }
        if (log.exerciseLogs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            log.exerciseLogs.take(6).forEach { ex ->
                val loadPart = if (ex.loadKg > 0.0) " @ ${NumberFormatters.formatClean(ex.loadKg)} kg" else ""
                Text(
                    text = "• ${ex.name} : ${ex.completedSets}×${ex.repsPerSet} ${ex.unit}$loadPart",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SportKpiColumn(label: String, value: String, tint: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun muscleColor(group: ExerciseMuscleGroup): Color = when (group) {
    ExerciseMuscleGroup.CARDIO -> PulseOrange
    ExerciseMuscleGroup.JAMBES_FESSIERS -> ProteinEmerald
    ExerciseMuscleGroup.PECTORAUX, ExerciseMuscleGroup.DOS -> WaterCyan
    ExerciseMuscleGroup.EPAULES, ExerciseMuscleGroup.BRAS -> CarbsViolet
    ExerciseMuscleGroup.ABDOS_GAINAGE -> FatsAmber
    ExerciseMuscleGroup.MOBILITE -> MicroTeal
}

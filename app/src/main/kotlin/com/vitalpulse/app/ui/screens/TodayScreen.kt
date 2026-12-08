package com.vitalpulse.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.ui.components.AdaptiveTaskCard
import com.vitalpulse.app.ui.components.CalorieHeroCard
import com.vitalpulse.app.ui.components.HydrationQuickCard
import com.vitalpulse.app.ui.components.SectionHeader
import com.vitalpulse.app.ui.components.StepsQuickCard
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.WeekDayStrip
import com.vitalpulse.app.ui.components.WorkoutRestTimerCard
import com.vitalpulse.app.ui.sheets.AddTaskBottomSheet
import com.vitalpulse.app.ui.sheets.DuplicateTaskBottomSheet
import com.vitalpulse.app.ui.sheets.EditTaskBottomSheet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.viewmodel.TaskFilterTab
import com.vitalpulse.app.ui.viewmodel.TodayAction
import com.vitalpulse.app.ui.viewmodel.TodayEvent
import com.vitalpulse.app.ui.viewmodel.TodaySheetState
import com.vitalpulse.app.ui.viewmodel.TodayUiState
import com.vitalpulse.app.ui.viewmodel.TodayViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onNavigateToNutrition: () -> Unit,
    onNavigateToProfileUpdates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onAction(TodayAction.OnHealthPermissionsResult(granted))
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onAction(TodayAction.RefreshOnResume)
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TodayEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is TodayEvent.RestTimerFinished -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar("Repos terminé (${event.label}) — c'est reparti !")
                }
            }
        }
    }

    TodayScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateToNutrition = onNavigateToNutrition,
        onNavigateToProfileUpdates = onNavigateToProfileUpdates,
        onRequestHealthSync = {
            if (state.healthActivity.sdkAvailable && !state.healthActivity.permissionsGranted) {
                healthPermissionLauncher.launch(viewModel.requiredHealthPermissions)
            } else {
                viewModel.onAction(TodayAction.SyncHealthConnect)
            }
        },
        modifier = modifier
    )
}

@Composable
fun TodayScreenContent(
    state: TodayUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (TodayAction) -> Unit,
    onNavigateToNutrition: () -> Unit,
    onNavigateToProfileUpdates: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestHealthSync: () -> Unit = { onAction(TodayAction.SyncHealthConnect) }
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH) }
    val today = LocalDate.now()
    val isRestDay = state.dayOverride?.isRestDay == true
    val activeTasks = state.tasks.filter { !it.isSkippedForRest }
    val doneCount = activeTasks.count { it.isCompleted }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(TodayAction.OpenSheet(TodaySheetState.AddTask)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Tâche") }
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
                item(key = "header", contentType = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bonjour ${state.profile.displayName}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = state.selectedDate.format(dateFormatter)
                                        .replaceFirstChar { it.titlecase(Locale.FRENCH) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.hasAvailableUpdate) {
                                    AssistChip(
                                        onClick = onNavigateToProfileUpdates,
                                        label = { Text("MàJ dispo") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.SystemUpdate,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = PulseOrange.copy(alpha = 0.2f),
                                            labelColor = PulseOrange
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                IconButton(
                                    onClick = { onAction(TodayAction.SelectDate(state.selectedDate.minusDays(1))) }
                                ) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Jour précédent")
                                }
                                if (state.selectedDate != today) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        onClick = { onAction(TodayAction.SelectDate(today)) }
                                    ) {
                                        Text(
                                            text = "Auj.",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onAction(TodayAction.SelectDate(state.selectedDate.plusDays(1))) }
                                ) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Jour suivant")
                                }
                            }
                        }

                        if (state.weekSummaries.isNotEmpty()) {
                            WeekDayStrip(
                                days = state.weekSummaries,
                                selectedDate = state.selectedDate,
                                onSelectDate = { onAction(TodayAction.SelectDate(it)) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = isRestDay,
                                onClick = { onAction(TodayAction.ToggleRestDay(!isRestDay)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Hotel,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(if (isRestDay) "Jour de repos actif" else "Marquer jour de repos")
                                }
                            )
                            Text(
                                text = "$doneCount / ${activeTasks.size} accomplies",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (activeTasks.isNotEmpty() && doneCount == activeTasks.size) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                item(key = "calories_hero", contentType = "hero") {
                    val cyclingTag = if (state.restDayCyclingActive) {
                        if (isRestDay) "Repos (${state.profile.restDayKcalDeltaPct}%)"
                        else "Sport (+${state.profile.trainingDayKcalDeltaPct}%)"
                    } else null
                    val healthTag = if (!state.selectedDate.isAfter(today) && state.healthActivity.steps > 0L) {
                        "${state.healthActivity.steps} pas · +${state.healthActivity.activeKcal} kcal"
                    } else null
                    CalorieHeroCard(
                        intake = state.intakeTotals,
                        targets = state.targets,
                        percentages = state.percentages,
                        cyclingLabel = cyclingTag,
                        healthActivityLabel = healthTag,
                        onOpenNutrition = onNavigateToNutrition
                    )
                }

                item(key = "hydration_card", contentType = "hydration") {
                    HydrationQuickCard(
                        waterMl = state.intakeTotals.waterMl,
                        targetWaterMl = state.targets.waterMl,
                        onAddWater = { onAction(TodayAction.AddWater(it)) },
                        onAddBottleWater = { ml, bottle ->
                            onAction(TodayAction.AddWater(deltaMl = ml, bottleName = bottle))
                        }
                    )
                }

                item(key = "steps_card", contentType = "steps") {
                    StepsQuickCard(
                        healthActivity = state.healthActivity,
                        onAdjustSteps = { onAction(TodayAction.AdjustSteps(it)) },
                        onSetSteps = { onAction(TodayAction.SetSteps(it)) },
                        onSyncOrConnectHealth = onRequestHealthSync,
                        selectedDate = state.selectedDate
                    )
                }

                state.restTimer?.let { timer ->
                    item(key = "rest_timer", contentType = "timer") {
                        WorkoutRestTimerCard(
                            label = timer.label,
                            remainingSeconds = timer.remainingSeconds,
                            totalSeconds = timer.totalSeconds,
                            isRunning = timer.isRunning,
                            onTogglePause = { onAction(TodayAction.ToggleRestTimerPause) },
                            onAddSeconds = { onAction(TodayAction.AdjustRestTimer(it)) },
                            onStop = { onAction(TodayAction.StopRestTimer) }
                        )
                    }
                }

                item(key = "todo_header", contentType = "section_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "To-do adaptative",
                            subtitle = if (isRestDay) {
                                "Mode repos : les séances sportives sont automatiquement en pause"
                            } else {
                                "Incrémentez vos verres, repas liés ou séries directement ici"
                            }
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TaskFilterTab.entries, key = { it.name }) { tab ->
                                FilterChip(
                                    selected = state.filterTab == tab,
                                    onClick = { onAction(TodayAction.SelectFilter(tab)) },
                                    label = { Text(tab.labelFr) }
                                )
                            }
                        }
                    }
                }

                if (state.filteredTasks.isEmpty()) {
                    item(key = "empty_tasks", contentType = "empty") {
                        VitalCard {
                            Text(
                                text = "Aucune tâche dans cette vue",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Appuyez sur « + Tâche » pour ajouter un objectif quotidien, une boisson ou des pompes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(
                        items = state.filteredTasks,
                        key = { it.id },
                        contentType = { it.taskType.name }
                    ) { task ->
                        val sug = state.progressionSuggestions[task.id]
                        AdaptiveTaskCard(
                            task = task,
                            modifier = Modifier.animateItem(),
                            linkedFoodSummary = state.foodMacroHints[task.id],
                            progressionSuggestion = sug,
                            onToggleDone = { onAction(TodayAction.ToggleTask(task.id)) },
                            onIncrement = { delta -> onAction(TodayAction.IncrementTask(task.id, delta)) },
                            onEditClick = { onAction(TodayAction.OpenSheet(TodaySheetState.EditTask(task))) },
                            onDuplicateClick = { onAction(TodayAction.OpenSheet(TodaySheetState.DuplicateTask(task))) },
                            onDeleteClick = { onAction(TodayAction.DeleteTask(task.id)) },
                            onAcceptProgression = sug?.let {
                                { onAction(TodayAction.ApplyProgressionSuggestion(task, it.suggestedTargetValue)) }
                            },
                            onDismissProgression = sug?.let {
                                { onAction(TodayAction.DismissProgressionSuggestion(task.id)) }
                            },
                            onStartRestTimer = { secs ->
                                onAction(TodayAction.StartRestTimer(task.title, secs))
                            },
                            onAddWorkoutSet = if (task.category == com.vitalpulse.app.domain.model.TaskCategory.SPORT) {
                                { setVal -> onAction(TodayAction.AddWorkoutSet(task.id, setVal)) }
                            } else null,
                            onRemoveLastSet = if (task.category == com.vitalpulse.app.domain.model.TaskCategory.SPORT) {
                                { onAction(TodayAction.RemoveLastWorkoutSet(task.id)) }
                            } else null
                        )
                    }
                }
            }

            when (val sheet = state.sheetState) {
                TodaySheetState.None -> Unit
                TodaySheetState.AddTask -> {
                    AddTaskBottomSheet(
                        foods = state.foods,
                        targets = state.targets,
                        onDismiss = { onAction(TodayAction.CloseSheet) },
                        onCreate = { title, notes, cat, type, tgt, unit, step, food, foodAmt, skipRest, time, mask ->
                            onAction(
                                TodayAction.CreateTask(
                                    title = title,
                                    notes = notes,
                                    category = cat,
                                    taskType = type,
                                    targetValue = tgt,
                                    unit = unit,
                                    stepValue = step,
                                    linkedFood = food,
                                    linkedFoodAmount = foodAmt,
                                    skipOnRestDays = skipRest,
                                    scheduledTime = time,
                                    recurringMask = mask
                                )
                            )
                        }
                    )
                }
                is TodaySheetState.EditTask -> {
                    EditTaskBottomSheet(
                        task = sheet.task,
                        onDismiss = { onAction(TodayAction.CloseSheet) },
                        onSave = { updated -> onAction(TodayAction.UpdateTask(updated)) }
                    )
                }
                is TodaySheetState.DuplicateTask -> {
                    DuplicateTaskBottomSheet(
                        source = sheet.task,
                        onDismiss = { onAction(TodayAction.CloseSheet) },
                        onConfirm = { dates, newTitle, newTarget, delta ->
                            onAction(
                                TodayAction.DuplicateTaskToDates(
                                    source = sheet.task,
                                    targetDates = dates,
                                    newTitle = newTitle,
                                    newTargetValue = newTarget,
                                    progressiveDelta = delta
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

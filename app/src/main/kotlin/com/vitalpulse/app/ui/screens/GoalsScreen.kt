package com.vitalpulse.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalLinkedMetric
import com.vitalpulse.app.domain.model.GoalType
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.rememberConsumeSheetVerticalDragConnection
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import com.vitalpulse.app.ui.viewmodel.GoalFilterTab
import com.vitalpulse.app.ui.viewmodel.GoalsAction
import com.vitalpulse.app.ui.viewmodel.GoalsEvent
import com.vitalpulse.app.ui.viewmodel.GoalsUiState
import com.vitalpulse.app.ui.viewmodel.GoalsViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is GoalsEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
            }
        }
    }

    GoalsScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

@Composable
fun GoalsScreenContent(
    state: GoalsUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (GoalsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var completingGoal by remember { mutableStateOf<GoalItem?>(null) }
    var editingProgressGoal by remember { mutableStateOf<GoalItem?>(null) }
    var showGoalIdeas by remember { mutableStateOf(false) }
    var ideasPage by remember { mutableIntStateOf(0) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAction(GoalsAction.OpenCreateSheet(null)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Objectif") }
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "goals_hdr") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Objectifs & Défis",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Text(
                                    text = "${state.activeCount} en cours · ${state.completedCount} accompli(s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilterChip(
                                selected = showGoalIdeas,
                                onClick = { showGoalIdeas = !showGoalIdeas },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Idées") }
                            )
                        }
                        AnimatedVisibility(visible = showGoalIdeas) {
                            val visiblePresets = remember(ideasPage) {
                                val start = (ideasPage * 3) % CURATED_GOAL_PRESETS.size
                                List(3) { idx ->
                                    CURATED_GOAL_PRESETS[(start + idx) % CURATED_GOAL_PRESETS.size]
                                }
                            }
                            VitalCard(borderColor = WaterCyan.copy(alpha = 0.35f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Propositions d'objectifs",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WaterCyan
                                    )
                                    TextButton(onClick = { ideasPage++ }) {
                                        Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Autres")
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    visiblePresets.forEach { preset ->
                                        val alreadyExists = state.goals.any {
                                            it.title.equals(preset.title, ignoreCase = true)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = preset.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${preset.category.labelFr} · ${preset.description}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            FilledTonalButton(
                                                enabled = !alreadyExists,
                                                onClick = {
                                                    onAction(
                                                        GoalsAction.SaveGoal(
                                                            GoalItem(
                                                                title = preset.title,
                                                                description = preset.description,
                                                                category = preset.category,
                                                                goalType = preset.goalType,
                                                                targetValue = preset.targetValue,
                                                                unit = preset.unit,
                                                                linkedMetric = preset.linkedMetric
                                                            )
                                                        )
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(if (alreadyExists) "Ajouté" else "+ Ajouter")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GoalFilterTab.entries, key = { it.name }) { tab ->
                                FilterChip(
                                    selected = state.filterTab == tab,
                                    onClick = { onAction(GoalsAction.SelectFilter(tab)) },
                                    label = { Text(tab.labelFr) }
                                )
                            }
                        }
                    }
                }

                if (state.filteredGoals.isEmpty()) {
                    item(key = "empty_goals") {
                        VitalCard {
                            Text("Aucun objectif dans cette catégorie", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Créez un défi (ex : 30 pompes de suite) ou un suivi de régularité (2 L d'eau / jour).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(state.filteredGoals, key = { it.id }) { goal ->
                        GoalCard(
                            goal = goal,
                            modifier = Modifier.animateItem(),
                            onIncrement = { delta ->
                                onAction(
                                    GoalsAction.UpdateProgress(
                                        goalId = goal.id,
                                        newValue = goal.currentValue + delta
                                    )
                                )
                            },
                            onMarkCompletedClick = { completingGoal = goal },
                            onEditProgressClick = { editingProgressGoal = goal },
                            onReopen = {
                                onAction(
                                    GoalsAction.UpdateProgress(
                                        goalId = goal.id,
                                        newValue = goal.currentValue,
                                        markCompleted = false
                                    )
                                )
                            },
                            onToggleStreakToday = { onAction(GoalsAction.ToggleStreakToday(goal.id)) },
                            onDelete = { onAction(GoalsAction.DeleteGoal(goal.id)) }
                        )
                    }
                }
            }

            if (state.showCreateSheet) {
                CreateGoalBottomSheet(
                    existing = state.editingGoal,
                    onDismiss = { onAction(GoalsAction.CloseCreateSheet) },
                    onSave = { onAction(GoalsAction.SaveGoal(it)) }
                )
            }

            completingGoal?.let { targetGoal ->
                CompleteGoalDialog(
                    goal = targetGoal,
                    onDismiss = { completingGoal = null },
                    onConfirm = { note ->
                        onAction(
                            GoalsAction.UpdateProgress(
                                goalId = targetGoal.id,
                                newValue = maxOf(targetGoal.currentValue, targetGoal.targetValue),
                                note = note,
                                markCompleted = true
                            )
                        )
                        completingGoal = null
                    }
                )
            }

            editingProgressGoal?.let { targetGoal ->
                EditGoalProgressDialog(
                    goal = targetGoal,
                    onDismiss = { editingProgressGoal = null },
                    onSave = { newVal, note ->
                        onAction(
                            GoalsAction.UpdateProgress(
                                goalId = targetGoal.id,
                                newValue = newVal,
                                note = note
                            )
                        )
                        editingProgressGoal = null
                    }
                )
            }
        }
    }
}

@Composable
private fun GoalCard(
    goal: GoalItem,
    onIncrement: (Double) -> Unit,
    onMarkCompletedClick: () -> Unit,
    onEditProgressClick: () -> Unit,
    onReopen: () -> Unit,
    onToggleStreakToday: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        goal.isCompleted -> ProteinEmerald
        goal.goalType == GoalType.DAILY_STREAK -> WaterCyan
        else -> PulseOrange
    }
    val todayEpoch = LocalDate.now().toEpochDay()
    val checkedToday = goal.lastCheckedEpochDay == todayEpoch
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH) }

    VitalCard(
        modifier = modifier,
        borderColor = if (goal.isCompleted) ProteinEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        goal.isCompleted -> Icons.Rounded.EmojiEvents
                        goal.goalType == GoalType.DAILY_STREAK -> Icons.Rounded.LocalFireDepartment
                        else -> Icons.Rounded.CheckCircle
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${goal.category.labelFr} · ${goal.goalType.labelFr}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleMedium
                )
                if (goal.description.isNotBlank()) {
                    Text(
                        text = goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Supprimer l'objectif",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (goal.goalType == GoalType.DAILY_STREAK) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Série actuelle : ${goal.currentStreak} jour(s)",
                        style = MaterialTheme.typography.titleSmall,
                        color = FatsAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Meilleure série : ${goal.bestStreak} jour(s) · Cible ${NumberFormatters.formatAmountWithUnit(goal.targetValue, goal.unit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (goal.linkedMetric == GoalLinkedMetric.NONE) {
                    FilledTonalButton(onClick = onToggleStreakToday) {
                        Text(if (checkedToday) "Validé auj." else "Valider auj.")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (checkedToday) ProteinEmerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = if (checkedToday) "Atteint auj." else "Auto-suivi (${NumberFormatters.formatAmountWithUnit(goal.currentValue, goal.unit)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (checkedToday) ProteinEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Progression : ${NumberFormatters.formatAmountWithUnit(goal.currentValue, goal.unit)} / ${NumberFormatters.formatAmountWithUnit(goal.targetValue, goal.unit)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = NumberFormatters.formatPercent(goal.progressFraction * 100.0),
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(goal.progressFraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                )
            }
        }

        if (goal.isCompleted) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ProteinEmerald.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val dateText = goal.completedAtMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)
                    } ?: ""
                    Text(
                        text = "Accompli${if (dateText.isNotBlank()) " le $dateText" else ""} !",
                        style = MaterialTheme.typography.labelLarge,
                        color = ProteinEmerald
                    )
                    if (goal.completionNote.isNotBlank()) {
                        Text(
                            text = goal.completionNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onReopen, modifier = Modifier.fillMaxWidth()) {
                Text("Rouvrir / Continuer à améliorer")
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (goal.goalType != GoalType.DAILY_STREAK) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onIncrement(1.0) }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("+1", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onIncrement(5.0) }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("+5", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onEditProgressClick)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("Saisir", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Button(
                    onClick = onMarkCompletedClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Text("Noter comme accompli")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateGoalBottomSheet(
    existing: GoalItem?,
    onDismiss: () -> Unit,
    onSave: (GoalItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consumeSheetDrag = rememberConsumeSheetVerticalDragConnection()
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: GoalCategory.SPORT) }
    var goalType by remember { mutableStateOf(existing?.goalType ?: GoalType.MILESTONE) }
    var linkedMetric by remember { mutableStateOf(existing?.linkedMetric ?: GoalLinkedMetric.NONE) }
    var currentVal by remember { mutableStateOf(existing?.let { NumberFormatters.formatClean(it.currentValue) } ?: "0") }
    var targetVal by remember { mutableStateOf(existing?.let { NumberFormatters.formatClean(it.targetValue) } ?: "30") }
    var unit by remember { mutableStateOf(existing?.unit ?: "pompes") }
    var presetOffset by remember { mutableIntStateOf(0) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .nestedScroll(consumeSheetDrag)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Nouvel objectif à atteindre", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }
            if (existing == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Propositions prêtes (1 tap) :",
                        style = MaterialTheme.typography.labelLarge,
                        color = WaterCyan
                    )
                    TextButton(onClick = { presetOffset += 4 }) {
                        Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Varier")
                    }
                }
                val rotatedPresets = remember(presetOffset) {
                    List(CURATED_GOAL_PRESETS.size) { i ->
                        CURATED_GOAL_PRESETS[(i + presetOffset) % CURATED_GOAL_PRESETS.size]
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rotatedPresets, key = { it.title }) { preset ->
                        FilterChip(
                            selected = title.equals(preset.title, ignoreCase = true),
                            onClick = {
                                title = preset.title
                                description = preset.description
                                category = preset.category
                                goalType = preset.goalType
                                linkedMetric = preset.linkedMetric
                                currentVal = "0"
                                targetVal = NumberFormatters.formatClean(preset.targetValue)
                                unit = preset.unit
                            },
                            label = { Text(preset.title, maxLines = 1) }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Objectif (ex : 30 pompes de suite, 2 L d'eau / jour)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Détails / motivation") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GoalCategory.entries.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelFr) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GoalType.entries.forEach { gt ->
                    FilterChip(selected = goalType == gt, onClick = { goalType = gt }, label = { Text(gt.labelFr) })
                }
            }
            if (goalType == GoalType.DAILY_STREAK) {
                Text("Synchronisation automatique", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalLinkedMetric.entries.forEach { m ->
                        FilterChip(
                            selected = linkedMetric == m,
                            onClick = {
                                linkedMetric = m
                                if (m == GoalLinkedMetric.WATER_ML) {
                                    targetVal = "2000"
                                    unit = "ml"
                                } else if (m == GoalLinkedMetric.PROTEIN_G) {
                                    targetVal = "120"
                                    unit = "g"
                                }
                            },
                            label = { Text(m.labelFr) }
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentVal,
                    onValueChange = { currentVal = it },
                    label = { Text("Actuel") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = targetVal,
                    onValueChange = { targetVal = it },
                    label = { Text("Cible") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unité") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val cur = currentVal.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val tgt = targetVal.replace(',', '.').toDoubleOrNull() ?: 1.0
                        onSave(
                            (existing ?: GoalItem(title = title)).copy(
                                title = title.trim(),
                                description = description.trim(),
                                category = category,
                                goalType = goalType,
                                linkedMetric = linkedMetric,
                                currentValue = cur,
                                targetValue = tgt.coerceAtLeast(1.0),
                                unit = unit.ifBlank { "fois" }
                            )
                        )
                    }
                ) {
                    Text("Créer")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CompleteGoalDialog(
    goal: GoalItem,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit
) {
    var note by remember { mutableStateOf(goal.completionNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Accomplir : ${goal.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ajoutez une note ou un ressenti pour ce palier atteint :")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ex : Validé proprement sans pause !") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(note.trim()) }) {
                Text("Valider la réussite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun EditGoalProgressDialog(
    goal: GoalItem,
    onDismiss: () -> Unit,
    onSave: (newValue: Double, note: String) -> Unit
) {
    var valueText by remember { mutableStateOf(NumberFormatters.formatClean(goal.currentValue)) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saisir le record : ${goal.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Nouvelle valeur (${goal.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = valueText.replace(',', '.').toDoubleOrNull() ?: goal.currentValue
                    onSave(v, note.trim())
                }
            ) {
                Text("Mettre à jour")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

private data class GoalPreset(
    val title: String,
    val description: String,
    val category: GoalCategory,
    val goalType: GoalType,
    val targetValue: Double,
    val unit: String,
    val linkedMetric: GoalLinkedMetric = GoalLinkedMetric.NONE
)

private val CURATED_GOAL_PRESETS = listOf(
    GoalPreset("40 pompes d'affilée", "Progression force haut du corps", GoalCategory.SPORT, GoalType.MILESTONE, 40.0, "pompes"),
    GoalPreset("10 tractions strictes", "Force dos et biceps sans élan", GoalCategory.SPORT, GoalType.MILESTONE, 10.0, "tractions"),
    GoalPreset("Gainage 2 minutes", "Stabilité abdominale complète", GoalCategory.SPORT, GoalType.MILESTONE, 120.0, "sec"),
    GoalPreset("Courir 5 km sans pause", "Endurance cardio fondamentale", GoalCategory.SPORT, GoalType.MILESTONE, 5.0, "km"),
    GoalPreset("Boire 2,5 L / jour", "Hydratation régulière chaque jour", GoalCategory.HYDRATATION, GoalType.DAILY_STREAK, 2500.0, "ml", GoalLinkedMetric.WATER_ML),
    GoalPreset("Objectif protéines chaque jour", "Maintien & récupération musculaire", GoalCategory.NUTRITION, GoalType.DAILY_STREAK, 120.0, "g", GoalLinkedMetric.PROTEIN_G),
    GoalPreset("Respecter mon budget calories", "Régularité calorique 14 jours", GoalCategory.NUTRITION, GoalType.DAILY_STREAK, 1.0, "jour", GoalLinkedMetric.CALORIES_KCAL),
    GoalPreset("30 g de fibres par jour", "Digestion & micronutriments", GoalCategory.NUTRITION, GoalType.NUMERIC_TARGET, 30.0, "g"),
    GoalPreset("0 soda sucré pendant 7 jours", "Réduction des sucres rapides", GoalCategory.HABITUDE, GoalType.DAILY_STREAK, 1.0, "jour"),
    GoalPreset("5 fruits & légumes / jour", "Vitamines C, potassium et antioxydants", GoalCategory.NUTRITION, GoalType.DAILY_STREAK, 5.0, "portions"),
    GoalPreset("8 000 pas par jour", "Activité NEAT quotidienne", GoalCategory.SPORT, GoalType.DAILY_STREAK, 8000.0, "pas"),
    GoalPreset("15 min mobilité & étirements", "Récupération et souplesse", GoalCategory.HABITUDE, GoalType.DAILY_STREAK, 15.0, "min"),
    GoalPreset("Lire 20 pages par soir", "Routine calme avant le sommeil", GoalCategory.HABITUDE, GoalType.DAILY_STREAK, 20.0, "pages"),
    GoalPreset("Dormir 8 h régulièrement", "Récupération physique et nerveuse", GoalCategory.CORPS, GoalType.DAILY_STREAK, 8.0, "h")
)

package com.vitalpulse.app.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.model.DayBlueprint
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekMask
import com.vitalpulse.app.ui.components.SectionHeader
import com.vitalpulse.app.ui.components.SportCoachTab
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.WeekDayStrip
import com.vitalpulse.app.ui.sheets.DuplicateTaskBottomSheet
import com.vitalpulse.app.ui.sheets.EditTaskBottomSheet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import com.vitalpulse.app.ui.viewmodel.PlannerAction
import com.vitalpulse.app.ui.viewmodel.PlannerEvent
import com.vitalpulse.app.ui.viewmodel.PlannerSheetState
import com.vitalpulse.app.ui.viewmodel.PlannerUiState
import com.vitalpulse.app.ui.viewmodel.PlannerViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun PlannerScreen(
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is PlannerEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
            }
        }
    }

    PlannerScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

@Composable
fun PlannerScreenContent(
    state: PlannerUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (PlannerAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH) }
    val fullFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH) }
    val isRest = state.dayOverride?.isRestDay == true

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedTab == 3) "Coach Sport" else "Planning multi-jours",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = if (selectedTab == 3) {
                                    "Programme adaptatif & catalogue (${state.sportEquipment.labelFr})"
                                } else {
                                    "Semaine du ${state.weekStart.format(dateFmt)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selectedTab != 3) {
                            Row {
                                IconButton(onClick = { onAction(PlannerAction.ShiftWeek(-1)) }) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Semaine précédente")
                                }
                                IconButton(onClick = { onAction(PlannerAction.ShiftWeek(1)) }) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Semaine suivante")
                                }
                            }
                        }
                    }

                    if (selectedTab != 3 && state.weekSummaries.isNotEmpty()) {
                        WeekDayStrip(
                            days = state.weekSummaries,
                            selectedDate = state.selectedDate,
                            onSelectDate = { onAction(PlannerAction.SelectDate(it)) }
                        )
                    }

                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Jour", maxLines = 1, softWrap = false) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Modèles", maxLines = 1, softWrap = false) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Routines", maxLines = 1, softWrap = false) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Sport", maxLines = 1, softWrap = false) }
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "day_controls") {
                                VitalCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = state.selectedDate.format(fullFmt)
                                                    .replaceFirstChar { it.titlecase(Locale.FRENCH) },
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = if (isRest) "Repos : tâches sportives en pause" else "Journée active complète",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isRest) FatsAmber else ProteinEmerald
                                            )
                                        }
                                        Switch(
                                            checked = isRest,
                                            onCheckedChange = { onAction(PlannerAction.ToggleRestDay(it)) }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = { onAction(PlannerAction.OpenSheet(PlannerSheetState.DuplicateDay)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Étendre le jour")
                                        }
                                        OutlinedButton(
                                            onClick = { onAction(PlannerAction.OpenSheet(PlannerSheetState.SaveBlueprint)) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Créer modèle")
                                        }
                                    }
                                }
                            }

                            if (state.dayTasks.isEmpty()) {
                                item(key = "empty_day") {
                                    VitalCard {
                                        Text("Aucune tâche planifiée ce jour", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Appliquez un modèle de journée ou étendez un autre jour ici.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                items(state.dayTasks, key = { it.id }) { task ->
                                    VitalCard(
                                        modifier = Modifier.animateItem(),
                                        borderColor = if (task.isSkippedForRest) FatsAmber.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (task.isSkippedForRest) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(task.category.labelFr)
                                                        append(" · Cible ${NumberFormatters.formatAmountWithUnit(task.targetValue, task.unit)}")
                                                        if (task.isSkippedForRest) append(" · En pause (Repos)")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (task.isSkippedForRest) FatsAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onAction(PlannerAction.OpenSheet(PlannerSheetState.EditTask(task)))
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Modifier la tâche",
                                                    tint = WaterCyan
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onAction(PlannerAction.OpenSheet(PlannerSheetState.DuplicateTask(task)))
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Dupliquer et modifier sur d'autres jours",
                                                    tint = PulseOrange
                                                )
                                            }
                                            IconButton(onClick = { onAction(PlannerAction.DeleteTask(task.id)) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Supprimer",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "bp_hdr") {
                                SectionHeader(
                                    title = "Modèles de journée",
                                    subtitle = "Appliquez une journée complète (Entraînement, Repos, Progression) en 1 clic"
                                )
                            }
                            items(state.blueprints, key = { it.id }) { bp ->
                                VitalCard(modifier = Modifier.animateItem()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bp.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                bp.description.ifBlank { "${bp.items.size} tâche(s)" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (bp.isRestDayBlueprint) {
                                            Icon(Icons.Rounded.Hotel, contentDescription = null, tint = FatsAmber)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onAction(PlannerAction.OpenSheet(PlannerSheetState.ApplyBlueprint(bp))) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Appliquer aux jours...")
                                        }
                                        IconButton(onClick = { onAction(PlannerAction.DeleteBlueprint(bp.id)) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer modèle")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "tpl_hdr") {
                                SectionHeader(
                                    title = "Routines récurrentes",
                                    subtitle = "Définissez les jours actifs de la semaine (ex : tout sauf mercredi)"
                                ) {
                                    FilledTonalButton(
                                        onClick = { onAction(PlannerAction.OpenSheet(PlannerSheetState.EditTemplate(null))) }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Routine")
                                    }
                                }
                            }
                            items(state.templates, key = { it.id }) { tpl ->
                                VitalCard(
                                    modifier = Modifier.animateItem(),
                                    onClick = { onAction(PlannerAction.OpenSheet(PlannerSheetState.EditTemplate(tpl))) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Repeat, contentDescription = null, tint = WaterCyan)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${WeekMask.labelFr(tpl.daysOfWeekMask)} · Cible ${NumberFormatters.formatAmountWithUnit(tpl.targetValue, tpl.unit)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (tpl.skipOnRestDays) {
                                                Text(
                                                    "Auto-masquée les jours de repos",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FatsAmber
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onAction(PlannerAction.DeleteTemplate(tpl.id)) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer routine")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        SportCoachTab(
                            plan = state.workoutPlan,
                            profile = state.profile,
                            equipment = state.sportEquipment,
                            intent = state.sportIntent,
                            focus = state.sportFocus,
                            daysPerWeek = state.sportDaysPerWeek,
                            durationMinutes = state.sportDurationMinutes,
                            onUpdateConfig = { eq, intent, focus, days, dur ->
                                onAction(PlannerAction.UpdateSportConfig(eq, intent, focus, days, dur))
                            },
                            onRegeneratePlan = { onAction(PlannerAction.RegenerateSportPlan) },
                            onSwapExercise = { dayNum, exId ->
                                onAction(PlannerAction.SwapSportExercise(dayNum, exId))
                            },
                            onSendSessionToToday = { session ->
                                onAction(PlannerAction.SendSessionToToday(session))
                            },
                            onScheduleWeek = { plan ->
                                onAction(PlannerAction.ScheduleSportWeek(plan))
                            },
                            onCreateSportGoal = { session ->
                                onAction(PlannerAction.CreateSportGoal(session))
                            },
                            onAddSingleExerciseToToday = { ex ->
                                onAction(PlannerAction.AddSingleExerciseToToday(ex))
                            }
                        )
                    }
                }
            }

            when (val sheet = state.sheetState) {
                PlannerSheetState.None -> Unit
                PlannerSheetState.DuplicateDay -> {
                    DuplicateDaySheet(
                        sourceDate = state.selectedDate,
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onConfirm = { dates, includeSport, mult ->
                            onAction(PlannerAction.DuplicateDay(dates, includeSport, mult))
                        }
                    )
                }
                is PlannerSheetState.EditTask -> {
                    EditTaskBottomSheet(
                        task = sheet.task,
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onSave = { updated -> onAction(PlannerAction.UpdateTask(updated)) }
                    )
                }
                is PlannerSheetState.DuplicateTask -> {
                    DuplicateTaskBottomSheet(
                        source = sheet.task,
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onConfirm = { dates, title, target, delta ->
                            onAction(PlannerAction.DuplicateTask(sheet.task, dates, title, target, delta))
                        }
                    )
                }
                PlannerSheetState.SaveBlueprint -> {
                    SaveBlueprintSheet(
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onSave = { name, desc -> onAction(PlannerAction.SaveBlueprint(name, desc)) }
                    )
                }
                is PlannerSheetState.ApplyBlueprint -> {
                    ApplyBlueprintSheet(
                        blueprint = sheet.blueprint,
                        baseDate = state.selectedDate,
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onApply = { dates -> onAction(PlannerAction.ApplyBlueprint(sheet.blueprint, dates)) }
                    )
                }
                is PlannerSheetState.EditTemplate -> {
                    EditTemplateSheet(
                        existing = sheet.template,
                        onDismiss = { onAction(PlannerAction.CloseSheet) },
                        onSave = { onAction(PlannerAction.SaveTemplate(it)) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DuplicateDaySheet(
    sourceDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (targetDates: List<LocalDate>, includeSport: Boolean, multiplier: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(sourceDate) { (1L..14L).map { sourceDate.plusDays(it) } }
    var selected by remember { mutableStateOf(setOf(sourceDate.plusDays(1))) }
    var includeSport by remember { mutableStateOf(true) }
    var multiplier by remember { mutableStateOf(1.0) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Étendre toute la journée vers...", style = MaterialTheme.typography.headlineSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Inclure les tâches sportives ?")
                    Text(
                        "Désactivez pour étendre vers un jour de repos (ex : Mercredi sans pompes)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = includeSport, onCheckedChange = { includeSport = it })
            }
            if (includeSport) {
                Text("Intensité du volume sportif", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.0 to "Identique (×1)", 1.25 to "+25 %", 1.5 to "+50 % (ex: 20 → 30)").forEach { (m, label) ->
                        FilterChip(
                            selected = multiplier == m,
                            onClick = { multiplier = m },
                            label = { Text(label) }
                        )
                    }
                }
            }
            Text("Jours cibles", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                candidates.forEach { d ->
                    val chosen = d in selected
                    val dayShort = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selected = if (chosen) selected - d else selected + d }
                    ) {
                        Text(
                            text = "$dayShort ${d.dayOfMonth}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = selected.isNotEmpty(),
                    onClick = { onConfirm(selected.sorted(), includeSport, multiplier) }
                ) {
                    Text("Étendre (${selected.size} j)")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveBlueprintSheet(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sauvegarder cette journée en modèle", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom du modèle (ex : Semaine Force)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text("Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(enabled = name.isNotBlank(), onClick = { onSave(name, desc) }) {
                    Text("Enregistrer")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ApplyBlueprintSheet(
    blueprint: DayBlueprint,
    baseDate: LocalDate,
    onDismiss: () -> Unit,
    onApply: (List<LocalDate>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(baseDate) { (0L..13L).map { baseDate.plusDays(it) } }
    var selected by remember { mutableStateOf(setOf(baseDate)) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Appliquer « ${blueprint.name} »", style = MaterialTheme.typography.headlineSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                candidates.forEach { d ->
                    val chosen = d in selected
                    val dayShort = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selected = if (chosen) selected - d else selected + d }
                    ) {
                        Text(
                            text = "$dayShort ${d.dayOfMonth}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(enabled = selected.isNotEmpty(), onClick = { onApply(selected.sorted()) }) {
                    Text("Appliquer (${selected.size} j)")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditTemplateSheet(
    existing: TaskTemplate?,
    onDismiss: () -> Unit,
    onSave: (TaskTemplate) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: TaskCategory.SPORT) }
    var type by remember { mutableStateOf(existing?.taskType ?: TaskType.INCREMENTAL) }
    var target by remember { mutableStateOf(existing?.let { NumberFormatters.formatClean(it.targetValue) } ?: "20") }
    var unit by remember { mutableStateOf(existing?.unit ?: "pompes") }
    var step by remember { mutableStateOf(existing?.let { NumberFormatters.formatClean(it.stepValue) } ?: "5") }
    var mask by remember { mutableIntStateOf(existing?.daysOfWeekMask ?: (WeekMask.ALL_DAYS and WeekMask.WED.inv())) }
    var skipRest by remember { mutableStateOf(existing?.skipOnRestDays ?: true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) "Nouvelle routine récurrente" else "Modifier la routine",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.labelFr) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Cible") },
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
                OutlinedTextField(
                    value = step,
                    onValueChange = { step = it },
                    label = { Text("Pas (+)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Text("Jours actifs", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { idx, l ->
                    val bit = 1 shl idx
                    val sel = (mask and bit) != 0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { mask = mask xor bit }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                l,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pause automatique les jours de repos")
                Switch(checked = skipRest, onCheckedChange = { skipRest = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val tgt = target.replace(',', '.').toDoubleOrNull() ?: 1.0
                        val stp = step.replace(',', '.').toDoubleOrNull() ?: 1.0
                        onSave(
                            (existing ?: TaskTemplate(title = title)).copy(
                                title = title.trim(),
                                category = category,
                                taskType = type,
                                targetValue = tgt.coerceAtLeast(1.0),
                                unit = unit.ifBlank { "fois" },
                                stepValue = stp.coerceAtLeast(1.0),
                                quickPresets = listOf(1.0, stp, stp * 2).distinct().sorted(),
                                daysOfWeekMask = mask,
                                skipOnRestDays = skipRest
                            )
                        )
                    }
                ) {
                    Text("Sauvegarder")
                }
            }
        }
    }
}

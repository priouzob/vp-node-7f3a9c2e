package com.vitalpulse.app.ui.components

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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.ui.theme.CarbsViolet
import com.vitalpulse.app.ui.theme.FatsAmber
import com.vitalpulse.app.ui.theme.MicroTeal
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SportCoachTab(
    plan: GeneratedWorkoutPlan?,
    profile: UserProfile,
    equipment: EquipmentMode,
    intent: SportIntent,
    focus: MuscleFocus,
    daysPerWeek: Int,
    durationMinutes: Int,
    onUpdateConfig: (EquipmentMode, SportIntent, MuscleFocus, Int, Int) -> Unit,
    onRegeneratePlan: () -> Unit,
    onSwapExercise: (Int, String) -> Unit,
    onSendSessionToToday: (GeneratedWorkoutSession) -> Unit,
    onScheduleWeek: (GeneratedWorkoutPlan) -> Unit,
    onCreateSportGoal: (GeneratedWorkoutSession) -> Unit,
    onAddSingleExerciseToToday: (ExerciseDefinition) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDayIdx by rememberSaveable(plan?.daysPerWeek) { mutableIntStateOf(0) }
    var showCatalogSheet by rememberSaveable { mutableStateOf(false) }
    var showCoachGuides by rememberSaveable { mutableStateOf(false) }

    // Integrated rest timer state (self-contained in UI, reuses shared WorkoutRestTimerCard)
    var timerLabel by rememberSaveable { mutableStateOf("") }
    var timerRemainingSec by rememberSaveable { mutableIntStateOf(0) }
    var timerTotalSec by rememberSaveable { mutableIntStateOf(0) }
    var timerRunning by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerRemainingSec > 0) {
            delay(1_000L)
            if (timerRemainingSec > 0) {
                timerRemainingSec -= 1
            }
            if (timerRemainingSec <= 0) {
                timerRunning = false
            }
        }
    }

    val safeDayIdx = selectedDayIdx.coerceIn(0, ((plan?.sessions?.size ?: 1) - 1).coerceAtLeast(0))
    val activeSession = plan?.sessions?.getOrNull(safeDayIdx)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sport_profile_hero") {
            SportProfileCoachCard(
                plan = plan,
                profile = profile,
                onRegeneratePlan = onRegeneratePlan,
                onOpenCatalog = { showCatalogSheet = true }
            )
        }

        if (timerTotalSec > 0) {
            item(key = "sport_rest_timer") {
                WorkoutRestTimerCard(
                    label = timerLabel.ifBlank { "Repos série" },
                    remainingSeconds = timerRemainingSec,
                    totalSeconds = timerTotalSec,
                    isRunning = timerRunning,
                    onTogglePause = {
                        if (timerRemainingSec == 0) {
                            timerRemainingSec = timerTotalSec
                            timerRunning = true
                        } else {
                            timerRunning = !timerRunning
                        }
                    },
                    onAddSeconds = { extra ->
                        timerRemainingSec += extra
                        timerTotalSec = maxOf(timerTotalSec, timerRemainingSec)
                    },
                    onStop = {
                        timerRunning = false
                        timerTotalSec = 0
                        timerRemainingSec = 0
                    }
                )
            }
        }

        item(key = "sport_config_card") {
            SportConfigSelectorCard(
                equipment = equipment,
                intent = intent,
                focus = focus,
                daysPerWeek = daysPerWeek,
                durationMinutes = durationMinutes,
                onUpdateConfig = onUpdateConfig
            )
        }

        if (plan != null && plan.sessions.isNotEmpty() && activeSession != null) {
            item(key = "sport_day_switcher") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Votre programme (${plan.daysPerWeek} j/sem)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FilledTonalButton(onClick = { onScheduleWeek(plan) }) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Planifier semaine", maxLines = 1, softWrap = false)
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(plan.sessions.size, key = { idx -> "day_${plan.sessions[idx].dayNumber}" }) { index ->
                            val session = plan.sessions[index]
                            FilterChip(
                                selected = index == safeDayIdx,
                                onClick = { selectedDayIdx = index },
                                label = {
                                    Text(
                                        text = "${session.dayLabel} · J${session.dayNumber}",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }

            item(key = "sport_active_session_header") {
                VitalCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    borderColor = PulseOrange.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = activeSession.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "~${activeSession.estimatedMinutes} min · ${activeSession.exercises.size} exos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = PulseOrange.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = PulseOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "~${activeSession.estimatedKcalBurned} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (activeSession.warmupFr.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showCoachGuides = !showCoachGuides }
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
                                imageVector = if (showCoachGuides) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showCoachGuides) "Masquer conseils" else "Voir conseils",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        AnimatedVisibility(visible = showCoachGuides) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Échauffement : ${activeSession.warmupFr}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Progression : ${activeSession.progressionTipFr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ProteinEmerald
                                    )
                                    Text(
                                        text = activeSession.postWorkoutNutritionFr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WaterCyan
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(onClick = { onSendSessionToToday(activeSession) }) {
                            Icon(
                                Icons.Rounded.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Envoyer à Aujourd'hui")
                        }
                        OutlinedButton(onClick = { onCreateSportGoal(activeSession) }) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ Objectif Sport")
                        }
                    }
                }
            }

            items(activeSession.exercises, key = { "${activeSession.dayNumber}_${it.exercise.id}" }) { item ->
                PlannedExerciseCard(
                    item = item,
                    onSwap = { onSwapExercise(activeSession.dayNumber, item.exercise.id) },
                    onStartRestTimer = {
                        timerLabel = item.exercise.name
                        timerTotalSec = item.restSeconds.coerceAtLeast(15)
                        timerRemainingSec = timerTotalSec
                        timerRunning = true
                    },
                    onAddSingle = { onAddSingleExerciseToToday(item.exercise) }
                )
            }
        }
    }

    if (showCatalogSheet) {
        ExerciseCatalogBottomSheet(
            initialEquipment = equipment,
            onDismiss = { showCatalogSheet = false },
            onAddToToday = { ex -> onAddSingleExerciseToToday(ex) }
        )
    }
}

@Composable
private fun SportProfileCoachCard(
    plan: GeneratedWorkoutPlan?,
    profile: UserProfile,
    onRegeneratePlan: () -> Unit,
    onOpenCatalog: () -> Unit
) {
    val weightGap = profile.targetWeightKg - profile.weightKg
    val gapText = when {
        weightGap >= 0.8 -> "+${NumberFormatters.formatClean(weightGap)} kg à prendre"
        weightGap <= -0.8 -> "${NumberFormatters.formatClean(weightGap)} kg à perdre"
        else -> "Poids stable (${NumberFormatters.formatClean(profile.weightKg)} kg)"
    }
    VitalCard(
        borderColor = ProteinEmerald.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = PulseOrange.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = PulseOrange,
                        modifier = Modifier.padding(10.dp).size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = plan?.headlineFr ?: "Coach Sport Adaptatif",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${NumberFormatters.formatClean(profile.weightKg)} kg → ${NumberFormatters.formatClean(profile.targetWeightKg)} kg · $gapText",
                        style = MaterialTheme.typography.labelMedium,
                        color = ProteinEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = WaterCyan.copy(alpha = 0.10f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Synergie Nutrition : ${plan.nutritionSyncTipFr}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onRegeneratePlan,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Varier les exos", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onOpenCatalog,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Catalogue (${ExerciseCatalog.exercises.size})", maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun SportConfigSelectorCard(
    equipment: EquipmentMode,
    intent: SportIntent,
    focus: MuscleFocus,
    daysPerWeek: Int,
    durationMinutes: Int,
    onUpdateConfig: (EquipmentMode, SportIntent, MuscleFocus, Int, Int) -> Unit
) {
    VitalCard {
        Text(
            text = "1. Votre matériel disponible",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EquipmentMode.entries, key = { it.name }) { mode ->
                FilterChip(
                    selected = equipment == mode,
                    onClick = { onUpdateConfig(mode, intent, focus, daysPerWeek, durationMinutes) },
                    label = { Text(mode.labelFr, maxLines = 1, softWrap = false) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "2. Objectif ou envie du moment",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SportIntent.entries, key = { it.name }) { itemIntent ->
                FilterChip(
                    selected = intent == itemIntent,
                    onClick = { onUpdateConfig(equipment, itemIntent, focus, daysPerWeek, durationMinutes) },
                    label = { Text(itemIntent.labelFr, maxLines = 1, softWrap = false) }
                )
            }
        }
        Text(
            text = intent.subtitleFr,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "3. Zone ciblée",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MuscleFocus.entries, key = { it.name }) { itemFocus ->
                FilterChip(
                    selected = focus == itemFocus,
                    onClick = { onUpdateConfig(equipment, intent, itemFocus, daysPerWeek, durationMinutes) },
                    label = { Text(itemFocus.labelFr, maxLines = 1, softWrap = false) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Séances / sem", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(listOf(2, 3, 4, 5), key = { it }) { d ->
                        FilterChip(
                            selected = daysPerWeek == d,
                            onClick = { onUpdateConfig(equipment, intent, focus, d, durationMinutes) },
                            label = { Text("${d}j", maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Durée", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(listOf(20, 35, 50), key = { it }) { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { onUpdateConfig(equipment, intent, focus, daysPerWeek, mins) },
                            label = { Text("${mins}m", maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannedExerciseCard(
    item: PlannedExerciseItem,
    onSwap: () -> Unit,
    onStartRestTimer: () -> Unit,
    onAddSingle: () -> Unit
) {
    val muscleColor = when (item.exercise.muscleGroup) {
        ExerciseMuscleGroup.CARDIO -> PulseOrange
        ExerciseMuscleGroup.JAMBES_FESSIERS -> ProteinEmerald
        ExerciseMuscleGroup.PECTORAUX, ExerciseMuscleGroup.DOS -> WaterCyan
        ExerciseMuscleGroup.EPAULES, ExerciseMuscleGroup.BRAS -> CarbsViolet
        ExerciseMuscleGroup.ABDOS_GAINAGE -> FatsAmber
        ExerciseMuscleGroup.MOBILITE -> MicroTeal
    }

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
                    Surface(
                        color = muscleColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.exercise.muscleGroup.labelFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = muscleColor,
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
                Spacer(modifier = Modifier.height(2.dp))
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
                IconButton(onClick = onStartRestTimer) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Lancer chrono repos ${item.restSeconds} s",
                        tint = PulseOrange
                    )
                }
                IconButton(onClick = onSwap) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Remplacer cet exercice",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onAddSingle) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Ajouter seul à Aujourd'hui",
                        tint = ProteinEmerald
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseCatalogBottomSheet(
    initialEquipment: EquipmentMode,
    onDismiss: () -> Unit,
    onAddToToday: (ExerciseDefinition) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetNestedScroll = rememberConsumeSheetVerticalDragConnection()
    var query by remember { mutableStateOf("") }
    var eqFilter by remember { mutableStateOf(initialEquipment) }
    var muscleFilter by remember { mutableStateOf<ExerciseMuscleGroup?>(null) }

    val filtered = remember(query, eqFilter, muscleFilter) {
        WorkoutPlannerEngine.filterExercisesForCatalog(
            query = query,
            equipment = eqFilter,
            muscleFilter = muscleFilter
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Catalogue complet (${filtered.size} exos)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ajoutez n'importe quel exercice à votre journée",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Chercher un exercice (ex: squat, tractions, dos...)") },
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

            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EquipmentMode.entries, key = { it.name }) { mode ->
                    FilterChip(
                        selected = eqFilter == mode,
                        onClick = { eqFilter = mode },
                        label = { Text(mode.labelFr, maxLines = 1, softWrap = false) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "all_muscles") {
                    FilterChip(
                        selected = muscleFilter == null,
                        onClick = { muscleFilter = null },
                        label = { Text("Tous muscles", maxLines = 1, softWrap = false) }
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .nestedScroll(sheetNestedScroll),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { ex ->
                    Box(modifier = Modifier.padding(vertical = 4.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${ex.muscleGroup.labelFr} · ${ex.equipment.labelFr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = ex.cueFr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledTonalButton(onClick = { onAddToToday(ex) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("Ajouter", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.vitalpulse.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vitalpulse.app.BuildConfig
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.model.ActivityLevel
import com.vitalpulse.app.domain.model.ApkDownloadState
import com.vitalpulse.app.domain.model.BiologicalSex
import com.vitalpulse.app.domain.model.NutritionGoalType
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.ui.components.ActivityHeatmapCard
import com.vitalpulse.app.ui.components.DailyBarsChartCard
import com.vitalpulse.app.ui.components.HealthConnectLocalCard
import com.vitalpulse.app.ui.components.LocalBackupSafCard
import com.vitalpulse.app.ui.components.VitalCard
import com.vitalpulse.app.ui.components.WeightTrendChartCard
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import com.vitalpulse.app.ui.viewmodel.ProfileAction
import com.vitalpulse.app.ui.viewmodel.ProfileEvent
import com.vitalpulse.app.ui.viewmodel.ProfileUiState
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import com.vitalpulse.app.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showUnknownSourcesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is ProfileEvent.ShowMessage -> snackbarHostState.showSnackbar(ev.message)
                is ProfileEvent.LaunchApkInstaller -> {
                    snackbarHostState.showSnackbar("Installateur Android lancé")
                }
                ProfileEvent.RequestUnknownSourcesPermission -> {
                    showUnknownSourcesDialog = true
                }
            }
        }
    }

    if (showUnknownSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showUnknownSourcesDialog = false },
            title = { Text("Autoriser l'installation d'APK") },
            text = {
                Text(
                    "Pour installer les mises à jour automatiques depuis GitHub, autorisez VitalPulse " +
                        "à installer des applications inconnues dans les paramètres Android."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnknownSourcesDialog = false
                        context.startActivity(viewModel.buildInstallSettingsIntent())
                    }
                ) {
                    Text("Ouvrir les paramètres")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnknownSourcesDialog = false }) { Text("Plus tard") }
            }
        )
    }

    ProfileScreenContent(
        state = state,
        initialTab = initialTab,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onExportBackup = { onResult ->
            scope.launch {
                val jsonStr = viewModel.exportBackupJson()
                onResult(jsonStr)
            }
        },
        onImportBackup = { raw, onDone ->
            scope.launch {
                val res = viewModel.importBackupJson(raw, replaceExisting = false)
                onDone(res.isSuccess)
                snackbarHostState.showSnackbar(
                    if (res.isSuccess) "Données fusionnées avec succès"
                    else "Échec de l'import : JSON invalide"
                )
            }
        },
        onImportWithMode = { raw, replaceExisting, onDone ->
            scope.launch {
                val res = viewModel.importBackupJson(raw, replaceExisting = replaceExisting)
                onDone(res.isSuccess)
                snackbarHostState.showSnackbar(
                    when {
                        res.isFailure -> "Échec de l'import : JSON invalide"
                        replaceExisting -> "Base restaurée intégralement"
                        else -> "Sauvegarde fusionnée avec succès"
                    }
                )
            }
        },
        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        healthPermissions = viewModel.healthConnectPermissions,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreenContent(
    state: ProfileUiState,
    initialTab: Int,
    snackbarHostState: SnackbarHostState,
    onAction: (ProfileAction) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit,
    onImportBackup: (String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    healthPermissions: Set<String> = emptySet(),
    onImportWithMode: (String, Boolean, (Boolean) -> Unit) -> Unit = { raw, _, cb -> onImportBackup(raw, cb) },
    onNotify: (String) -> Unit = {}
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Profil, Stats & Auto-Update", style = MaterialTheme.typography.headlineMedium)
            }
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Mon Profil") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Stats & Poids") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("MàJ GitHub") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Rappels & Sécurité") })
            }

            when (selectedTab) {
                0 -> ProfileBiometricsTab(state = state, onAction = onAction)
                1 -> StatsAndWeightTab(
                    state = state,
                    healthPermissions = healthPermissions,
                    onAction = onAction
                )
                2 -> GitHubUpdaterTab(state = state, onAction = onAction)
                3 -> SecurityAndBackupTab(
                    state = state,
                    onAction = onAction,
                    onExportBackup = onExportBackup,
                    onImportWithMode = onImportWithMode,
                    onNotify = onNotify
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileBiometricsTab(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit
) {
    val p = state.profile
    var displayName by remember(p.displayName) { mutableStateOf(p.displayName) }
    var sex by remember(p.sex) { mutableStateOf(p.sex) }
    var ageText by remember(p.age) { mutableStateOf(p.age.toString()) }
    var heightText by remember(p.heightCm) { mutableStateOf(p.heightCm.toString()) }
    var weightText by remember(p.weightKg) { mutableStateOf(NumberFormatters.formatClean(p.weightKg)) }
    var targetWeightText by remember(p.targetWeightKg) { mutableStateOf(NumberFormatters.formatClean(p.targetWeightKg)) }
    var activity by remember(p.activityLevel) { mutableStateOf(p.activityLevel) }
    var goalType by remember(p.goalType) { mutableStateOf(p.goalType) }
    var customWaterText by remember(p.customWaterMl) { mutableStateOf(p.customWaterMl?.toString().orEmpty()) }
    var customKcalText by remember(p.customCaloriesKcal) { mutableStateOf(p.customCaloriesKcal?.toString().orEmpty()) }

    val draftProfile = p.copy(
        displayName = displayName.ifBlank { "Moi" },
        sex = sex,
        age = ageText.toIntOrNull() ?: p.age,
        heightCm = heightText.toIntOrNull() ?: p.heightCm,
        weightKg = weightText.replace(',', '.').toDoubleOrNull() ?: p.weightKg,
        targetWeightKg = targetWeightText.replace(',', '.').toDoubleOrNull() ?: p.targetWeightKg,
        activityLevel = activity,
        goalType = goalType,
        customWaterMl = customWaterText.toIntOrNull(),
        customCaloriesKcal = customKcalText.toIntOrNull()
    )
    val liveTargets = remember(draftProfile) { NutritionCalculator.calculateDailyTargets(draftProfile) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bio_inputs") {
            VitalCard {
                Text("Mes informations physiques", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Prénom / Pseudo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiologicalSex.entries.forEach { s ->
                        FilterChip(selected = sex == s, onClick = { sex = s }, label = { Text(s.labelFr) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it },
                        label = { Text("Âge") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("Taille (cm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Poids (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = targetWeightText,
                    onValueChange = { targetWeightText = it },
                    label = { Text("Poids cible (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Niveau d'activité", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActivityLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = activity == lvl,
                            onClick = { activity = lvl },
                            label = { Text(lvl.labelFr) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Objectif", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NutritionGoalType.entries.forEach { gt ->
                        FilterChip(
                            selected = goalType == gt,
                            onClick = { goalType = gt },
                            label = { Text(gt.labelFr) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customKcalText,
                        onValueChange = { customKcalText = it },
                        label = { Text("Forcer kcal (optionnel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customWaterText,
                        onValueChange = { customWaterText = it },
                        label = { Text("Forcer eau ml (opt.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cyclage calories Repos / Sport", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Adapte auto : ${p.restDayKcalDeltaPct}% repos · +${p.trainingDayKcalDeltaPct}% sport",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = p.restDayCalorieCyclingEnabled,
                        onCheckedChange = {
                            onAction(
                                ProfileAction.SetCyclingPreference(
                                    enabled = it,
                                    restDeltaPct = p.restDayKcalDeltaPct,
                                    trainingDeltaPct = p.trainingDayKcalDeltaPct
                                )
                            )
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bonus kcal actives (Health Connect)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Ajoute les pas/calories mesurés sur le téléphone",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = p.healthConnectStepsBonusEnabled,
                        onCheckedChange = { onAction(ProfileAction.SetHealthBonusEnabled(it)) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onAction(ProfileAction.SaveProfile(draftProfile)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enregistrer & recalculer mes besoins")
                }
            }
        }

        item(key = "computed_targets") {
            VitalCard(borderColor = ProteinEmerald.copy(alpha = 0.45f)) {
                Text(
                    text = "Apports journaliers recommandés (calcul intelligent)",
                    style = MaterialTheme.typography.titleMedium,
                    color = ProteinEmerald
                )
                Spacer(modifier = Modifier.height(8.dp))
                TargetLine("Métabolisme de base (BMR)", "${liveTargets.bmrKcal} kcal")
                TargetLine("Dépense totale (TDEE)", "${liveTargets.tdeeKcal} kcal")
                TargetLine("Objectif calorique cible", "${liveTargets.targetKcal} kcal / j", highlight = true)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                TargetLine("Protéines", "${NumberFormatters.formatClean(liveTargets.proteinG)} g / j")
                TargetLine("Glucides", "${NumberFormatters.formatClean(liveTargets.carbsG)} g / j")
                TargetLine("Lipides", "${NumberFormatters.formatClean(liveTargets.fatsG)} g / j")
                TargetLine("Acides gras saturés (max)", "${NumberFormatters.formatClean(liveTargets.saturatedFatsMaxG)} g / j")
                TargetLine("Sucres simples (max)", "${NumberFormatters.formatClean(liveTargets.sugarsMaxG)} g / j")
                TargetLine("Fibres recommandées", "${NumberFormatters.formatClean(liveTargets.fiberG)} g / j")
                TargetLine("Sel maximum", "${NumberFormatters.formatClean(liveTargets.saltMaxG)} g / j")
                TargetLine("Hydratation cible", NumberFormatters.formatMlOrCl(liveTargets.waterMl), highlight = true)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                TargetLine("Calcium", "${liveTargets.calciumMg.toInt()} mg / j")
                TargetLine("Fer", "${NumberFormatters.formatClean(liveTargets.ironMg)} mg / j")
                TargetLine("Vitamine C", "${liveTargets.vitaminCMg.toInt()} mg / j")
                TargetLine("Potassium", "${liveTargets.potassiumMg.toInt()} mg / j")
            }
        }
    }
}

@Composable
private fun StatsAndWeightTab(
    state: ProfileUiState,
    healthPermissions: Set<String>,
    onAction: (ProfileAction) -> Unit
) {
    val summary = state.analyticsSummary
    var weightInput by remember(state.profile.weightKg) {
        mutableStateOf(NumberFormatters.formatClean(state.profile.weightKg))
    }
    var weightNote by remember { mutableStateOf("") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "period_chips") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { days ->
                    FilterChip(
                        selected = state.selectedPeriodDays == days,
                        onClick = { onAction(ProfileAction.SelectAnalyticsPeriod(days)) },
                        label = { Text("$days jours") }
                    )
                }
            }
        }

        if (summary.heatmapCells.isNotEmpty()) {
            item(key = "activity_heatmap") {
                ActivityHeatmapCard(cells = summary.heatmapCells)
            }
        }

        item(key = "health_connect_card") {
            HealthConnectLocalCard(
                activity = state.healthActivity,
                requiredPermissions = healthPermissions,
                onSyncNow = { onAction(ProfileAction.SyncHealthConnect) },
                onPermissionsResult = { granted -> onAction(ProfileAction.HealthPermissionsResult(granted)) }
            )
        }

        item(key = "weight_logger") {
            VitalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = PulseOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enregistrer une pesée", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recalcul auto TDEE/macros à chaque pesée",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.profile.autoRecalculateNeedsOnWeightLog,
                        onCheckedChange = { onAction(ProfileAction.SetAutoRecalcWeight(it)) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("Poids (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightNote,
                        onValueChange = { weightNote = it },
                        label = { Text("Note (matin...)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val w = weightInput.replace(',', '.').toDoubleOrNull()
                        if (w != null && w in 30.0..250.0) {
                            onAction(ProfileAction.LogWeight(w, weightNote))
                            weightNote = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ajouter la pesée du jour")
                }
            }
        }

        item(key = "weight_chart") {
            WeightTrendChartCard(
                entries = summary.weightEntries,
                targetWeightKg = state.profile.targetWeightKg,
                latestWeightKg = summary.latestWeightKg,
                weightDeltaKg = summary.weightDeltaKg
            )
        }

        item(key = "kpi_summary") {
            VitalCard {
                Text("Moyennes sur ${summary.periodDays} jours", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                TargetLine("Calories moyennes", "${summary.avgKcal} kcal / j", highlight = true)
                TargetLine("Protéines moyennes", "${NumberFormatters.formatClean(summary.avgProteinG)} g / j")
                TargetLine("Hydratation moyenne", NumberFormatters.formatMlOrCl(summary.avgWaterMl))
                TargetLine("Jours objectif eau atteint", "${summary.waterGoalHitRatePct}%")
                TargetLine("Taux de complétion To-Do", "${summary.taskCompletionRatePct}%")
            }
        }

        item(key = "kcal_bars") {
            DailyBarsChartCard(
                title = "Calories quotidiennes",
                subtitle = "Ligne pointillée = ${state.targets.targetKcal} kcal · Vert >= cible",
                points = summary.dailyPoints,
                targetValue = state.targets.targetKcal.toDouble(),
                accentColor = PulseOrange,
                valueExtractor = { it.kcal.toDouble() }
            )
        }

        item(key = "water_bars") {
            DailyBarsChartCard(
                title = "Hydratation quotidienne",
                subtitle = "Ligne pointillée = ${NumberFormatters.formatMlOrCl(state.targets.waterMl)}",
                points = summary.dailyPoints,
                targetValue = state.targets.waterMl.toDouble(),
                accentColor = WaterCyan,
                valueExtractor = { it.waterMl.toDouble() }
            )
        }

        if (state.weightEntries.isNotEmpty()) {
            item(key = "weight_hist_title") {
                Text("Historique des pesées", style = MaterialTheme.typography.titleMedium)
            }
            items(state.weightEntries.reversed(), key = { "w_${it.id}" }) { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${NumberFormatters.formatClean(entry.weightKg)} kg",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = LocalDate.ofEpochDay(entry.dateEpochDay).format(dateFmt) +
                                    if (entry.note.isNotBlank()) " · ${entry.note}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onAction(ProfileAction.DeleteWeightEntry(entry.id)) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer cette pesée")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = if (highlight) PulseOrange else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun GitHubUpdaterTab(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit
) {
    val cfg = state.updateConfig
    val context = LocalContext.current
    val isDebugSignedInstall = remember(context) { isInstalledWithDebugCert(context) }
    var owner by remember(cfg.repoOwner) { mutableStateOf(cfg.repoOwner) }
    var repo by remember(cfg.repoName) { mutableStateOf(cfg.repoName) }
    var isPrivate by remember(cfg.isPrivateRepo) { mutableStateOf(cfg.isPrivateRepo) }
    var patInput by remember { mutableStateOf("") }
    var autoCheck by remember(cfg.autoCheckOnStartup) { mutableStateOf(cfg.autoCheckOnStartup) }
    var autoDownloadWifi by remember(cfg.autoDownloadOnWifi) { mutableStateOf(cfg.autoDownloadOnWifi) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isDebugSignedInstall) {
            item(key = "debug_key_warning") {
                VitalCard(borderColor = PulseOrange.copy(alpha = 0.5f)) {
                    Text(
                        text = "Passage unique vers la clé GitHub Release",
                        style = MaterialTheme.typography.titleSmall,
                        color = PulseOrange
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Cette installation utilise encore le certificat USB debug (#${BuildConfig.VERSION_CODE}). Pour éviter l'erreur « package en conflit » : exportez vos données dans Rappels & Sécurité, désinstallez l'app une seule fois, installez l'APK depuis GitHub, puis réimportez votre sauvegarde. Toutes les mises à jour suivantes se feront ensuite automatiquement sans rien perdre.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item(key = "installed_version") {
            VitalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = PulseOrange)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Version installée : v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Build #${BuildConfig.VERSION_CODE} · Commit ${BuildConfig.GIT_SHA}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                when (val check = state.checkState) {
                    UpdateCheckState.Idle -> {
                        Text(
                            "Appuyez ci-dessous pour vérifier si un push GitHub récent a produit un nouvel APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UpdateCheckState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Interrogation de l'API GitHub Releases...")
                        }
                    }
                    is UpdateCheckState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ProteinEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "À jour (${check.remoteTag ?: "dernière release"})",
                                color = ProteinEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    is UpdateCheckState.UpdateAvailable -> {
                        val m = check.manifest
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PulseOrange.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Nouvelle version GitHub : ${m.versionName} (Build #${m.versionCode})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PulseOrange
                                )
                                if (m.commitMessage.isNotBlank()) {
                                    Text(m.commitMessage, style = MaterialTheme.typography.bodySmall)
                                }
                                if (m.recentCommits.isNotEmpty()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Changelog des commits :", style = MaterialTheme.typography.labelMedium)
                                    }
                                    m.recentCommits.take(5).forEach { c ->
                                        Text(
                                            text = "• ${c.sha} : ${c.message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                when (val dl = state.downloadState) {
                                    is ApkDownloadState.Downloading -> {
                                        LinearProgressIndicator(
                                            progress = { dl.progress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "${dl.bytesRead / 1024} Ko / ${dl.totalBytes / 1024} Ko",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    is ApkDownloadState.ReadyToInstall -> {
                                        Button(
                                            onClick = { onAction(ProfileAction.InstallDownloadedApk(dl.apkFilePath)) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Installer l'APK prêt")
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onAction(ProfileAction.DownloadAndInstall(m)) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Télécharger & Installer maintenant")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is UpdateCheckState.Error -> {
                        Text(check.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAction(ProfileAction.CheckForUpdates) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Vérifier MàJ APK")
                    }
                    FilledTonalButton(
                        onClick = { onAction(ProfileAction.SyncFoodCatalog) },
                        enabled = !state.isSyncingCatalog,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.isSyncingCatalog) "Sync..." else "Sync Aliments")
                    }
                }
            }
        }

        item(key = "repo_config") {
            VitalCard {
                Text("Source GitHub (Privé ou Public masqué)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Chaque push sur main déclenche GitHub Actions, compile le nouvel APK signé et pousse la release.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isPrivate) "Dépôt Privé (recommandé)" else "Dépôt Public à nom masqué")
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text("Utilisateur GitHub (ex : priouzob)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = repo,
                    onValueChange = { repo = it },
                    label = { Text("Nom du dépôt (ex : vp-node-7f3a9c2e)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isPrivate) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = patInput,
                        onValueChange = { patInput = it },
                        label = {
                            Text(
                                if (cfg.hasPatToken) "Token GitHub configuré (laisser vide pour conserver)"
                                else "Token GitHub Fine-Grained (github_pat_...)"
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cfg.hasPatToken) {
                        TextButton(onClick = { onAction(ProfileAction.ClearPatToken) }) {
                            Text("Effacer le token enregistré")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vérifier au démarrage")
                    Switch(checked = autoCheck, onCheckedChange = { autoCheck = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pré-télécharger l'APK en Wi-Fi")
                    Switch(checked = autoDownloadWifi, onCheckedChange = { autoDownloadWifi = it })
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onAction(
                            ProfileAction.SaveUpdaterConfig(
                                repoOwner = owner,
                                repoName = repo,
                                isPrivateRepo = isPrivate,
                                patToken = patInput.takeIf { it.isNotBlank() },
                                autoCheckOnStartup = autoCheck,
                                autoDownloadOnWifi = autoDownloadWifi,
                                checkIntervalHours = cfg.checkIntervalHours
                            )
                        )
                        patInput = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sauvegarder la configuration GitHub")
                }
            }
        }
    }
}

@Composable
private fun SecurityAndBackupTab(
    state: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit,
    onImportWithMode: (String, Boolean, (Boolean) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val p = state.profile
    val rem = state.reminderSettings
    var pinInput by remember { mutableStateOf("") }

    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    val biometricSupported = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "smart_reminders") {
            VitalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = WaterCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rappels intelligents", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Rappels d'eau uniquement si vous prenez du retard sur votre rythme du jour, " +
                        "et bilan du soir si des séries/tâches restent à valider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Autoriser les notifications Android")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rappels rythme hydratation (${rem.hydrationStartHour}h–${rem.hydrationEndHour}h)")
                    Switch(
                        checked = rem.hydrationRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onAction(ProfileAction.SaveReminderSettings(rem.copy(hydrationRemindersEnabled = enabled)))
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bilan du soir séries & sport (${rem.eveningWrapUpHour}h)")
                    Switch(
                        checked = rem.eveningWrapUpEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onAction(ProfileAction.SaveReminderSettings(rem.copy(eveningWrapUpEnabled = enabled)))
                        }
                    )
                }
            }
        }

        item(key = "theme_card") {
            VitalCard {
                Text("Apparence", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode sombre (recommandé)")
                    Switch(
                        checked = p.darkThemePreferred,
                        onCheckedChange = { onAction(ProfileAction.SetThemePreference(it, p.dynamicColorEnabled)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Couleurs dynamiques Android (Material You)")
                    Switch(
                        checked = p.dynamicColorEnabled,
                        onCheckedChange = { onAction(ProfileAction.SetThemePreference(p.darkThemePreferred, it)) }
                    )
                }
            }
        }

        item(key = "pin_card") {
            VitalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = WaterCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sécurité : Code PIN & Biométrie", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Protège vos données personnelles à l'ouverture de l'application.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("Code PIN (4 à 6 chiffres)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = pinInput.length >= 4,
                        onClick = {
                            onAction(ProfileAction.SetPinCode(pinInput))
                            pinInput = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (p.pinLockCode.isNullOrBlank()) "Activer le PIN" else "Changer le PIN")
                    }
                    if (!p.pinLockCode.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { onAction(ProfileAction.SetPinCode(null)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Désactiver")
                        }
                    }
                }
                if (!p.pinLockCode.isNullOrBlank() && biometricSupported) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = ProteinEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Déverrouiller par empreinte / visage")
                        }
                        Switch(
                            checked = p.biometricLockEnabled,
                            onCheckedChange = { onAction(ProfileAction.SetBiometricEnabled(it)) }
                        )
                    }
                }
            }
        }

        item(key = "backup_card") {
            LocalBackupSafCard(
                onPrepareExportJson = onExportBackup,
                onImportBackup = onImportWithMode,
                onNotify = onNotify
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun isInstalledWithDebugCert(context: android.content.Context): Boolean {
    return runCatching {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            info.signingInfo?.apkContentsSigners
        } else {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
            info.signatures
        }
        val factory = CertificateFactory.getInstance("X.509")
        signatures?.any { sig ->
            val cert = factory.generateCertificate(ByteArrayInputStream(sig.toByteArray())) as? X509Certificate
            cert?.subjectX500Principal?.name?.contains("Android Debug", ignoreCase = true) == true
        } == true
    }.getOrDefault(false)
}

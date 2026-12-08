package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.health.HealthConnectManager
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.GitHubUpdaterRepository
import com.vitalpulse.app.data.repository.VitalPulseExtrasRepository
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.AnalyticsCalculator
import com.vitalpulse.app.domain.calculator.NutritionCalculator
import com.vitalpulse.app.domain.calculator.PeriodAnalyticsSummary
import com.vitalpulse.app.domain.calculator.PinHasher
import com.vitalpulse.app.domain.model.ApkDownloadState
import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.ReleaseManifest
import com.vitalpulse.app.domain.model.ReminderSettings
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.domain.model.UpdateConfig
import com.vitalpulse.app.domain.model.UserProfile
import com.vitalpulse.app.domain.model.WeightEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile = UserProfile(),
    val targets: DailyTargets = NutritionCalculator.calculateDailyTargets(UserProfile()),
    val updateConfig: UpdateConfig = UpdateConfig(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val checkState: UpdateCheckState = UpdateCheckState.Idle,
    val downloadState: ApkDownloadState = ApkDownloadState.Idle,
    val isSyncingCatalog: Boolean = false,
    val isUnlockedSession: Boolean = false,
    val weightEntries: List<WeightEntry> = emptyList(),
    val selectedPeriodDays: Int = 30,
    val healthActivity: HealthDailyActivity = HealthDailyActivity(),
    val analyticsSummary: PeriodAnalyticsSummary = AnalyticsCalculator.computePeriodSummary(
        endDate = LocalDate.now(),
        periodDays = 30,
        currentProfileWeightKg = 74.0,
        targets = NutritionCalculator.calculateDailyTargets(UserProfile()),
        logs = emptyList(),
        tasks = emptyList(),
        weightEntries = emptyList()
    )
) {
    val requiresPinUnlock: Boolean
        get() = !profile.pinLockCode.isNullOrBlank() && !isUnlockedSession
}

sealed interface ProfileAction {
    data class SaveProfile(val profile: UserProfile) : ProfileAction
    data class SaveUpdaterConfig(
        val repoOwner: String,
        val repoName: String,
        val isPrivateRepo: Boolean,
        val patToken: String?,
        val autoCheckOnStartup: Boolean,
        val autoDownloadOnWifi: Boolean,
        val checkIntervalHours: Int
    ) : ProfileAction
    data class SaveReminderSettings(val settings: ReminderSettings) : ProfileAction
    data object ClearPatToken : ProfileAction
    data object CheckForUpdates : ProfileAction
    data class DownloadAndInstall(val manifest: ReleaseManifest) : ProfileAction
    data class InstallDownloadedApk(val filePath: String) : ProfileAction
    data object SyncFoodCatalog : ProfileAction
    data class VerifyPin(val enteredPin: String) : ProfileAction
    data object UnlockWithBiometric : ProfileAction
    data class SetPinCode(val newPin: String?) : ProfileAction
    data class SetBiometricEnabled(val enabled: Boolean) : ProfileAction
    data class SetAutoRecalcWeight(val enabled: Boolean) : ProfileAction
    data class SetThemePreference(val darkTheme: Boolean, val dynamicColor: Boolean) : ProfileAction
    data class SelectAnalyticsPeriod(val days: Int) : ProfileAction
    data class LogWeight(
        val weightKg: Double,
        val note: String = "",
        val date: LocalDate = LocalDate.now()
    ) : ProfileAction
    data class DeleteWeightEntry(val entryId: Long) : ProfileAction
    data object SyncHealthConnect : ProfileAction
    data class HealthPermissionsResult(val granted: Set<String>) : ProfileAction
    data class SetCyclingPreference(
        val enabled: Boolean,
        val restDeltaPct: Int,
        val trainingDeltaPct: Int
    ) : ProfileAction
    data class SetHealthBonusEnabled(val enabled: Boolean) : ProfileAction
}

sealed interface ProfileEvent {
    data class ShowMessage(val message: String) : ProfileEvent
    data class LaunchApkInstaller(val filePath: String) : ProfileEvent
    data object RequestUnknownSourcesPermission : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: VitalPulseRepository,
    private val extrasRepository: VitalPulseExtrasRepository,
    private val updaterRepository: GitHubUpdaterRepository,
    private val healthConnectManager: HealthConnectManager,
    configStore: SecureUpdaterConfigStore
) : ViewModel() {

    private val _isSyncingCatalog = MutableStateFlow(false)
    private val _isUnlockedSession = MutableStateFlow(false)
    private val _selectedPeriodDays = MutableStateFlow(30)
    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val healthConnectPermissions: Set<String> = healthConnectManager.requiredPermissions

    private val today = LocalDate.now()
    private val historyStart = today.minusDays(111)

    private val analyticsFlow = combine(
        repository.observeProfile(),
        repository.observeWeightEntries(),
        repository.observeLogsInRange(historyStart, today),
        repository.observeTasksInRange(historyStart, today),
        extrasRepository.observeAllOverrides()
    ) { profile, weights, logs, tasks, overrides ->
        AnalyticsInput(profile, weights, logs, tasks, overrides)
    }

    private val updaterFlow = combine(
        updaterRepository.config,
        updaterRepository.reminderSettings,
        updaterRepository.checkState,
        updaterRepository.downloadState,
        _isSyncingCatalog
    ) { cfg, rem, check, dl, syncing ->
        UpdaterInput(cfg, rem, check, dl, syncing)
    }

    private val profileHealthFlow = combine(
        configStore.healthDailyMap,
        configStore.healthActivity
    ) { healthMap, healthMeta -> healthMap to healthMeta }

    private val computedProfileSummaryFlow = combine(
        analyticsFlow,
        _selectedPeriodDays,
        profileHealthFlow,
        _isUnlockedSession
    ) { analytics, periodDays, (healthMap, healthMeta), unlocked ->
        val today = LocalDate.now()
        val health = configStore.resolveHealthForDate(
            map = healthMap,
            fallbackMeta = healthMeta,
            date = today,
            today = today
        )
        val todayRest = analytics.overrides.firstOrNull { it.dateEpochDay == today.toEpochDay() }?.isRestDay == true
        val targets = NutritionCalculator.calculateDailyTargets(
            profile = analytics.profile,
            isRestDay = todayRest,
            extraActiveKcal = health.activeKcal
        )
        val summary = AnalyticsCalculator.computePeriodSummary(
            endDate = today,
            periodDays = periodDays,
            currentProfileWeightKg = analytics.profile.weightKg,
            targets = targets,
            logs = analytics.logs,
            tasks = analytics.tasks,
            weightEntries = analytics.weights,
            dayOverrides = analytics.overrides
        )
        ProfileUiState(
            profile = analytics.profile,
            targets = targets,
            isUnlockedSession = unlocked,
            weightEntries = analytics.weights,
            selectedPeriodDays = periodDays,
            healthActivity = health,
            analyticsSummary = summary
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<ProfileUiState> = combine(
        computedProfileSummaryFlow,
        updaterFlow
    ) { computed, updater ->
        computed.copy(
            updateConfig = updater.config,
            reminderSettings = updater.reminderSettings,
            checkState = updater.checkState,
            downloadState = updater.downloadState,
            isSyncingCatalog = updater.isSyncingCatalog
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(30_000),
        initialValue = ProfileUiState()
    )

    init {
        viewModelScope.launch {
            healthConnectManager.refreshTodayActivity()
            if (canAutoCheckOnStartup(updaterRepository.config.value)) {
                updaterRepository.checkForUpdates()
            }
        }
    }

    private fun canAutoCheckOnStartup(cfg: UpdateConfig): Boolean =
        cfg.autoCheckOnStartup &&
            cfg.repoOwner.isNotBlank() &&
            cfg.repoName.isNotBlank() &&
            (!cfg.isPrivateRepo || cfg.hasPatToken)

    fun onAction(action: ProfileAction) {
        when (action) {
            is ProfileAction.SaveProfile -> viewModelScope.launch {
                repository.saveProfile(action.profile.copy(onboardingCompleted = true))
                _events.send(ProfileEvent.ShowMessage("Profil & apports recalculés intelligemment"))
            }
            is ProfileAction.SaveUpdaterConfig -> viewModelScope.launch {
                updaterRepository.saveConfig(
                    repoOwner = action.repoOwner,
                    repoName = action.repoName,
                    isPrivateRepo = action.isPrivateRepo,
                    patToken = action.patToken,
                    autoCheckOnStartup = action.autoCheckOnStartup,
                    autoDownloadOnWifi = action.autoDownloadOnWifi,
                    checkIntervalHours = action.checkIntervalHours
                )
                _events.send(ProfileEvent.ShowMessage("Configuration GitHub sauvegardée (chiffrée)"))
            }
            is ProfileAction.SaveReminderSettings -> viewModelScope.launch {
                updaterRepository.saveReminderSettings(action.settings)
                _events.send(ProfileEvent.ShowMessage("Rappels intelligents mis à jour"))
            }
            ProfileAction.ClearPatToken -> viewModelScope.launch {
                updaterRepository.clearPatToken()
                _events.send(ProfileEvent.ShowMessage("Token GitHub supprimé"))
            }
            ProfileAction.CheckForUpdates -> viewModelScope.launch {
                when (val res = updaterRepository.checkForUpdates()) {
                    is UpdateCheckState.UpdateAvailable ->
                        _events.send(ProfileEvent.ShowMessage("Mise à jour ${res.manifest.versionName} disponible !"))
                    is UpdateCheckState.UpToDate ->
                        _events.send(ProfileEvent.ShowMessage("Votre application est déjà à jour"))
                    is UpdateCheckState.Error ->
                        _events.send(ProfileEvent.ShowMessage(res.message))
                    else -> Unit
                }
            }
            is ProfileAction.DownloadAndInstall -> {
                updaterRepository.downloadUpdate(action.manifest)
                    .onEach { dlState ->
                        if (dlState is ApkDownloadState.ReadyToInstall) {
                            triggerInstallOrPermission(dlState.apkFilePath)
                        } else if (dlState is ApkDownloadState.Failed) {
                            _events.send(ProfileEvent.ShowMessage(dlState.message))
                        }
                    }
                    .launchIn(viewModelScope)
            }
            is ProfileAction.InstallDownloadedApk -> viewModelScope.launch {
                triggerInstallOrPermission(action.filePath)
            }
            ProfileAction.SyncFoodCatalog -> viewModelScope.launch {
                _isSyncingCatalog.value = true
                updaterRepository.syncCatalogFromGitHub().fold(
                    onSuccess = { count ->
                        _events.send(ProfileEvent.ShowMessage("$count aliments synchronisés depuis GitHub"))
                    },
                    onFailure = { err ->
                        _events.send(ProfileEvent.ShowMessage(err.message ?: "Erreur sync catalogue"))
                    }
                )
                _isSyncingCatalog.value = false
            }
            is ProfileAction.VerifyPin -> viewModelScope.launch {
                val expected = uiState.value.profile.pinLockCode
                if (expected.isNullOrBlank() || PinHasher.verifyPin(action.enteredPin, expected)) {
                    if (!expected.isNullOrBlank() && !PinHasher.isHashed(expected)) {
                        repository.saveProfile(uiState.value.profile.copy(pinLockCode = PinHasher.hashPin(action.enteredPin)))
                    }
                    _isUnlockedSession.value = true
                } else {
                    _events.send(ProfileEvent.ShowMessage("Code PIN incorrect"))
                }
            }
            ProfileAction.UnlockWithBiometric -> {
                _isUnlockedSession.value = true
            }
            is ProfileAction.SetPinCode -> viewModelScope.launch {
                val current = uiState.value.profile
                val cleanPin = action.newPin?.takeIf { it.length >= 4 }
                val storedHash = cleanPin?.let { PinHasher.hashPin(it) }
                repository.saveProfile(
                    current.copy(
                        pinLockCode = storedHash,
                        biometricLockEnabled = if (cleanPin == null) false else current.biometricLockEnabled
                    )
                )
                _isUnlockedSession.value = true
                _events.send(
                    ProfileEvent.ShowMessage(
                        if (cleanPin == null) "Verrouillage PIN désactivé" else "Code PIN activé (haché SHA-256)"
                    )
                )
            }
            is ProfileAction.SetBiometricEnabled -> viewModelScope.launch {
                val current = uiState.value.profile
                repository.saveProfile(current.copy(biometricLockEnabled = action.enabled))
                _events.send(
                    ProfileEvent.ShowMessage(
                        if (action.enabled) "Déverrouillage biométrique activé" else "Biométrie désactivée"
                    )
                )
            }
            is ProfileAction.SetAutoRecalcWeight -> viewModelScope.launch {
                val current = uiState.value.profile
                repository.saveProfile(current.copy(autoRecalculateNeedsOnWeightLog = action.enabled))
            }
            is ProfileAction.SetThemePreference -> viewModelScope.launch {
                val current = uiState.value.profile
                repository.saveProfile(
                    current.copy(
                        darkThemePreferred = action.darkTheme,
                        dynamicColorEnabled = action.dynamicColor
                    )
                )
            }
            is ProfileAction.SelectAnalyticsPeriod -> {
                _selectedPeriodDays.value = action.days.coerceIn(7, 90)
            }
            is ProfileAction.LogWeight -> viewModelScope.launch {
                val newKcal = repository.logWeightEntry(action.date, action.weightKg, action.note)
                val msg = if (newKcal != null) {
                    "Pesée enregistrée · Cible recalculée : $newKcal kcal / j"
                } else {
                    "Pesée enregistrée dans l'historique"
                }
                _events.send(ProfileEvent.ShowMessage(msg))
            }
            is ProfileAction.DeleteWeightEntry -> viewModelScope.launch {
                repository.deleteWeightEntry(action.entryId)
                _events.send(ProfileEvent.ShowMessage("Pesée supprimée"))
            }
            ProfileAction.SyncHealthConnect -> viewModelScope.launch {
                val activity = healthConnectManager.refreshTodayActivity()
                val msg = when {
                    !activity.sdkAvailable -> "Health Connect non installé sur cet appareil"
                    !activity.permissionsGranted -> "Autorisez l'accès Health Connect pour lire vos pas"
                    else -> "${activity.steps} pas · +${activity.activeKcal} kcal actives synchronisées"
                }
                _events.send(ProfileEvent.ShowMessage(msg))
            }
            is ProfileAction.HealthPermissionsResult -> viewModelScope.launch {
                val activity = healthConnectManager.refreshTodayActivity()
                if (activity.permissionsGranted) {
                    _events.send(ProfileEvent.ShowMessage("Health Connect connecté (${activity.steps} pas aujourd'hui)"))
                } else {
                    _events.send(ProfileEvent.ShowMessage("Permissions Health Connect refusées"))
                }
            }
            is ProfileAction.SetCyclingPreference -> viewModelScope.launch {
                val current = uiState.value.profile
                repository.saveProfile(
                    current.copy(
                        restDayCalorieCyclingEnabled = action.enabled,
                        restDayKcalDeltaPct = action.restDeltaPct.coerceIn(-30, 0),
                        trainingDayKcalDeltaPct = action.trainingDeltaPct.coerceIn(0, 25)
                    )
                )
                _events.send(ProfileEvent.ShowMessage("Cyclage Sport / Repos mis à jour"))
            }
            is ProfileAction.SetHealthBonusEnabled -> viewModelScope.launch {
                val current = uiState.value.profile
                repository.saveProfile(current.copy(healthConnectStepsBonusEnabled = action.enabled))
            }
        }
    }

    private suspend fun triggerInstallOrPermission(filePath: String) {
        if (!updaterRepository.canRequestPackageInstalls()) {
            _events.send(ProfileEvent.RequestUnknownSourcesPermission)
        } else {
            val launched = updaterRepository.launchApkInstaller(filePath)
            if (!launched) {
                _events.send(ProfileEvent.ShowMessage("Fichier APK introuvable"))
            } else {
                _events.send(ProfileEvent.LaunchApkInstaller(filePath))
            }
        }
    }

    suspend fun exportBackupJson(): String = extrasRepository.exportFullBackupJson()

    suspend fun importBackupJson(rawJson: String, replaceExisting: Boolean = false): Result<Unit> =
        extrasRepository.importFullBackupJson(rawJson, replaceExisting)

    fun buildInstallSettingsIntent() = updaterRepository.buildInstallSettingsIntent()

    private data class AnalyticsInput(
        val profile: UserProfile,
        val weights: List<WeightEntry>,
        val logs: List<FoodLogEntry>,
        val tasks: List<DailyTaskInstance>,
        val overrides: List<DayOverride>
    )

    private data class UpdaterInput(
        val config: UpdateConfig,
        val reminderSettings: ReminderSettings,
        val checkState: UpdateCheckState,
        val downloadState: ApkDownloadState,
        val isSyncingCatalog: Boolean
    )
}

package com.vitalpulse.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.vitalpulse.app.BuildConfig
import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.FridgePantryItem
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.domain.model.MuscleFocus
import com.vitalpulse.app.domain.model.ReminderSettings
import com.vitalpulse.app.domain.model.SportCoachConfig
import com.vitalpulse.app.domain.model.SportIntent
import com.vitalpulse.app.domain.model.UpdateConfig
import com.vitalpulse.app.domain.model.WorkoutSessionLog
import java.time.LocalDate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class SecureUpdaterConfigStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = createEncryptedPrefs(context)
    private val storeJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<UpdateConfig> = _config.asStateFlow()

    private val _reminderSettings = MutableStateFlow(readReminderSettings())
    val reminderSettings: StateFlow<ReminderSettings> = _reminderSettings.asStateFlow()

    private val healthWriteLock = Any()
    private val _healthDailyMap = MutableStateFlow(readInitialHealthDailyMap())
    val healthDailyMap: StateFlow<Map<Long, HealthDailyActivity>> = _healthDailyMap.asStateFlow()

    private val _healthActivity = MutableStateFlow(resolveHealthForDate(_healthDailyMap.value, readHealthMeta(), LocalDate.now()))
    val healthActivity: StateFlow<HealthDailyActivity> = _healthActivity.asStateFlow()

    private val _shoppingExclusions = MutableStateFlow(readShoppingExclusions())
    val shoppingExclusions: StateFlow<List<String>> = _shoppingExclusions.asStateFlow()

    private val _fridgePantryItems = MutableStateFlow(readFridgePantryItems())
    val fridgePantryItems: StateFlow<List<FridgePantryItem>> = _fridgePantryItems.asStateFlow()

    private val _sportCoachConfig = MutableStateFlow(readSportCoachConfig())
    val sportCoachConfig: StateFlow<SportCoachConfig> = _sportCoachConfig.asStateFlow()

    private val _workoutLogs = MutableStateFlow(readWorkoutLogs())
    val workoutLogs: StateFlow<List<WorkoutSessionLog>> = _workoutLogs.asStateFlow()

    private val _hasGeminiKey = MutableStateFlow(getGeminiApiKey().isNotBlank())
    val hasGeminiKey: StateFlow<Boolean> = _hasGeminiKey.asStateFlow()

    fun recordWorkoutLog(log: WorkoutSessionLog) {
        val nextId = if (log.id > 0L) log.id else (_workoutLogs.value.maxOfOrNull { it.id } ?: 0L) + 1L
        val updated = (listOf(log.copy(id = nextId)) + _workoutLogs.value)
            .sortedByDescending { it.completedAtMillis }
            .take(120)
        saveWorkoutLogs(updated)
    }

    fun deleteWorkoutLog(id: Long) {
        saveWorkoutLogs(_workoutLogs.value.filterNot { it.id == id })
    }

    private fun saveWorkoutLogs(logs: List<WorkoutSessionLog>) {
        prefs.edit().putString(KEY_WORKOUT_LOGS_JSON, storeJson.encodeToString(logs)).apply()
        _workoutLogs.value = logs
    }

    private fun readWorkoutLogs(): List<WorkoutSessionLog> {
        val raw = prefs.getString(KEY_WORKOUT_LOGS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { storeJson.decodeFromString<List<WorkoutSessionLog>>(raw) }.getOrDefault(emptyList())
    }

    fun saveSportCoachConfig(config: SportCoachConfig) {
        val safe = config.copy(
            daysPerWeek = config.daysPerWeek.coerceIn(2, 5),
            durationMinutes = config.durationMinutes.coerceIn(20, 75)
        )
        prefs.edit()
            .putString(KEY_SPORT_EQUIPMENT, safe.equipment.name)
            .putString(KEY_SPORT_INTENT, safe.intent.name)
            .putString(KEY_SPORT_FOCUS, safe.focus.name)
            .putInt(KEY_SPORT_DAYS, safe.daysPerWeek)
            .putInt(KEY_SPORT_DURATION, safe.durationMinutes)
            .apply()
        _sportCoachConfig.value = safe
    }

    private fun readSportCoachConfig(): SportCoachConfig {
        val eq = prefs.getString(KEY_SPORT_EQUIPMENT, null)
            ?.let { raw -> EquipmentMode.entries.firstOrNull { it.name == raw } }
            ?: EquipmentMode.BODYWEIGHT
        val intent = prefs.getString(KEY_SPORT_INTENT, null)
            ?.let { raw -> SportIntent.entries.firstOrNull { it.name == raw } }
            ?: SportIntent.AUTO_GUIDE
        val focus = prefs.getString(KEY_SPORT_FOCUS, null)
            ?.let { raw -> MuscleFocus.entries.firstOrNull { it.name == raw } }
            ?: MuscleFocus.FULL_BODY
        val days = prefs.getInt(KEY_SPORT_DAYS, 3).coerceIn(2, 5)
        val duration = prefs.getInt(KEY_SPORT_DURATION, 35).coerceIn(20, 75)
        return SportCoachConfig(
            equipment = eq,
            intent = intent,
            focus = focus,
            daysPerWeek = days,
            durationMinutes = duration
        )
    }

    fun addFridgePantryItem(name: String, amountGramsOrMl: Double? = null, isLiquid: Boolean = false) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val amount = (amountGramsOrMl ?: guessDefaultFridgeAmount(clean)).coerceIn(5.0, 2000.0)
        val current = _fridgePantryItems.value.toMutableList()
        val idx = current.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        if (idx >= 0) {
            current[idx] = current[idx].copy(amountGramsOrMl = amount, isLiquid = isLiquid)
        } else {
            current.add(FridgePantryItem(name = clean, amountGramsOrMl = amount, isLiquid = isLiquid))
        }
        saveFridgePantryItems(current)
    }

    fun updateFridgePantryItemAmount(name: String, amountGramsOrMl: Double) {
        val clean = name.trim()
        val safeAmt = amountGramsOrMl.coerceIn(5.0, 2000.0)
        val updated = _fridgePantryItems.value.map { item ->
            if (item.name.equals(clean, ignoreCase = true)) {
                item.copy(amountGramsOrMl = safeAmt)
            } else {
                item
            }
        }
        saveFridgePantryItems(updated)
    }

    fun removeFridgeIngredient(name: String) {
        val clean = name.trim()
        val current = _fridgePantryItems.value.filterNot { it.name.equals(clean, ignoreCase = true) }
        saveFridgePantryItems(current)
    }

    fun clearFridgeIngredients() {
        saveFridgePantryItems(emptyList())
    }

    private fun saveFridgePantryItems(items: List<FridgePantryItem>) {
        val cleanList = items.map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.lowercase() }
        prefs.edit()
            .putString(KEY_FRIDGE_PANTRY_JSON, storeJson.encodeToString(cleanList))
            .putString(KEY_FRIDGE_INGREDIENTS, cleanList.joinToString("|") { it.name })
            .apply()
        _fridgePantryItems.value = cleanList
    }

    private fun readFridgePantryItems(): List<FridgePantryItem> {
        val jsonRaw = prefs.getString(KEY_FRIDGE_PANTRY_JSON, null).orEmpty()
        if (jsonRaw.isNotBlank()) {
            val decoded = runCatching { storeJson.decodeFromString<List<FridgePantryItem>>(jsonRaw) }.getOrNull()
            if (decoded != null) return decoded
        }
        val legacyRaw = prefs.getString(KEY_FRIDGE_INGREDIENTS, "").orEmpty()
        if (legacyRaw.isBlank()) return emptyList()
        return legacyRaw.split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .map { FridgePantryItem(name = it, amountGramsOrMl = guessDefaultFridgeAmount(it)) }
    }

    private fun guessDefaultFridgeAmount(name: String): Double {
        val low = name.lowercase()
        return when {
            low.contains("mayo") || low.contains("ketchup") || low.contains("moutarde") ||
                low.contains("beurre") || low.contains("huile") || low.contains("pesto") ||
                low.contains("vinaigrette") -> 15.0
            low.contains("emmental") || low.contains("fromage") || low.contains("feta") ||
                low.contains("amande") || low.contains("chocolat") -> 30.0
            low.contains("compote") || low.contains("yaourt") || low.contains("skyr") -> 100.0
            low.contains("lait") || low.contains("boisson") || low.contains("jus") -> 200.0
            else -> 120.0
        }
    }

    fun toggleShoppingExclusion(term: String) {
        val clean = term.trim().lowercase()
        if (clean.isBlank()) return
        val current = _shoppingExclusions.value.toMutableList()
        if (current.any { it.equals(clean, ignoreCase = true) }) {
            current.removeAll { it.equals(clean, ignoreCase = true) }
        } else {
            current.add(clean)
        }
        saveShoppingExclusions(current)
    }

    fun addShoppingExclusion(term: String) {
        val clean = term.trim().lowercase()
        if (clean.isBlank()) return
        val current = _shoppingExclusions.value.toMutableList()
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            current.add(clean)
            saveShoppingExclusions(current)
        }
    }

    fun removeShoppingExclusion(term: String) {
        val clean = term.trim().lowercase()
        val current = _shoppingExclusions.value.filterNot { it.equals(clean, ignoreCase = true) }
        saveShoppingExclusions(current)
    }

    private fun saveShoppingExclusions(terms: List<String>) {
        val normalized = terms.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
        prefs.edit().putString(KEY_SHOPPING_EXCLUSIONS, normalized.joinToString("|")).apply()
        _shoppingExclusions.value = normalized
    }

    private fun readShoppingExclusions(): List<String> {
        val raw = prefs.getString(KEY_SHOPPING_EXCLUSIONS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split("|").map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
    }

    fun saveHealthPermissionsMeta(sdkAvailable: Boolean, permissionsGranted: Boolean) {
        synchronized(healthWriteLock) {
            prefs.edit()
                .putBoolean(KEY_HEALTH_SDK_AVAIL, sdkAvailable)
                .putBoolean(KEY_HEALTH_PERMS_GRANTED, permissionsGranted)
                .apply()
            val updatedMap = _healthDailyMap.value.mapValues { (_, entry) ->
                entry.copy(sdkAvailable = sdkAvailable, permissionsGranted = permissionsGranted)
            }
            _healthDailyMap.value = updatedMap
            _healthActivity.value = getActivityForDate(LocalDate.now())
        }
    }

    fun recordHealthActivity(activity: HealthDailyActivity, epochDay: Long = LocalDate.now().toEpochDay()) {
        synchronized(healthWriteLock) {
            val today = LocalDate.now()
            val todayEpoch = today.toEpochDay()
            prefs.edit()
                .putBoolean(KEY_HEALTH_SDK_AVAIL, activity.sdkAvailable)
                .putBoolean(KEY_HEALTH_PERMS_GRANTED, activity.permissionsGranted)
                .apply()
            if (epochDay <= todayEpoch) {
                val safeEntry = activity.copy(
                    steps = activity.steps.coerceAtLeast(0L),
                    activeKcal = activity.activeKcal.coerceAtLeast(0)
                )
                val minKeepEpoch = today.minusDays(90).toEpochDay()
                val nextMap = _healthDailyMap.value
                    .filterKeys { it in minKeepEpoch..todayEpoch }
                    .toMutableMap()
                nextMap[epochDay] = safeEntry
                persistHealthDailyMap(nextMap, todayEpoch)
            }
            _healthActivity.value = getActivityForDate(today, today)
        }
    }

    fun getActivityForDate(date: LocalDate, today: LocalDate = LocalDate.now()): HealthDailyActivity {
        val meta = readHealthMeta()
        return resolveHealthForDate(_healthDailyMap.value, meta, date, today)
    }

    fun getCurrentTodayActivity(): HealthDailyActivity =
        getActivityForDate(LocalDate.now()).also { _healthActivity.value = it }

    fun adjustManualStepsForDate(
        date: LocalDate,
        delta: Long,
        today: LocalDate = LocalDate.now()
    ): HealthDailyActivity {
        if (date.isAfter(today)) return getActivityForDate(date, today)
        val current = getActivityForDate(date, today)
        return setManualStepsForDate(date, current.steps + delta, today)
    }

    fun setManualStepsForDate(
        date: LocalDate,
        steps: Long,
        today: LocalDate = LocalDate.now()
    ): HealthDailyActivity {
        if (date.isAfter(today)) return getActivityForDate(date, today)
        synchronized(healthWriteLock) {
            val current = getActivityForDate(date, today)
            val safeSteps = steps.coerceIn(0L, 100_000L)
            val estimatedKcal = ((safeSteps / 1000.0) * 40.0).roundToInt()
            val updated = current.copy(
                steps = safeSteps,
                activeKcal = estimatedKcal,
                lastSyncMillis = System.currentTimeMillis(),
                isManualOverride = true
            )
            recordHealthActivity(updated, date.toEpochDay())
            return updated
        }
    }

    fun adjustTodayManualSteps(delta: Long): HealthDailyActivity =
        adjustManualStepsForDate(LocalDate.now(), delta)

    fun setTodayManualSteps(steps: Long): HealthDailyActivity =
        setManualStepsForDate(LocalDate.now(), steps)

    fun resolveHealthForDate(
        map: Map<Long, HealthDailyActivity>,
        fallbackMeta: HealthDailyActivity,
        date: LocalDate,
        today: LocalDate = LocalDate.now()
    ): HealthDailyActivity {
        if (date.isAfter(today)) {
            return HealthDailyActivity(
                steps = 0L,
                activeKcal = 0,
                lastSyncMillis = 0L,
                sdkAvailable = fallbackMeta.sdkAvailable,
                permissionsGranted = fallbackMeta.permissionsGranted
            )
        }
        val stored = map[date.toEpochDay()] ?: return HealthDailyActivity(
            sdkAvailable = fallbackMeta.sdkAvailable,
            permissionsGranted = fallbackMeta.permissionsGranted
        )
        return stored.copy(
            sdkAvailable = fallbackMeta.sdkAvailable,
            permissionsGranted = fallbackMeta.permissionsGranted
        )
    }

    private fun readHealthMeta(): HealthDailyActivity = HealthDailyActivity(
        sdkAvailable = prefs.getBoolean(KEY_HEALTH_SDK_AVAIL, false),
        permissionsGranted = prefs.getBoolean(KEY_HEALTH_PERMS_GRANTED, false)
    )

    private fun persistHealthDailyMap(nextMap: Map<Long, HealthDailyActivity>, todayEpoch: Long) {
        val compact = nextMap.mapKeys { it.key.toString() }
        val todayEntry = nextMap[todayEpoch]
        prefs.edit().apply {
            putString(KEY_HEALTH_DAILY_JSON, storeJson.encodeToString(compact))
            if (todayEntry != null) {
                putLong(KEY_HEALTH_EPOCH_DAY, todayEpoch)
                putLong(KEY_HEALTH_STEPS, todayEntry.steps)
                putInt(KEY_HEALTH_ACTIVE_KCAL, todayEntry.activeKcal)
                putLong(KEY_HEALTH_LAST_SYNC_MS, todayEntry.lastSyncMillis)
            }
        }.apply()
        _healthDailyMap.value = nextMap
    }

    private fun readInitialHealthDailyMap(): Map<Long, HealthDailyActivity> {
        val todayEpoch = LocalDate.now().toEpochDay()
        val meta = readHealthMeta()
        val rawJson = prefs.getString(KEY_HEALTH_DAILY_JSON, null).orEmpty()
        val parsed = if (rawJson.isNotBlank()) {
            runCatching {
                storeJson.decodeFromString<Map<String, HealthDailyActivity>>(rawJson)
                    .mapNotNull { (k, v) -> k.toLongOrNull()?.let { day -> day to v } }
                    .toMap()
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        val legacyEpoch = prefs.getLong(KEY_HEALTH_EPOCH_DAY, -1L)
        if (parsed.isEmpty() && legacyEpoch in 1L..todayEpoch) {
            val legacySteps = prefs.getLong(KEY_HEALTH_STEPS, 0L)
            val legacyKcal = prefs.getInt(KEY_HEALTH_ACTIVE_KCAL, 0)
            if (legacySteps > 0L || legacyKcal > 0) {
                return mapOf(
                    legacyEpoch to HealthDailyActivity(
                        steps = legacySteps,
                        activeKcal = legacyKcal,
                        lastSyncMillis = prefs.getLong(KEY_HEALTH_LAST_SYNC_MS, 0L),
                        sdkAvailable = meta.sdkAvailable,
                        permissionsGranted = meta.permissionsGranted
                    )
                )
            }
        }
        return parsed.filterKeys { it <= todayEpoch }
    }

    fun getPatToken(): String {
        val stored = prefs.getString(KEY_PAT_TOKEN, null)?.trim().orEmpty()
        if (stored.isNotBlank()) return stored
        return BuildConfig.BUNDLED_UPDATER_TOKEN.trim()
    }

    fun saveConfig(
        repoOwner: String,
        repoName: String,
        isPrivateRepo: Boolean,
        patToken: String?,
        autoCheckOnStartup: Boolean,
        autoDownloadOnWifi: Boolean,
        checkIntervalHours: Int
    ) {
        val editor = prefs.edit()
            .putString(KEY_REPO_OWNER, repoOwner.trim())
            .putString(KEY_REPO_NAME, repoName.trim())
            .putBoolean(KEY_IS_PRIVATE, isPrivateRepo)
            .putBoolean(KEY_AUTO_CHECK, autoCheckOnStartup)
            .putBoolean(KEY_AUTO_DOWNLOAD_WIFI, autoDownloadOnWifi)
            .putInt(KEY_CHECK_INTERVAL_H, checkIntervalHours.coerceIn(1, 72))

        if (patToken != null) {
            if (patToken.isBlank()) {
                editor.remove(KEY_PAT_TOKEN)
            } else {
                editor.putString(KEY_PAT_TOKEN, patToken.trim())
            }
        }
        editor.apply()
        _config.value = readConfig()
    }

    fun saveReminderSettings(settings: ReminderSettings) {
        prefs.edit()
            .putBoolean(KEY_REM_HYDRATION_EN, settings.hydrationRemindersEnabled)
            .putInt(KEY_REM_HYDRATION_START, settings.hydrationStartHour.coerceIn(5, 20))
            .putInt(KEY_REM_HYDRATION_END, settings.hydrationEndHour.coerceIn(6, 23))
            .putInt(KEY_REM_HYDRATION_INT, settings.hydrationIntervalHours.coerceIn(1, 8))
            .putBoolean(KEY_REM_EVENING_EN, settings.eveningWrapUpEnabled)
            .putInt(KEY_REM_EVENING_HOUR, settings.eveningWrapUpHour.coerceIn(16, 23))
            .apply()
        _reminderSettings.value = readReminderSettings()
    }

    fun getLastHydrationNotifMillis(): Long = prefs.getLong(KEY_REM_LAST_HYDRATION_MS, 0L)

    fun recordHydrationNotifMillis(millis: Long) {
        prefs.edit().putLong(KEY_REM_LAST_HYDRATION_MS, millis).apply()
    }

    fun getLastEveningNotifEpochDay(): Long = prefs.getLong(KEY_REM_LAST_EVENING_DAY, -1L)

    fun recordEveningNotifEpochDay(epochDay: Long) {
        prefs.edit().putLong(KEY_REM_LAST_EVENING_DAY, epochDay).apply()
    }

    fun clearPatToken() {
        prefs.edit().remove(KEY_PAT_TOKEN).apply()
        _config.value = readConfig()
    }

    fun getGeminiApiKey(): String =
        prefs.getString(KEY_GEMINI_VISION_KEY, null)?.trim().orEmpty()

    fun hasGeminiApiKey(): Boolean = getGeminiApiKey().isNotBlank()

    fun saveGeminiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        prefs.edit().apply {
            if (clean.isBlank()) remove(KEY_GEMINI_VISION_KEY)
            else putString(KEY_GEMINI_VISION_KEY, clean)
        }.apply()
        _hasGeminiKey.value = clean.isNotBlank()
    }

    fun recordCheckResult(remoteVersionCode: Int?, remoteTag: String?) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_CHECK, now)
            .apply {
                if (remoteVersionCode != null) putInt(KEY_LAST_REMOTE_VC, remoteVersionCode)
                if (remoteTag != null) putString(KEY_LAST_REMOTE_TAG, remoteTag)
            }
            .apply()
        _config.update {
            it.copy(
                lastCheckMillis = now,
                lastKnownRemoteVersionCode = remoteVersionCode ?: it.lastKnownRemoteVersionCode,
                lastKnownRemoteTag = remoteTag ?: it.lastKnownRemoteTag
            )
        }
    }

    fun recordCatalogSync() {
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_CATALOG_SYNC, now).apply()
        _config.update { it.copy(lastCatalogSyncMillis = now) }
    }

    private fun readConfig(): UpdateConfig {
        val owner = prefs.getString(KEY_REPO_OWNER, null)
            ?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_REPO_OWNER
        val repo = prefs.getString(KEY_REPO_NAME, null)
            ?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_REPO_NAME
        val isPrivate = if (prefs.contains(KEY_IS_PRIVATE)) {
            prefs.getBoolean(KEY_IS_PRIVATE, true)
        } else {
            BuildConfig.DEFAULT_REPO_PRIVATE
        }
        val storedPat = prefs.getString(KEY_PAT_TOKEN, null).orEmpty()
        val hasToken = storedPat.isNotBlank() || BuildConfig.BUNDLED_UPDATER_TOKEN.isNotBlank()
        val lastVc = if (prefs.contains(KEY_LAST_REMOTE_VC)) prefs.getInt(KEY_LAST_REMOTE_VC, 0) else null

        return UpdateConfig(
            repoOwner = owner,
            repoName = repo,
            isPrivateRepo = isPrivate,
            hasPatToken = hasToken,
            autoCheckOnStartup = prefs.getBoolean(KEY_AUTO_CHECK, true),
            autoDownloadOnWifi = prefs.getBoolean(KEY_AUTO_DOWNLOAD_WIFI, false),
            checkIntervalHours = prefs.getInt(KEY_CHECK_INTERVAL_H, 6),
            lastCheckMillis = prefs.getLong(KEY_LAST_CHECK, 0L),
            lastKnownRemoteVersionCode = lastVc,
            lastKnownRemoteTag = prefs.getString(KEY_LAST_REMOTE_TAG, null),
            lastCatalogSyncMillis = prefs.getLong(KEY_LAST_CATALOG_SYNC, 0L)
        )
    }

    private fun readReminderSettings(): ReminderSettings = ReminderSettings(
        hydrationRemindersEnabled = prefs.getBoolean(KEY_REM_HYDRATION_EN, false),
        hydrationStartHour = prefs.getInt(KEY_REM_HYDRATION_START, 9),
        hydrationEndHour = prefs.getInt(KEY_REM_HYDRATION_END, 21),
        hydrationIntervalHours = prefs.getInt(KEY_REM_HYDRATION_INT, 2),
        eveningWrapUpEnabled = prefs.getBoolean(KEY_REM_EVENING_EN, false),
        eveningWrapUpHour = prefs.getInt(KEY_REM_EVENING_HOUR, 20)
    )

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "vitalpulse_updater_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("vitalpulse_updater_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val KEY_REPO_OWNER = "repo_owner"
        private const val KEY_REPO_NAME = "repo_name"
        private const val KEY_IS_PRIVATE = "is_private"
        private const val KEY_PAT_TOKEN = "pat_token"
        private const val KEY_AUTO_CHECK = "auto_check"
        private const val KEY_AUTO_DOWNLOAD_WIFI = "auto_download_wifi"
        private const val KEY_CHECK_INTERVAL_H = "check_interval_h"
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_LAST_REMOTE_VC = "last_remote_vc"
        private const val KEY_LAST_REMOTE_TAG = "last_remote_tag"
        private const val KEY_LAST_CATALOG_SYNC = "last_catalog_sync"
        private const val KEY_REM_HYDRATION_EN = "rem_hydration_en"
        private const val KEY_REM_HYDRATION_START = "rem_hydration_start"
        private const val KEY_REM_HYDRATION_END = "rem_hydration_end"
        private const val KEY_REM_HYDRATION_INT = "rem_hydration_int"
        private const val KEY_REM_EVENING_EN = "rem_evening_en"
        private const val KEY_REM_EVENING_HOUR = "rem_evening_hour"
        private const val KEY_REM_LAST_HYDRATION_MS = "rem_last_hydration_ms"
        private const val KEY_REM_LAST_EVENING_DAY = "rem_last_evening_day"
        private const val KEY_HEALTH_EPOCH_DAY = "health_epoch_day"
        private const val KEY_HEALTH_STEPS = "health_steps"
        private const val KEY_HEALTH_ACTIVE_KCAL = "health_active_kcal"
        private const val KEY_HEALTH_LAST_SYNC_MS = "health_last_sync_ms"
        private const val KEY_HEALTH_SDK_AVAIL = "health_sdk_avail"
        private const val KEY_HEALTH_PERMS_GRANTED = "health_perms_granted"
        private const val KEY_HEALTH_DAILY_JSON = "health_daily_json"
        private const val KEY_SHOPPING_EXCLUSIONS = "shopping_exclusions"
        private const val KEY_FRIDGE_INGREDIENTS = "fridge_ingredients"
        private const val KEY_FRIDGE_PANTRY_JSON = "fridge_pantry_json"
        private const val KEY_SPORT_EQUIPMENT = "sport_equipment"
        private const val KEY_SPORT_INTENT = "sport_intent"
        private const val KEY_SPORT_FOCUS = "sport_focus"
        private const val KEY_SPORT_DAYS = "sport_days"
        private const val KEY_SPORT_DURATION = "sport_duration"
        private const val KEY_WORKOUT_LOGS_JSON = "workout_logs_json"
        private const val KEY_GEMINI_VISION_KEY = "gemini_vision_api_key"
    }
}

package com.vitalpulse.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vitalpulse.app.BuildConfig
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.local.seed.CuratedDataSeeder
import com.vitalpulse.app.data.remote.GitHubUpdaterClient
import com.vitalpulse.app.domain.model.ApkDownloadState
import com.vitalpulse.app.domain.model.ReleaseManifest
import com.vitalpulse.app.domain.model.ReminderSettings
import com.vitalpulse.app.domain.model.UpdateCheckState
import com.vitalpulse.app.domain.model.UpdateConfig
import com.vitalpulse.app.updater.SmartReminderWorker
import com.vitalpulse.app.updater.UpdateCheckWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubUpdaterRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configStore: SecureUpdaterConfigStore,
    private val client: GitHubUpdaterClient,
    private val seeder: CuratedDataSeeder
) {
    val config: StateFlow<UpdateConfig> = configStore.config
    val reminderSettings: StateFlow<ReminderSettings> = configStore.reminderSettings

    private val _checkState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val checkState: StateFlow<UpdateCheckState> = _checkState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    fun saveConfig(
        repoOwner: String,
        repoName: String,
        isPrivateRepo: Boolean,
        patToken: String?,
        autoCheckOnStartup: Boolean,
        autoDownloadOnWifi: Boolean,
        checkIntervalHours: Int
    ) {
        configStore.saveConfig(
            repoOwner = repoOwner,
            repoName = repoName,
            isPrivateRepo = isPrivateRepo,
            patToken = patToken,
            autoCheckOnStartup = autoCheckOnStartup,
            autoDownloadOnWifi = autoDownloadOnWifi,
            checkIntervalHours = checkIntervalHours
        )
        runCatching {
            val interval = checkIntervalHours.toLong().coerceIn(1L, 72L)
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val req = PeriodicWorkRequestBuilder<UpdateCheckWorker>(interval, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UpdateCheckWorker.WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }

    fun saveReminderSettings(settings: ReminderSettings) {
        configStore.saveReminderSettings(settings)
        runCatching {
            val wm = WorkManager.getInstance(context)
            if (!settings.hydrationRemindersEnabled && !settings.eveningWrapUpEnabled) {
                wm.cancelUniqueWork(SmartReminderWorker.WORK_NAME)
            } else {
                val req = PeriodicWorkRequestBuilder<SmartReminderWorker>(1, TimeUnit.HOURS).build()
                wm.enqueueUniquePeriodicWork(
                    SmartReminderWorker.WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            }
        }
    }

    fun clearPatToken() {
        configStore.clearPatToken()
    }

    suspend fun checkForUpdates(): UpdateCheckState {
        val cfg = config.value
        if (cfg.repoOwner.isBlank() || cfg.repoName.isBlank()) {
            val err = UpdateCheckState.Error("Renseignez le propriétaire et le nom du dépôt GitHub.")
            _checkState.value = err
            return err
        }
        val pat = if (cfg.isPrivateRepo) configStore.getPatToken() else ""
        if (cfg.isPrivateRepo && pat.isBlank()) {
            val err = UpdateCheckState.Error("Dépôt privé sélectionné : ajoutez un Token GitHub (Lecture seule) dans la configuration.")
            _checkState.value = err
            return err
        }

        _checkState.value = UpdateCheckState.Checking
        val result = client.fetchLatestReleaseManifest(cfg.repoOwner, cfg.repoName, pat)
        return result.fold(
            onSuccess = { manifest ->
                if (manifest == null) {
                    configStore.recordCheckResult(null, null)
                    val state = UpdateCheckState.UpToDate(System.currentTimeMillis(), null)
                    _checkState.value = state
                    state
                } else {
                    configStore.recordCheckResult(manifest.versionCode, manifest.tagName)
                    val isNewerVersionCode = manifest.versionCode > BuildConfig.VERSION_CODE
                    val isNewerSha = manifest.versionCode == BuildConfig.VERSION_CODE &&
                        manifest.commitSha.isNotBlank() &&
                        !BuildConfig.GIT_SHA.equals("local", ignoreCase = true) &&
                        !manifest.commitSha.equals(BuildConfig.GIT_SHA, ignoreCase = true)

                    val state = if (isNewerVersionCode || isNewerSha) {
                        val commits = client.fetchRecentCommits(
                            owner = cfg.repoOwner,
                            repo = cfg.repoName,
                            baseSha = BuildConfig.GIT_SHA,
                            headRef = manifest.tagName,
                            patToken = pat
                        )
                        val enriched = manifest.copy(recentCommits = commits)
                        val cachedApk = cachedReadyApkFile(enriched)
                        if (cachedApk != null) {
                            _downloadState.value = ApkDownloadState.ReadyToInstall(cachedApk.absolutePath, enriched)
                        }
                        UpdateCheckState.UpdateAvailable(enriched)
                    } else {
                        UpdateCheckState.UpToDate(System.currentTimeMillis(), manifest.tagName)
                    }
                    _checkState.value = state
                    state
                }
            },
            onFailure = { throwable ->
                val err = UpdateCheckState.Error(throwable.message ?: "Erreur réseau lors de la vérification")
                _checkState.value = err
                err
            }
        )
    }

    suspend fun preDownloadOnWifiIfReady(manifest: ReleaseManifest): Boolean {
        val cfg = config.value
        if (!cfg.autoDownloadOnWifi || !isOnUnmeteredWifi()) return false
        if (cachedReadyApkFile(manifest) != null) return true

        val pat = if (cfg.isPrivateRepo) configStore.getPatToken() else ""
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "VitalPulse-update.apk")
        if (apkFile.exists()) apkFile.delete()

        val dl = client.downloadApkAsset(
            manifest = manifest,
            owner = cfg.repoOwner,
            repo = cfg.repoName,
            patToken = pat,
            destFile = apkFile,
            onProgress = { _, _ -> }
        )
        return dl.fold(
            onSuccess = { file ->
                _downloadState.value = ApkDownloadState.ReadyToInstall(file.absolutePath, manifest)
                true
            },
            onFailure = { false }
        )
    }

    private fun cachedReadyApkFile(manifest: ReleaseManifest): File? {
        val file = File(File(context.cacheDir, "updates"), "VitalPulse-update.apk")
        if (!file.exists() || file.length() == 0L) return null
        if (manifest.apkSha256.isBlank()) return null
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
        return if (actualSha.equals(manifest.apkSha256, ignoreCase = true)) file else null
    }

    private fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    fun downloadUpdate(manifest: ReleaseManifest): Flow<ApkDownloadState> = flow {
        val cfg = config.value
        val pat = if (cfg.isPrivateRepo) configStore.getPatToken() else ""
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "VitalPulse-update.apk")
        if (apkFile.exists()) apkFile.delete()

        val initial = ApkDownloadState.Downloading(0L, manifest.apkSizeBytes)
        _downloadState.value = initial
        emit(initial)

        var lastEmitMs = 0L
        val res = client.downloadApkAsset(
            manifest = manifest,
            owner = cfg.repoOwner,
            repo = cfg.repoName,
            patToken = pat,
            destFile = apkFile,
            onProgress = { read, total ->
                val now = System.currentTimeMillis()
                if (now - lastEmitMs > 120L || (total > 0 && read >= total)) {
                    lastEmitMs = now
                    val progressState = ApkDownloadState.Downloading(read, total)
                    _downloadState.value = progressState
                }
            }
        )

        res.fold(
            onSuccess = { downloadedFile ->
                val ready = ApkDownloadState.ReadyToInstall(downloadedFile.absolutePath, manifest)
                _downloadState.value = ready
                emit(ready)
            },
            onFailure = { err ->
                val failed = ApkDownloadState.Failed(err.message ?: "Échec du téléchargement APK")
                _downloadState.value = failed
                emit(failed)
            }
        )
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildInstallSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun launchApkInstaller(apkFilePath: String): Boolean {
        val file = File(apkFilePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }

    suspend fun syncCatalogFromGitHub(): Result<Int> {
        val cfg = config.value
        if (cfg.repoOwner.isBlank() || cfg.repoName.isBlank()) {
            return Result.failure(IllegalStateException("Dépôt GitHub non configuré"))
        }
        val pat = if (cfg.isPrivateRepo) configStore.getPatToken() else ""
        return client.fetchCatalogJson(cfg.repoOwner, cfg.repoName, pat).mapCatching { rawJson ->
            val count = seeder.upsertRemoteFoodCatalog(rawJson)
            configStore.recordCatalogSync()
            count
        }
    }
}

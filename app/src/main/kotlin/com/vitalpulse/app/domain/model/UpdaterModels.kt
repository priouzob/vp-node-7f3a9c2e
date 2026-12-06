package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class UpdateConfig(
    val repoOwner: String = "",
    val repoName: String = "",
    val isPrivateRepo: Boolean = true,
    val hasPatToken: Boolean = false,
    val autoCheckOnStartup: Boolean = true,
    val autoDownloadOnWifi: Boolean = false,
    val checkIntervalHours: Int = 6,
    val lastCheckMillis: Long = 0L,
    val lastKnownRemoteVersionCode: Int? = null,
    val lastKnownRemoteTag: String? = null,
    val lastCatalogSyncMillis: Long = 0L
)

@Serializable
data class ReleaseCommitEntry(
    val sha: String,
    val message: String,
    val author: String = ""
)

@Serializable
data class ReleaseManifest(
    val versionCode: Int,
    val versionName: String,
    val tagName: String = "",
    val commitSha: String = "",
    val commitMessage: String = "",
    val publishedAt: String = "",
    val apkAssetName: String = "VitalPulse-release.apk",
    val apkAssetId: Long? = null,
    val apkDownloadUrl: String = "",
    val apkSizeBytes: Long = 0L,
    val apkSha256: String = "",
    val recentCommits: List<ReleaseCommitEntry> = emptyList()
)

@Serializable
data class ReminderSettings(
    val hydrationRemindersEnabled: Boolean = false,
    val hydrationStartHour: Int = 9,
    val hydrationEndHour: Int = 21,
    val hydrationIntervalHours: Int = 2,
    val eveningWrapUpEnabled: Boolean = false,
    val eveningWrapUpHour: Int = 20
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val checkedAtMillis: Long, val remoteTag: String? = null) : UpdateCheckState
    data class UpdateAvailable(val manifest: ReleaseManifest) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(val bytesRead: Long, val totalBytes: Long) : ApkDownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class ReadyToInstall(val apkFilePath: String, val manifest: ReleaseManifest) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

package com.vitalpulse.app.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vitalpulse.app.MainActivity
import com.vitalpulse.app.R
import com.vitalpulse.app.data.repository.GitHubUpdaterRepository
import com.vitalpulse.app.domain.model.UpdateCheckState
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class UpdateCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val updaterRepository: GitHubUpdaterRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val state = updaterRepository.checkForUpdates()
        updaterRepository.syncCatalogFromGitHub()

        if (state is UpdateCheckState.UpdateAvailable) {
            val preDownloaded = updaterRepository.preDownloadOnWifiIfReady(state.manifest)
            postUpdateNotification(
                versionName = state.manifest.versionName,
                commitMessage = state.manifest.commitMessage,
                preDownloadedReady = preDownloaded
            )
        }
        return Result.success()
    }

    private fun postUpdateNotification(
        versionName: String,
        commitMessage: String,
        preDownloadedReady: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Mises à jour VitalPulse",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications lors de la publication d'un push GitHub"
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)

        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "profil")
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val details = when {
            preDownloadedReady -> "APK v$versionName téléchargé en Wi-Fi et prêt à installer (${commitMessage.ifBlank { "push GitHub" }})."
            commitMessage.isNotBlank() -> "Version $versionName prête : $commitMessage"
            else -> "Nouvelle version $versionName prête à installer"
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(
                if (preDownloadedReady) "Mise à jour prête à installer"
                else "Mise à jour GitHub disponible"
            )
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIF_ID, notification)
    }

    companion object {
        const val WORK_NAME = "vitalpulse_github_update_check"
        private const val CHANNEL_ID = "vitalpulse_updates"
        private const val NOTIF_ID = 4001
    }
}

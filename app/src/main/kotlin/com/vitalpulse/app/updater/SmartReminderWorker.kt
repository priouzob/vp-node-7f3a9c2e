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
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.calculator.NumberFormatters
import com.vitalpulse.app.domain.calculator.ReminderDecisionEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.LocalTime

@HiltWorker
class SmartReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: VitalPulseRepository,
    private val configStore: SecureUpdaterConfigStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = configStore.reminderSettings.value
        if (!settings.hydrationRemindersEnabled && !settings.eveningWrapUpEnabled) {
            return Result.success()
        }

        val today = LocalDate.now()
        val nowTime = LocalTime.now()
        val nowMillis = System.currentTimeMillis()
        val snapshot = repository.getReminderCheckSnapshot(today)

        val hydrationDecision = ReminderDecisionEngine.evaluateHydrationPace(
            settings = settings,
            currentHour = nowTime.hour,
            currentMinute = nowTime.minute,
            waterLoggedTodayMl = snapshot.waterLoggedTodayMl,
            dailyTargetWaterMl = snapshot.targetWaterMl,
            lastNotifiedMillis = configStore.getLastHydrationNotifMillis(),
            nowMillis = nowMillis
        )
        if (hydrationDecision.shouldNotify) {
            val drunk = NumberFormatters.formatMlOrCl(snapshot.waterLoggedTodayMl)
            val target = NumberFormatters.formatMlOrCl(snapshot.targetWaterMl)
            val deficit = NumberFormatters.formatMlOrCl(hydrationDecision.deficitMl)
            val posted = postNotification(
                channelId = CHANNEL_HYDRATION,
                channelName = "Rappels d'hydratation",
                notifId = NOTIF_ID_HYDRATION,
                title = "Pensez à boire un verre d'eau",
                body = "Hydratation : $drunk / $target ($deficit de retard sur votre rythme du jour).",
                openTab = "aujourdhui"
            )
            if (posted) {
                configStore.recordHydrationNotifMillis(nowMillis)
            }
        }

        val shouldEvening = ReminderDecisionEngine.shouldNotifyEveningWrapUp(
            settings = settings,
            currentHour = nowTime.hour,
            pendingActiveTasks = snapshot.pendingActiveTasksCount,
            uncheckedDailyStreaks = snapshot.uncheckedDailyStreaksCount,
            todayEpochDay = today.toEpochDay(),
            lastEveningNotifiedEpochDay = configStore.getLastEveningNotifEpochDay()
        )
        if (shouldEvening) {
            val summaryParts = buildList {
                if (snapshot.pendingActiveTasksCount > 0) {
                    add("${snapshot.pendingActiveTasksCount} tâche(s) restante(s)")
                }
                if (snapshot.uncheckedDailyStreaksCount > 0) {
                    add("${snapshot.uncheckedDailyStreaksCount} série(s) quotidienne(s) à valider")
                }
            }
            val posted = postNotification(
                channelId = CHANNEL_EVENING,
                channelName = "Bilan du soir & séries",
                notifId = NOTIF_ID_EVENING,
                title = "Bilan du soir VitalPulse",
                body = "Avant ce soir : ${summaryParts.joinToString(" · ")}.",
                openTab = if (snapshot.pendingActiveTasksCount > 0) "aujourdhui" else "objectifs"
            )
            if (posted) {
                configStore.recordEveningNotifEpochDay(today.toEpochDay())
            }
        }

        return Result.success()
    }

    private fun postNotification(
        channelId: String,
        channelName: String,
        notifId: Int,
        title: String,
        body: String,
        openTab: String
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
        applicationContext.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", openTab)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(notifId, notification)
        return true
    }

    companion object {
        const val WORK_NAME = "vitalpulse_smart_reminders"
        private const val CHANNEL_HYDRATION = "vitalpulse_hydration"
        private const val CHANNEL_EVENING = "vitalpulse_evening"
        private const val NOTIF_ID_HYDRATION = 4101
        private const val NOTIF_ID_EVENING = 4102
    }
}

package com.vitalpulse.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.vitalpulse.app.data.local.SecureUpdaterConfigStore
import com.vitalpulse.app.updater.SmartReminderWorker
import com.vitalpulse.app.updater.UpdateCheckWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class VitalPulseApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var updaterConfigStore: SecureUpdaterConfigStore

    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        appInitScope.launch {
            schedulePeriodicUpdateChecks()
            scheduleSmartReminders()
        }
    }

    fun schedulePeriodicUpdateChecks() {
        val intervalHours = updaterConfigStore.config.value.checkIntervalHours.toLong().coerceIn(1L, 72L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            UpdateCheckWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun scheduleSmartReminders() {
        val rem = updaterConfigStore.reminderSettings.value
        val wm = WorkManager.getInstance(this)
        if (!rem.hydrationRemindersEnabled && !rem.eveningWrapUpEnabled) {
            wm.cancelUniqueWork(SmartReminderWorker.WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<SmartReminderWorker>(1, TimeUnit.HOURS)
            .build()

        wm.enqueueUniquePeriodicWork(
            SmartReminderWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

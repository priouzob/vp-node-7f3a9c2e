package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.ReminderSettings
import kotlin.math.roundToInt

data class HydrationReminderDecision(
    val shouldNotify: Boolean,
    val expectedWaterMlByNow: Int,
    val deficitMl: Int
)

object ReminderDecisionEngine {

    fun evaluateHydrationPace(
        settings: ReminderSettings,
        currentHour: Int,
        currentMinute: Int,
        waterLoggedTodayMl: Int,
        dailyTargetWaterMl: Int,
        lastNotifiedMillis: Long,
        nowMillis: Long
    ): HydrationReminderDecision {
        if (!settings.hydrationRemindersEnabled || dailyTargetWaterMl <= 0) {
            return HydrationReminderDecision(shouldNotify = false, expectedWaterMlByNow = 0, deficitMl = 0)
        }
        val start = settings.hydrationStartHour.coerceIn(5, 20)
        val end = settings.hydrationEndHour.coerceIn(start + 1, 23)
        if (currentHour < start || currentHour > end) {
            return HydrationReminderDecision(shouldNotify = false, expectedWaterMlByNow = 0, deficitMl = 0)
        }

        val intervalMillis = settings.hydrationIntervalHours.coerceIn(1, 8) * 3_600_000L
        if (lastNotifiedMillis > 0L && (nowMillis - lastNotifiedMillis) < (intervalMillis - 120_000L)) {
            return HydrationReminderDecision(shouldNotify = false, expectedWaterMlByNow = 0, deficitMl = 0)
        }

        val totalSpanMinutes = ((end - start) * 60).coerceAtLeast(60)
        val elapsedMinutes = (((currentHour - start) * 60) + currentMinute).coerceIn(0, totalSpanMinutes)
        val paceFraction = (elapsedMinutes.toDouble() / totalSpanMinutes.toDouble()).coerceIn(0.1, 1.0)
        val expectedByNow = (dailyTargetWaterMl * paceFraction).roundToInt()
        val deficit = (expectedByNow - waterLoggedTodayMl).coerceAtLeast(0)

        return HydrationReminderDecision(
            shouldNotify = waterLoggedTodayMl < dailyTargetWaterMl && deficit >= 250,
            expectedWaterMlByNow = expectedByNow,
            deficitMl = deficit
        )
    }

    fun shouldNotifyEveningWrapUp(
        settings: ReminderSettings,
        currentHour: Int,
        pendingActiveTasks: Int,
        uncheckedDailyStreaks: Int,
        todayEpochDay: Long,
        lastEveningNotifiedEpochDay: Long
    ): Boolean {
        if (!settings.eveningWrapUpEnabled) return false
        if (currentHour < settings.eveningWrapUpHour.coerceIn(16, 23)) return false
        if (lastEveningNotifiedEpochDay == todayEpochDay) return false
        return pendingActiveTasks > 0 || uncheckedDailyStreaks > 0
    }
}

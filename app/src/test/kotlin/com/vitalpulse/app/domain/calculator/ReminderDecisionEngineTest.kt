package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.ReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDecisionEngineTest {

    @Test
    fun `hydration reminder triggers when behind expected daytime pace`() {
        val settings = ReminderSettings(
            hydrationRemindersEnabled = true,
            hydrationStartHour = 9,
            hydrationEndHour = 21,
            hydrationIntervalHours = 2
        )
        // At 15:00 (halfway through 9..21), pace target = 1250 ml of 2500 ml
        val decision = ReminderDecisionEngine.evaluateHydrationPace(
            settings = settings,
            currentHour = 15,
            currentMinute = 0,
            waterLoggedTodayMl = 500,
            dailyTargetWaterMl = 2500,
            lastNotifiedMillis = 0L,
            nowMillis = 10_000_000L
        )
        assertTrue(decision.shouldNotify)
        assertEquals(1250, decision.expectedWaterMlByNow)
        assertEquals(750, decision.deficitMl)
    }

    @Test
    fun `hydration reminder stays silent outside active window or within cooldown`() {
        val settings = ReminderSettings(
            hydrationRemindersEnabled = true,
            hydrationStartHour = 9,
            hydrationEndHour = 21,
            hydrationIntervalHours = 2
        )
        val nightDecision = ReminderDecisionEngine.evaluateHydrationPace(
            settings = settings,
            currentHour = 23,
            currentMinute = 10,
            waterLoggedTodayMl = 0,
            dailyTargetWaterMl = 2000,
            lastNotifiedMillis = 0L,
            nowMillis = 10_000_000L
        )
        assertFalse(nightDecision.shouldNotify)

        val recentDecision = ReminderDecisionEngine.evaluateHydrationPace(
            settings = settings,
            currentHour = 15,
            currentMinute = 0,
            waterLoggedTodayMl = 400,
            dailyTargetWaterMl = 2500,
            lastNotifiedMillis = 9_500_000L, // only 500s ago
            nowMillis = 10_000_000L
        )
        assertFalse(recentDecision.shouldNotify)
    }

    @Test
    fun `evening wrap up fires once per day when tasks or streaks remain pending`() {
        val settings = ReminderSettings(eveningWrapUpEnabled = true, eveningWrapUpHour = 20)
        assertTrue(
            ReminderDecisionEngine.shouldNotifyEveningWrapUp(
                settings = settings,
                currentHour = 20,
                pendingActiveTasks = 2,
                uncheckedDailyStreaks = 0,
                todayEpochDay = 20000L,
                lastEveningNotifiedEpochDay = 19999L
            )
        )
        assertFalse(
            ReminderDecisionEngine.shouldNotifyEveningWrapUp(
                settings = settings,
                currentHour = 21,
                pendingActiveTasks = 2,
                uncheckedDailyStreaks = 1,
                todayEpochDay = 20000L,
                lastEveningNotifiedEpochDay = 20000L
            )
        )
    }
}

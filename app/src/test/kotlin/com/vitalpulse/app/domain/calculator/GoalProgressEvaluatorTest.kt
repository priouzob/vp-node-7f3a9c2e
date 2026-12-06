package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.GoalCategory
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalLinkedMetric
import com.vitalpulse.app.domain.model.GoalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalProgressEvaluatorTest {

    @Test
    fun `daily water streak increments on consecutive days`() {
        val day1 = 20000L
        val goal = GoalItem(
            id = 1L,
            title = "Boire 2 L d'eau tous les jours",
            category = GoalCategory.HYDRATATION,
            goalType = GoalType.DAILY_STREAK,
            targetValue = 2000.0,
            unit = "ml",
            linkedMetric = GoalLinkedMetric.WATER_ML
        )

        val afterDay1 = GoalProgressEvaluator.evaluateDailyCheckIn(
            goal = goal,
            todayEpochDay = day1,
            waterMlToday = 2250,
            proteinGToday = 0.0,
            targetProteinG = 120.0,
            kcalToday = 0.0,
            targetKcal = 2400,
            completedTasksToday = 0,
            totalTasksToday = 0,
            nowMillis = 1000L
        )
        assertEquals(1, afterDay1.currentStreak)
        assertEquals(1, afterDay1.bestStreak)

        val afterDay2 = GoalProgressEvaluator.evaluateDailyCheckIn(
            goal = afterDay1,
            todayEpochDay = day1 + 1L,
            waterMlToday = 2000,
            proteinGToday = 0.0,
            targetProteinG = 120.0,
            kcalToday = 0.0,
            targetKcal = 2400,
            completedTasksToday = 0,
            totalTasksToday = 0,
            nowMillis = 2000L
        )
        assertEquals(2, afterDay2.currentStreak)
        assertEquals(2, afterDay2.bestStreak)
    }

    @Test
    fun `manual streak toggle increments and reverts cleanly`() {
        val goal = GoalItem(
            id = 2L,
            title = "Pas d'écran avant dormir",
            goalType = GoalType.DAILY_STREAK,
            linkedMetric = GoalLinkedMetric.NONE
        )
        val checked = GoalProgressEvaluator.toggleManualStreakForDay(goal, 20050L, 1000L)
        assertEquals(1, checked.currentStreak)
        assertEquals(20050L, checked.lastCheckedEpochDay)

        val unchecked = GoalProgressEvaluator.toggleManualStreakForDay(checked, 20050L, 2000L)
        assertEquals(0, unchecked.currentStreak)
        assertNull(unchecked.lastCheckedEpochDay)
    }

    @Test
    fun `number formatter avoids scientific notation and trailing dot zero`() {
        assertEquals("0.0003", NumberFormatters.formatClean(0.0003125, 4))
        assertEquals("14", NumberFormatters.formatClean(14.0, 1))
        assertEquals("30 cl", NumberFormatters.formatMlOrCl(300))
        assertEquals("2 L", NumberFormatters.formatMlOrCl(2000))
        assertEquals("25 %", NumberFormatters.formatPercent(24.7))
    }
}

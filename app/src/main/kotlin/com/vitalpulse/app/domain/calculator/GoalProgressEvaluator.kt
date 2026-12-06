package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalLinkedMetric
import com.vitalpulse.app.domain.model.GoalType

object GoalProgressEvaluator {

    /**
     * Evaluates a daily-streak or linked goal against today's metrics and returns an updated
     * copy if any streak or completion state changed.
     */
    fun evaluateDailyCheckIn(
        goal: GoalItem,
        todayEpochDay: Long,
        waterMlToday: Int,
        proteinGToday: Double,
        targetProteinG: Double,
        kcalToday: Double,
        targetKcal: Int,
        completedTasksToday: Int,
        totalTasksToday: Int,
        nowMillis: Long
    ): GoalItem {
        if (goal.goalType != GoalType.DAILY_STREAK && goal.linkedMetric == GoalLinkedMetric.NONE) {
            return goal
        }

        val metricMetToday: Boolean = when (goal.linkedMetric) {
            GoalLinkedMetric.WATER_ML -> waterMlToday.toDouble() >= goal.targetValue
            GoalLinkedMetric.PROTEIN_G -> proteinGToday >= (if (goal.targetValue > 10) goal.targetValue else targetProteinG)
            GoalLinkedMetric.CALORIES_KCAL -> kcalToday > 0 && kcalToday <= targetKcal * 1.1 && kcalToday >= targetKcal * 0.8
            GoalLinkedMetric.TASKS_ALL -> totalTasksToday > 0 && completedTasksToday >= totalTasksToday
            GoalLinkedMetric.NONE -> return goal
        }

        val currentVal = when (goal.linkedMetric) {
            GoalLinkedMetric.WATER_ML -> waterMlToday.toDouble()
            GoalLinkedMetric.PROTEIN_G -> proteinGToday
            GoalLinkedMetric.CALORIES_KCAL -> kcalToday
            GoalLinkedMetric.TASKS_ALL -> completedTasksToday.toDouble()
            GoalLinkedMetric.NONE -> goal.currentValue
        }

        return applyStreakStatus(
            goal = goal.copy(currentValue = currentVal),
            epochDay = todayEpochDay,
            met = metricMetToday,
            nowMillis = nowMillis
        )
    }

    fun toggleManualStreakForDay(
        goal: GoalItem,
        epochDay: Long,
        nowMillis: Long
    ): GoalItem {
        val alreadyCheckedToday = goal.lastCheckedEpochDay == epochDay
        return if (alreadyCheckedToday) {
            val decremented = (goal.currentStreak - 1).coerceAtLeast(0)
            goal.copy(
                currentStreak = decremented,
                lastCheckedEpochDay = if (decremented > 0) epochDay - 1 else null,
                isCompleted = false,
                completedAtMillis = null
            )
        } else {
            applyStreakStatus(goal, epochDay, met = true, nowMillis = nowMillis)
        }
    }

    private fun applyStreakStatus(
        goal: GoalItem,
        epochDay: Long,
        met: Boolean,
        nowMillis: Long
    ): GoalItem {
        if (!met) return goal
        if (goal.lastCheckedEpochDay == epochDay) return goal

        val consecutive = goal.lastCheckedEpochDay == epochDay - 1L
        val newStreak = if (consecutive) goal.currentStreak + 1 else 1
        val newBest = maxOf(goal.bestStreak, newStreak)

        return goal.copy(
            currentStreak = newStreak,
            bestStreak = newBest,
            lastCheckedEpochDay = epochDay,
            completedAtMillis = goal.completedAtMillis ?: if (goal.goalType == GoalType.MILESTONE) nowMillis else null
        )
    }
}

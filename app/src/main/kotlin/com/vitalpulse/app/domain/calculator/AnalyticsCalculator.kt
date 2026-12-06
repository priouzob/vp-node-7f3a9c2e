package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTargets
import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.FoodLogEntry
import com.vitalpulse.app.domain.model.WeightEntry
import java.time.LocalDate
import kotlin.math.roundToInt

data class HeatmapDayCell(
    val dateEpochDay: Long,
    val level: Int, // 0=empty, 1=partial, 2=rest, 3=good/full
    val isRestDay: Boolean,
    val completedTasks: Int,
    val totalTasks: Int
)

data class DailyAnalyticsPoint(
    val dateEpochDay: Long,
    val kcal: Int,
    val proteinG: Double,
    val waterMl: Int,
    val completedTasks: Int,
    val totalTasks: Int
)

data class PeriodAnalyticsSummary(
    val periodDays: Int,
    val dailyPoints: List<DailyAnalyticsPoint>,
    val weightEntries: List<WeightEntry>,
    val latestWeightKg: Double,
    val weightDeltaKg: Double?,
    val avgKcal: Int,
    val avgProteinG: Double,
    val avgWaterMl: Int,
    val waterGoalHitRatePct: Int,
    val taskCompletionRatePct: Int,
    val heatmapCells: List<HeatmapDayCell> = emptyList()
)

object AnalyticsCalculator {

    fun computePeriodSummary(
        endDate: LocalDate,
        periodDays: Int,
        currentProfileWeightKg: Double,
        targets: DailyTargets,
        logs: List<FoodLogEntry>,
        tasks: List<DailyTaskInstance>,
        weightEntries: List<WeightEntry>,
        dayOverrides: List<DayOverride> = emptyList()
    ): PeriodAnalyticsSummary {
        val safeDays = periodDays.coerceIn(7, 90)
        val startDate = endDate.minusDays((safeDays - 1).toLong())
        val startEpoch = startDate.toEpochDay()
        val endEpoch = endDate.toEpochDay()

        val consumedLogs = logs.filter { !it.isPlanned }
        val logsByDay = consumedLogs.groupBy { it.dateEpochDay }
        val tasksByDay = tasks.groupBy { it.dateEpochDay }
        val overridesByDay = dayOverrides.associateBy { it.dateEpochDay }

        val points = (0 until safeDays).map { offset ->
            val dayEpoch = startDate.plusDays(offset.toLong()).toEpochDay()
            val dayLogs = logsByDay[dayEpoch].orEmpty()
            val dayTasks = tasksByDay[dayEpoch].orEmpty().filter { !it.isSkippedForRest }
            DailyAnalyticsPoint(
                dateEpochDay = dayEpoch,
                kcal = dayLogs.sumOf { it.nutrition.kcal }.roundToInt(),
                proteinG = dayLogs.sumOf { it.nutrition.proteinG },
                waterMl = dayLogs.sumOf { it.nutrition.waterMl },
                completedTasks = dayTasks.count { it.isCompleted },
                totalTasks = dayTasks.size
            )
        }

        val loggedNutritionDays = points.filter { it.kcal > 0 || it.waterMl > 0 }
        val avgKcal = if (loggedNutritionDays.isNotEmpty()) {
            (loggedNutritionDays.sumOf { it.kcal }.toDouble() / loggedNutritionDays.size).roundToInt()
        } else 0
        val avgProtein = if (loggedNutritionDays.isNotEmpty()) {
            loggedNutritionDays.sumOf { it.proteinG } / loggedNutritionDays.size
        } else 0.0
        val avgWater = if (loggedNutritionDays.isNotEmpty()) {
            (loggedNutritionDays.sumOf { it.waterMl }.toDouble() / loggedNutritionDays.size).roundToInt()
        } else 0

        val waterHitDays = loggedNutritionDays.count { targets.waterMl > 0 && it.waterMl >= targets.waterMl }
        val waterHitPct = if (loggedNutritionDays.isNotEmpty()) {
            ((waterHitDays.toDouble() / loggedNutritionDays.size) * 100.0).roundToInt()
        } else 0

        val totalTasks = points.sumOf { it.totalTasks }
        val completedTasks = points.sumOf { it.completedTasks }
        val taskRatePct = if (totalTasks > 0) {
            ((completedTasks.toDouble() / totalTasks) * 100.0).roundToInt()
        } else 0

        val sortedWeights = weightEntries
            .filter { it.dateEpochDay in startEpoch..endEpoch }
            .sortedWith(compareBy<WeightEntry> { it.dateEpochDay }.thenBy { it.recordedAtMillis })
        val latestWeight = sortedWeights.lastOrNull()?.weightKg ?: currentProfileWeightKg
        val weightDelta = if (sortedWeights.size >= 2) {
            Math.round((sortedWeights.last().weightKg - sortedWeights.first().weightKg) * 10.0) / 10.0
        } else null

        val heatmapStart = endDate.minusDays(111) // 16 weeks = 112 cells
        val heatmap = (0 until 112).map { offset ->
            val dEpoch = heatmapStart.plusDays(offset.toLong()).toEpochDay()
            val dTasks = tasksByDay[dEpoch].orEmpty().filter { !it.isSkippedForRest }
            val dLogs = logsByDay[dEpoch].orEmpty()
            val isRest = overridesByDay[dEpoch]?.isRestDay == true
            val done = dTasks.count { it.isCompleted }
            val total = dTasks.size
            val hasNutrition = dLogs.isNotEmpty()
            val level = when {
                isRest -> 2
                total > 0 && done == total -> 3
                done > 0 || hasNutrition -> 1
                else -> 0
            }
            HeatmapDayCell(
                dateEpochDay = dEpoch,
                level = level,
                isRestDay = isRest,
                completedTasks = done,
                totalTasks = total
            )
        }

        return PeriodAnalyticsSummary(
            periodDays = safeDays,
            dailyPoints = points,
            weightEntries = sortedWeights,
            latestWeightKg = latestWeight,
            weightDeltaKg = weightDelta,
            avgKcal = avgKcal,
            avgProteinG = avgProtein,
            avgWaterMl = avgWater,
            waterGoalHitRatePct = waterHitPct,
            taskCompletionRatePct = taskRatePct,
            heatmapCells = heatmap
        )
    }
}

package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SchedulePlannerEngineTest {

    @Test
    fun `wednesday rest day marks sport tasks as skipped while keeping hydration`() {
        val wednesday = LocalDate.of(2026, 12, 9) // Wednesday
        val waterTpl = TaskTemplate(
            id = 1L,
            title = "Boire 2 L d'eau",
            category = TaskCategory.HYDRATATION,
            taskType = TaskType.HYDRATION,
            targetValue = 2000.0,
            unit = "ml",
            daysOfWeekMask = WeekMask.ALL_DAYS,
            skipOnRestDays = false
        )
        val pushupsTpl = TaskTemplate(
            id = 2L,
            title = "Faire 20 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            targetValue = 20.0,
            unit = "pompes",
            daysOfWeekMask = WeekMask.ALL_DAYS,
            skipOnRestDays = true
        )

        val generated = SchedulePlannerEngine.computeNewInstancesForDate(
            date = wednesday,
            templates = listOf(waterTpl, pushupsTpl),
            existingForDate = emptyList(),
            dayOverride = DayOverride(wednesday.toEpochDay(), isRestDay = true)
        )

        assertEquals(2, generated.size)
        val water = generated.first { it.templateId == 1L }
        val pushups = generated.first { it.templateId == 2L }
        assertFalse(water.isSkippedForRest)
        assertTrue(pushups.isSkippedForRest)
    }

    @Test
    fun `duplicateTaskToDates adapts 20 pushups to 30 pushups and applies progressive delta`() {
        val monday = LocalDate.of(2026, 12, 7)
        val wednesday = LocalDate.of(2026, 12, 9)
        val thursday = LocalDate.of(2026, 12, 10)
        val saturday = LocalDate.of(2026, 12, 12)

        val source = DailyTaskInstance(
            id = 10L,
            dateEpochDay = monday.toEpochDay(),
            title = "Faire 20 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            currentValue = 20.0,
            targetValue = 20.0,
            unit = "pompes",
            skipOnRestDays = true,
            isCompleted = true
        )

        val duplicated = SchedulePlannerEngine.duplicateTaskToDates(
            source = source,
            targetDates = listOf(wednesday, thursday, saturday),
            newTitle = "Faire 30 pompes",
            newTargetValue = 30.0,
            progressiveStepDeltaPerDay = 5.0,
            skipRestDayOverrides = mapOf(
                wednesday.toEpochDay() to DayOverride(wednesday.toEpochDay(), isRestDay = true)
            )
        )

        // Wednesday skipped because rest day + skipOnRestDays = true
        assertEquals(2, duplicated.size)
        assertEquals(thursday.toEpochDay(), duplicated[0].dateEpochDay)
        assertEquals(35.0, duplicated[0].targetValue, 0.01) // index=1 after wednesday index=0
        assertEquals(0.0, duplicated[0].currentValue, 0.01)
        assertFalse(duplicated[0].isCompleted)
        assertEquals("Faire 30 pompes", duplicated[0].title)
        assertEquals(40.0, duplicated[1].targetValue, 0.01)
    }

    @Test
    fun `duplicateDayToDates excludes sport on rest days and scales active days`() {
        val monday = LocalDate.of(2026, 12, 7)
        val tuesday = LocalDate.of(2026, 12, 8)
        val wednesday = LocalDate.of(2026, 12, 9)

        val water = DailyTaskInstance(
            id = 1L,
            dateEpochDay = monday.toEpochDay(),
            title = "Boire 2 L d'eau",
            category = TaskCategory.HYDRATATION,
            taskType = TaskType.HYDRATION,
            targetValue = 2000.0,
            unit = "ml",
            skipOnRestDays = false
        )
        val pushups = DailyTaskInstance(
            id = 2L,
            dateEpochDay = monday.toEpochDay(),
            title = "Faire 20 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            targetValue = 20.0,
            unit = "pompes",
            skipOnRestDays = true
        )

        val res = SchedulePlannerEngine.duplicateDayToDates(
            sourceTasks = listOf(water, pushups),
            targetDates = listOf(tuesday, wednesday),
            dayOverrides = mapOf(
                wednesday.toEpochDay() to DayOverride(wednesday.toEpochDay(), isRestDay = true)
            ),
            includeSportTasks = true,
            sportMultiplier = 1.5
        )

        // Tuesday gets both (pushups scaled 20 * 1.5 = 30), Wednesday (rest) gets only water
        assertEquals(3, res.size)
        val tuesdayPushups = res.first { it.dateEpochDay == tuesday.toEpochDay() && it.category == TaskCategory.SPORT }
        assertEquals(30.0, tuesdayPushups.targetValue, 0.01)
        val wednesdayTasks = res.filter { it.dateEpochDay == wednesday.toEpochDay() }
        assertEquals(1, wednesdayTasks.size)
        assertEquals(TaskCategory.HYDRATATION, wednesdayTasks[0].category)
    }

    @Test
    fun `detectProgressionSuggestion proposes increment after 3 completed sport sessions`() {
        val today = LocalDate.of(2026, 12, 10)
        val history = (1L..3L).map { offset ->
            DailyTaskInstance(
                id = offset,
                dateEpochDay = today.minusDays(offset).toEpochDay(),
                templateId = 99L,
                title = "Faire 20 pompes",
                category = TaskCategory.SPORT,
                taskType = TaskType.INCREMENTAL,
                currentValue = 20.0,
                targetValue = 20.0,
                unit = "pompes",
                stepValue = 5.0,
                isCompleted = true
            )
        }
        val todayTask = DailyTaskInstance(
            id = 10L,
            dateEpochDay = today.toEpochDay(),
            templateId = 99L,
            title = "Faire 20 pompes",
            category = TaskCategory.SPORT,
            taskType = TaskType.INCREMENTAL,
            currentValue = 0.0,
            targetValue = 20.0,
            unit = "pompes",
            stepValue = 5.0,
            isCompleted = false
        )

        val sug = SchedulePlannerEngine.detectProgressionSuggestion(todayTask, history)
        assertTrue(sug != null)
        assertEquals(25.0, sug?.suggestedTargetValue ?: 0.0, 0.01)
        assertEquals(3, sug?.consecutiveSuccessCount)
    }

    @Test
    fun `deduplicate tasks removes duplicate seeded or imported routines while keeping highest progress`() {
        val day = LocalDate.of(2026, 12, 6).toEpochDay()
        val waterLow = DailyTaskInstance(
            id = 1L,
            dateEpochDay = day,
            templateId = 1L,
            title = "Boire 2 L d'eau",
            notes = "Hydratation répartie sur la journée",
            category = TaskCategory.HYDRATATION,
            taskType = TaskType.HYDRATION,
            currentValue = 250.0,
            targetValue = 2000.0,
            unit = "ml",
            scheduledTime = "08:00"
        )
        val waterHigh = waterLow.copy(
            id = 5L,
            templateId = 9L, // Simulate duplicate from imported templateId
            currentValue = 784.0
        )
        val milkDone = DailyTaskInstance(
            id = 2L,
            dateEpochDay = day,
            templateId = 2L,
            title = "Boire 30 cl de lait",
            notes = "Apport calcium",
            category = TaskCategory.ALIMENTATION,
            taskType = TaskType.NUTRITION,
            currentValue = 300.0,
            targetValue = 300.0,
            unit = "ml",
            scheduledTime = "08:30",
            isCompleted = true
        )
        val milkDup = milkDone.copy(id = 6L, currentValue = 0.0, isCompleted = false)

        val toRemove = SchedulePlannerEngine.findDuplicateTaskIdsToRemove(
            listOf(waterLow, waterHigh, milkDone, milkDup)
        )
        assertEquals(setOf(1L, 6L), toRemove.toSet())
    }

    @Test
    fun `computeNewInstancesForDate skips templates whose signature already exists without templateId`() {
        val date = LocalDate.of(2026, 12, 10)
        val tpl = TaskTemplate(
            id = 12L,
            title = "Boire 30 cl de lait",
            category = TaskCategory.ALIMENTATION,
            taskType = TaskType.NUTRITION,
            targetValue = 300.0,
            unit = "ml",
            scheduledTime = "08:30",
            daysOfWeekMask = WeekMask.ALL_DAYS
        )
        val existingImported = DailyTaskInstance(
            id = 50L,
            dateEpochDay = date.toEpochDay(),
            templateId = null,
            title = "Boire 30 cl de lait",
            category = TaskCategory.ALIMENTATION,
            taskType = TaskType.NUTRITION,
            targetValue = 300.0,
            unit = "ml",
            scheduledTime = "08:30"
        )

        val missing = SchedulePlannerEngine.computeNewInstancesForDate(
            date = date,
            templates = listOf(tpl),
            existingForDate = listOf(existingImported),
            dayOverride = null
        )
        assertTrue(missing.isEmpty())
    }
}

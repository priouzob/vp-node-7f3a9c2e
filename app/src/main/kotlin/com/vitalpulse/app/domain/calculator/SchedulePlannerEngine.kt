package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.DailyTaskInstance
import com.vitalpulse.app.domain.model.DayOverride
import com.vitalpulse.app.domain.model.TaskCategory
import com.vitalpulse.app.domain.model.TaskProgressionSuggestion
import com.vitalpulse.app.domain.model.TaskTemplate
import com.vitalpulse.app.domain.model.TaskType
import com.vitalpulse.app.domain.model.WeekMask
import java.time.LocalDate
import kotlin.math.roundToInt

object SchedulePlannerEngine {

    /**
     * Generates missing task instances for [date] from active recurring [templates],
     * respecting rest-day overrides while preserving existing user progress and one-off overrides.
     */
    fun computeNewInstancesForDate(
        date: LocalDate,
        templates: List<TaskTemplate>,
        existingForDate: List<DailyTaskInstance>,
        dayOverride: DayOverride?
    ): List<DailyTaskInstance> {
        val epochDay = date.toEpochDay()
        val isoDayOfWeek = date.dayOfWeek.value
        val isRestDay = dayOverride?.isRestDay == true
        val existingTemplateIds = existingForDate.mapNotNull { it.templateId }.toSet()
        val existingSignatures = existingForDate
            .map { taskSignature(it.title, it.category, it.taskType, it.scheduledTime) }
            .toSet()

        return templates
            .asSequence()
            .filter { it.isActive }
            .filter { it.daysOfWeekMask != 0 && WeekMask.includes(it.daysOfWeekMask, isoDayOfWeek) }
            .filter { it.id !in existingTemplateIds }
            .filter { taskSignature(it.title, it.category, it.taskType, it.scheduledTime) !in existingSignatures }
            .distinctBy { taskSignature(it.title, it.category, it.taskType, it.scheduledTime) }
            .mapIndexed { idx, tpl ->
                val skipped = isRestDay && tpl.skipOnRestDays
                DailyTaskInstance(
                    id = 0L,
                    dateEpochDay = epochDay,
                    templateId = tpl.id,
                    title = tpl.title,
                    notes = tpl.notes,
                    category = tpl.category,
                    taskType = tpl.taskType,
                    currentValue = 0.0,
                    targetValue = tpl.targetValue,
                    unit = tpl.unit,
                    stepValue = tpl.stepValue,
                    quickPresets = tpl.quickPresets,
                    linkedFoodId = tpl.linkedFoodId,
                    linkedFoodName = tpl.linkedFoodName,
                    linkedFoodAmountGramsOrMl = tpl.linkedFoodAmountGramsOrMl,
                    linkedMealSlot = tpl.linkedMealSlot,
                    skipOnRestDays = tpl.skipOnRestDays,
                    scheduledTime = tpl.scheduledTime,
                    isSkippedForRest = skipped,
                    isCompleted = false,
                    sortOrder = tpl.sortOrder + idx
                )
            }
            .toList()
    }

    /**
     * Builds duplicated instances of a single task onto one or more target dates,
     * optionally overriding or progressively scaling the target value (e.g. 20 -> 30 pushups).
     */
    fun duplicateTaskToDates(
        source: DailyTaskInstance,
        targetDates: List<LocalDate>,
        newTitle: String? = null,
        newTargetValue: Double? = null,
        progressiveStepDeltaPerDay: Double = 0.0,
        skipRestDayOverrides: Map<Long, DayOverride> = emptyMap()
    ): List<DailyTaskInstance> {
        return targetDates.mapIndexedNotNull { index, date ->
            val epochDay = date.toEpochDay()
            val restDay = skipRestDayOverrides[epochDay]?.isRestDay == true
            if (restDay && source.skipOnRestDays) {
                return@mapIndexedNotNull null
            }
            val baseTarget = newTargetValue ?: source.targetValue
            val computedTarget = (baseTarget + (progressiveStepDeltaPerDay * index))
                .coerceAtLeast(1.0)

            source.copy(
                id = 0L,
                dateEpochDay = epochDay,
                templateId = null, // Independent customized occurrence for that day
                title = newTitle?.takeIf { it.isNotBlank() } ?: source.title,
                currentValue = 0.0,
                targetValue = computedTarget,
                linkedFoodEntryId = null,
                isSkippedForRest = false,
                isCompleted = false,
                completedAtMillis = null
            )
        }
    }

    /**
     * Duplicates a full day's task list onto target dates, filtering out sport/rest-skipped items
     * when the target date is marked as a rest day.
     */
    fun duplicateDayToDates(
        sourceTasks: List<DailyTaskInstance>,
        targetDates: List<LocalDate>,
        dayOverrides: Map<Long, DayOverride>,
        includeSportTasks: Boolean = true,
        sportMultiplier: Double = 1.0
    ): List<DailyTaskInstance> {
        val result = mutableListOf<DailyTaskInstance>()
        for (date in targetDates) {
            val epochDay = date.toEpochDay()
            val isTargetRest = dayOverrides[epochDay]?.isRestDay == true
            sourceTasks.forEach { task ->
                if (task.isSkippedForRest) return@forEach
                if (!includeSportTasks && task.skipOnRestDays) return@forEach
                if (isTargetRest && task.skipOnRestDays) return@forEach

                val scaledTarget = if (task.skipOnRestDays && sportMultiplier != 1.0) {
                    (task.targetValue * sportMultiplier).coerceAtLeast(1.0)
                } else {
                    task.targetValue
                }

                result += task.copy(
                    id = 0L,
                    dateEpochDay = epochDay,
                    templateId = null,
                    currentValue = 0.0,
                    targetValue = scaledTarget,
                    linkedFoodEntryId = null,
                    isSkippedForRest = false,
                    isCompleted = false,
                    completedAtMillis = null
                )
            }
        }
        return result
    }

    /**
     * Suggests progressive overload on incremental sport tasks after at least 3 consecutive completed sessions.
     */
    fun detectProgressionSuggestion(
        task: DailyTaskInstance,
        recentHistory: List<DailyTaskInstance>
    ): TaskProgressionSuggestion? {
        if (task.category != TaskCategory.SPORT || task.taskType != TaskType.INCREMENTAL || task.isSkippedForRest) {
            return null
        }
        val normalizedTitle = task.title.trim().lowercase()
        val matchingSessions = recentHistory
            .asSequence()
            .filter { !it.isSkippedForRest && it.dateEpochDay <= task.dateEpochDay }
            .filter {
                (task.templateId != null && it.templateId == task.templateId) ||
                    it.title.trim().lowercase() == normalizedTitle
            }
            .sortedByDescending { it.dateEpochDay }
            .take(5)
            .toList()

        if (matchingSessions.size < 3) return null
        val consecutiveDone = matchingSessions.takeWhile {
            it.isCompleted && it.currentValue >= it.targetValue
        }
        if (consecutiveDone.size < 3) return null

        val lastDoneTarget = consecutiveDone.first().targetValue
        if (task.targetValue > lastDoneTarget + 0.01) return null

        val increment = when {
            task.targetValue >= 40.0 -> maxOf(5.0, task.stepValue)
            task.targetValue >= 15.0 -> 5.0
            else -> maxOf(2.0, task.stepValue)
        }
        val suggested = (task.targetValue + increment).roundToInt().toDouble()
        if (suggested <= task.targetValue) return null

        val formattedNext = NumberFormatters.formatAmountWithUnit(suggested, task.unit)
        return TaskProgressionSuggestion(
            taskId = task.id,
            suggestedTargetValue = suggested,
            consecutiveSuccessCount = consecutiveDone.size,
            messageFr = "${consecutiveDone.size} séances réussies ! Passer à $formattedNext ?"
        )
    }

    fun findDuplicateTemplateIdsToRemove(templates: List<TaskTemplate>): Map<Long, Long> {
        val dupToKeep = mutableMapOf<Long, Long>()
        templates
            .groupBy {
                Triple(
                    taskSignature(it.title, it.category, it.taskType, it.scheduledTime),
                    it.daysOfWeekMask,
                    it.targetValue.roundToInt()
                )
            }
            .values
            .filter { it.size > 1 }
            .forEach { group ->
                val sorted = group.sortedWith(
                    compareByDescending<TaskTemplate> { it.isActive }.thenBy { it.id }
                )
                val keep = sorted.first()
                sorted.drop(1).forEach { dup ->
                    if (dup.id > 0L) dupToKeep[dup.id] = keep.id
                }
            }
        return dupToKeep
    }

    fun findDuplicateTaskIdsToRemove(tasks: List<DailyTaskInstance>): List<Long> {
        val toRemove = linkedSetOf<Long>()
        tasks.groupBy { it.dateEpochDay }.values.forEach { dayTasks ->
            val progressOrder = compareByDescending<DailyTaskInstance> { it.isCompleted }
                .thenByDescending { it.currentValue }
                .thenByDescending { it.linkedFoodEntryId != null }
                .thenByDescending { it.templateId != null }
                .thenBy { it.id }

            // 1. Exact duplicate templateId on the same date
            dayTasks.filter { it.templateId != null }
                .groupBy { it.templateId }
                .values
                .filter { it.size > 1 }
                .forEach { group ->
                    group.sortedWith(progressOrder).drop(1).forEach { toRemove += it.id }
                }

            // 2. Identical seeded/routine signature on the same date (e.g. stale templateId after backup restore)
            dayTasks.filter { it.id !in toRemove && (it.templateId != null || it.scheduledTime != null || it.notes.isNotBlank()) }
                .groupBy {
                    Triple(
                        taskSignature(it.title, it.category, it.taskType, it.scheduledTime),
                        it.targetValue.roundToInt(),
                        FoodSearchMatcher.normalize(it.notes)
                    )
                }
                .values
                .filter { it.size > 1 }
                .forEach { group ->
                    group.sortedWith(progressOrder).drop(1).forEach { toRemove += it.id }
                }
        }
        return toRemove.filter { it > 0L }
    }

    private fun taskSignature(
        title: String,
        category: TaskCategory,
        taskType: TaskType,
        scheduledTime: String?
    ): String = "${FoodSearchMatcher.normalize(title)}|${category.name}|${taskType.name}|${scheduledTime.orEmpty().trim()}"
}

package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskCategory(val labelFr: String) {
    HYDRATATION("Hydratation"),
    ALIMENTATION("Alimentation"),
    SPORT("Sport"),
    HABITUDE("Habitude")
}

@Serializable
enum class TaskType(val labelFr: String) {
    CHECKBOX("Case à cocher"),
    INCREMENTAL("Compteur / Répétitions"),
    HYDRATION("Objectif d'eau (ml)"),
    NUTRITION("Aliment / Boisson lié(e)")
}

/**
 * Bitmask helpers for days of week (ISO Monday = bit 0 ... Sunday = bit 6).
 */
object WeekMask {
    const val MON = 1 shl 0
    const val TUE = 1 shl 1
    const val WED = 1 shl 2
    const val THU = 1 shl 3
    const val FRI = 1 shl 4
    const val SAT = 1 shl 5
    const val SUN = 1 shl 6
    const val ALL_DAYS = MON or TUE or WED or THU or FRI or SAT or SUN
    const val WEEKDAYS = MON or TUE or WED or THU or FRI

    fun bitForDayOfWeek(isoDayOfWeekValue: Int): Int = 1 shl (isoDayOfWeekValue - 1)

    fun includes(mask: Int, isoDayOfWeekValue: Int): Boolean =
        (mask and bitForDayOfWeek(isoDayOfWeekValue)) != 0

    fun labelFr(mask: Int): String {
        if (mask == 0) return "Ponctuelle"
        if (mask == ALL_DAYS) return "Tous les jours"
        if (mask == WEEKDAYS) return "Lun – Ven"
        val names = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
        return names.mapIndexedNotNull { idx, name ->
            if ((mask and (1 shl idx)) != 0) name else null
        }.joinToString(" · ")
    }
}

@Serializable
data class TaskTemplate(
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: TaskCategory = TaskCategory.HABITUDE,
    val taskType: TaskType = TaskType.CHECKBOX,
    val targetValue: Double = 1.0,
    val unit: String = "fois",
    val stepValue: Double = 1.0,
    val quickPresets: List<Double> = emptyList(),
    val linkedFoodId: Long? = null,
    val linkedFoodName: String? = null,
    val linkedFoodAmountGramsOrMl: Double? = null,
    val linkedMealSlot: MealSlot? = null,
    val daysOfWeekMask: Int = WeekMask.ALL_DAYS,
    val skipOnRestDays: Boolean = false,
    val scheduledTime: String? = null,
    val priority: Int = 1,
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

@Serializable
data class WorkoutSetEntry(
    val setNumber: Int,
    val value: Double,
    val note: String = "",
    val recordedAtMillis: Long = 0L
)

@Serializable
data class DailyTaskInstance(
    val id: Long = 0L,
    val dateEpochDay: Long,
    val templateId: Long? = null,
    val title: String,
    val notes: String = "",
    val category: TaskCategory = TaskCategory.HABITUDE,
    val taskType: TaskType = TaskType.CHECKBOX,
    val currentValue: Double = 0.0,
    val targetValue: Double = 1.0,
    val unit: String = "fois",
    val stepValue: Double = 1.0,
    val quickPresets: List<Double> = emptyList(),
    val linkedFoodId: Long? = null,
    val linkedFoodName: String? = null,
    val linkedFoodAmountGramsOrMl: Double? = null,
    val linkedMealSlot: MealSlot? = null,
    val linkedFoodEntryId: Long? = null,
    val skipOnRestDays: Boolean = false,
    val scheduledTime: String? = null,
    val isSkippedForRest: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val sortOrder: Int = 0,
    val setLogs: List<WorkoutSetEntry> = emptyList()
) {
    val progressFraction: Float
        get() = if (targetValue <= 0.0) {
            if (isCompleted) 1f else 0f
        } else {
            (currentValue / targetValue).toFloat().coerceIn(0f, 1f)
        }
}

@Serializable
data class DayOverride(
    val dateEpochDay: Long,
    val isRestDay: Boolean = false,
    val label: String = "",
    val notes: String = ""
)

@Serializable
data class BlueprintItemSpec(
    val title: String,
    val notes: String = "",
    val category: TaskCategory,
    val taskType: TaskType,
    val targetValue: Double,
    val unit: String,
    val stepValue: Double,
    val quickPresets: List<Double> = emptyList(),
    val linkedFoodId: Long? = null,
    val linkedFoodName: String? = null,
    val linkedFoodAmountGramsOrMl: Double? = null,
    val linkedMealSlot: MealSlot? = null,
    val skipOnRestDays: Boolean = false,
    val scheduledTime: String? = null
)

@Serializable
data class DayBlueprint(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val isRestDayBlueprint: Boolean = false,
    val items: List<BlueprintItemSpec> = emptyList()
)

@Serializable
data class WeekDaySummary(
    val dateEpochDay: Long,
    val isRestDay: Boolean,
    val totalTasks: Int,
    val completedTasks: Int,
    val waterMl: Int,
    val kcal: Int
)

@Serializable
data class TaskProgressionSuggestion(
    val taskId: Long,
    val suggestedTargetValue: Double,
    val consecutiveSuccessCount: Int,
    val messageFr: String
)

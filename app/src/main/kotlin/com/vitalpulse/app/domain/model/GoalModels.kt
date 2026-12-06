package com.vitalpulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class GoalCategory(val labelFr: String) {
    SPORT("Sport & Force"),
    HYDRATATION("Hydratation"),
    NUTRITION("Nutrition"),
    CORPS("Composition corporelle"),
    HABITUDE("Discipline & Vie")
}

@Serializable
enum class GoalType(val labelFr: String) {
    MILESTONE("Défi / Record à atteindre"),
    DAILY_STREAK("Régularité quotidienne"),
    NUMERIC_TARGET("Objectif chiffré")
}

@Serializable
enum class GoalLinkedMetric(val labelFr: String) {
    NONE("Suivi manuel"),
    WATER_ML("Eau quotidienne (auto)"),
    PROTEIN_G("Objectif protéines (auto)"),
    CALORIES_KCAL("Respect calories (auto)"),
    TASKS_ALL("Tâches du jour (auto)")
}

@Serializable
data class GoalItem(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: GoalCategory = GoalCategory.SPORT,
    val goalType: GoalType = GoalType.MILESTONE,
    val currentValue: Double = 0.0,
    val targetValue: Double = 1.0,
    val unit: String = "fois",
    val linkedMetric: GoalLinkedMetric = GoalLinkedMetric.NONE,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val completionNote: String = "",
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastCheckedEpochDay: Long? = null,
    val weekCheckMask: Int = 0,
    val createdAtMillis: Long = 0L
) {
    val progressFraction: Float
        get() = if (targetValue <= 0.0) {
            if (isCompleted) 1f else 0f
        } else {
            (currentValue / targetValue).toFloat().coerceIn(0f, 1f)
        }
}

@Serializable
data class GoalMilestoneLog(
    val id: Long = 0L,
    val goalId: Long,
    val valueReached: Double,
    val note: String = "",
    val loggedAtMillis: Long = 0L
)

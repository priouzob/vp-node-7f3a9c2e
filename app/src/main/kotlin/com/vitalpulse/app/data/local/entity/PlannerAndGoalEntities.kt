package com.vitalpulse.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "task_templates")
data class TaskTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String,
    val category: String,
    val taskType: String,
    val targetValue: Double,
    val unit: String,
    val stepValue: Double,
    val quickPresetsJson: String,
    val linkedFoodId: Long?,
    val linkedFoodName: String?,
    val linkedFoodAmountGramsOrMl: Double?,
    val linkedMealSlot: String?,
    val daysOfWeekMask: Int,
    val skipOnRestDays: Boolean,
    val scheduledTime: String?,
    val priority: Int,
    val isActive: Boolean,
    val sortOrder: Int
)

@Entity(
    tableName = "daily_task_instances",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["templateId"])
    ]
)
data class DailyTaskInstanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val templateId: Long?,
    val title: String,
    val notes: String,
    val category: String,
    val taskType: String,
    val currentValue: Double,
    val targetValue: Double,
    val unit: String,
    val stepValue: Double,
    val quickPresetsJson: String,
    val linkedFoodId: Long?,
    val linkedFoodName: String?,
    val linkedFoodAmountGramsOrMl: Double?,
    val linkedMealSlot: String?,
    val linkedFoodEntryId: Long?,
    val skipOnRestDays: Boolean,
    val scheduledTime: String?,
    val isSkippedForRest: Boolean,
    val isCompleted: Boolean,
    val completedAtMillis: Long?,
    val sortOrder: Int,
    @ColumnInfo(defaultValue = "[]")
    val setLogsJson: String = "[]"
)

@Entity(tableName = "day_overrides")
data class DayOverrideEntity(
    @PrimaryKey val dateEpochDay: Long,
    val isRestDay: Boolean,
    val label: String,
    val notes: String
)

@Entity(tableName = "day_blueprints")
data class DayBlueprintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val isRestDayBlueprint: Boolean,
    val itemsJson: String
)

@Entity(tableName = "goal_items")
data class GoalItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val category: String,
    val goalType: String,
    val currentValue: Double,
    val targetValue: Double,
    val unit: String,
    val linkedMetric: String,
    val isCompleted: Boolean,
    val completedAtMillis: Long?,
    val completionNote: String,
    val currentStreak: Int,
    val bestStreak: Int,
    val lastCheckedEpochDay: Long?,
    val weekCheckMask: Int,
    val createdAtMillis: Long
)

@Entity(
    tableName = "goal_milestone_logs",
    indices = [Index(value = ["goalId"])]
)
data class GoalMilestoneLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long,
    val valueReached: Double,
    val note: String,
    val loggedAtMillis: Long
)

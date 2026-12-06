package com.vitalpulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vitalpulse.app.data.local.entity.DailyTaskInstanceEntity
import com.vitalpulse.app.data.local.entity.DayBlueprintEntity
import com.vitalpulse.app.data.local.entity.DayOverrideEntity
import com.vitalpulse.app.data.local.entity.GoalItemEntity
import com.vitalpulse.app.data.local.entity.GoalMilestoneLogEntity
import com.vitalpulse.app.data.local.entity.TaskTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannerDao {
    @Query("SELECT * FROM task_templates ORDER BY sortOrder ASC, id ASC")
    fun observeTemplates(): Flow<List<TaskTemplateEntity>>

    @Query("SELECT * FROM task_templates WHERE isActive = 1 ORDER BY sortOrder ASC, id ASC")
    suspend fun getActiveTemplatesOnce(): List<TaskTemplateEntity>

    @Query("SELECT * FROM task_templates ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllTemplatesOnce(): List<TaskTemplateEntity>

    @Query("DELETE FROM task_templates WHERE id IN (:ids)")
    suspend fun deleteTemplatesByIds(ids: List<Long>)

    @Query("DELETE FROM daily_task_instances WHERE id IN (:ids)")
    suspend fun deleteTasksByIds(ids: List<Long>)

    @Query("SELECT * FROM task_templates WHERE id = :id")
    suspend fun getTemplateById(id: Long): TaskTemplateEntity?

    @Query("SELECT COUNT(*) FROM task_templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: TaskTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<TaskTemplateEntity>): List<Long>

    @Query("DELETE FROM task_templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    @Query("SELECT * FROM daily_task_instances WHERE dateEpochDay = :epochDay ORDER BY isSkippedForRest ASC, isCompleted ASC, sortOrder ASC, id ASC")
    fun observeTasksForDate(epochDay: Long): Flow<List<DailyTaskInstanceEntity>>

    @Query("SELECT * FROM daily_task_instances WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay ORDER BY dateEpochDay ASC, sortOrder ASC")
    fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyTaskInstanceEntity>>

    @Query("SELECT * FROM daily_task_instances WHERE dateEpochDay = :epochDay")
    suspend fun getTasksForDateOnce(epochDay: Long): List<DailyTaskInstanceEntity>

    @Query("SELECT * FROM daily_task_instances WHERE id = :id")
    suspend fun getTaskById(id: Long): DailyTaskInstanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: DailyTaskInstanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DailyTaskInstanceEntity>): List<Long>

    @Update
    suspend fun updateTask(task: DailyTaskInstanceEntity)

    @Query("DELETE FROM daily_task_instances WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("DELETE FROM daily_task_instances WHERE templateId = :templateId AND dateEpochDay >= :fromEpochDay AND isCompleted = 0")
    suspend fun deleteUncompletedByTemplateFromDate(templateId: Long, fromEpochDay: Long)

    @Query("SELECT * FROM day_overrides WHERE dateEpochDay = :epochDay")
    fun observeDayOverride(epochDay: Long): Flow<DayOverrideEntity?>

    @Query("SELECT * FROM day_overrides WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    fun observeOverridesInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DayOverrideEntity>>

    @Query("SELECT * FROM day_overrides WHERE dateEpochDay = :epochDay")
    suspend fun getDayOverrideOnce(epochDay: Long): DayOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayOverride(overrideEntity: DayOverrideEntity)

    @Query("SELECT * FROM day_blueprints ORDER BY id ASC")
    fun observeBlueprints(): Flow<List<DayBlueprintEntity>>

    @Query("SELECT * FROM day_blueprints ORDER BY id ASC")
    suspend fun getAllBlueprintsOnce(): List<DayBlueprintEntity>

    @Query("SELECT * FROM daily_task_instances")
    suspend fun getAllTasksOnce(): List<DailyTaskInstanceEntity>

    @Query("SELECT * FROM day_overrides")
    fun observeAllOverrides(): Flow<List<DayOverrideEntity>>

    @Query("SELECT * FROM day_overrides")
    suspend fun getAllOverridesOnce(): List<DayOverrideEntity>

    @Query("SELECT * FROM daily_task_instances WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    suspend fun getTasksInRangeOnce(startEpochDay: Long, endEpochDay: Long): List<DailyTaskInstanceEntity>

    @Query("SELECT COUNT(*) FROM day_blueprints")
    suspend fun countBlueprints(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlueprint(blueprint: DayBlueprintEntity): Long

    @Query("DELETE FROM day_blueprints WHERE id = :id")
    suspend fun deleteBlueprint(id: Long)

    @Query("DELETE FROM task_templates")
    suspend fun deleteAllTemplates()

    @Query("DELETE FROM daily_task_instances")
    suspend fun deleteAllTasks()

    @Query("DELETE FROM day_overrides")
    suspend fun deleteAllOverrides()

    @Query("DELETE FROM day_blueprints")
    suspend fun deleteAllBlueprints()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal_items ORDER BY isCompleted ASC, createdAtMillis DESC")
    fun observeGoals(): Flow<List<GoalItemEntity>>

    @Query("SELECT * FROM goal_items ORDER BY isCompleted ASC, createdAtMillis DESC")
    suspend fun getGoalsOnce(): List<GoalItemEntity>

    @Query("SELECT * FROM goal_items WHERE id = :id")
    suspend fun getGoalById(id: Long): GoalItemEntity?

    @Query("SELECT COUNT(*) FROM goal_items")
    suspend fun countGoals(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<GoalItemEntity>): List<Long>

    @Query("DELETE FROM goal_items WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM goal_milestone_logs WHERE goalId = :goalId ORDER BY loggedAtMillis DESC")
    fun observeMilestoneLogs(goalId: Long): Flow<List<GoalMilestoneLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestoneLog(log: GoalMilestoneLogEntity): Long

    @Query("DELETE FROM goal_items")
    suspend fun deleteAllGoals()

    @Query("DELETE FROM goal_milestone_logs")
    suspend fun deleteAllMilestoneLogs()
}

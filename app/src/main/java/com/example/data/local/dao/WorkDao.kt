package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.EventEntity
import com.example.data.local.entity.ProjectActivityEntity
import com.example.data.local.entity.ProjectEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkDao {
    // --- Projets & Activités ---
    @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY endEpochDay ASC, id DESC")
    fun observeActiveProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY id DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProjectById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: Long)

    @Query("SELECT * FROM project_activities ORDER BY id ASC")
    fun observeAllProjectActivities(): Flow<List<ProjectActivityEntity>>

    @Query("SELECT * FROM project_activities WHERE projectId = :projectId ORDER BY id ASC")
    fun observeActivitiesForProject(projectId: Long): Flow<List<ProjectActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjectActivity(activity: ProjectActivityEntity): Long

    @Update
    suspend fun updateProjectActivity(activity: ProjectActivityEntity)

    @Query("DELETE FROM project_activities WHERE id = :id")
    suspend fun deleteProjectActivity(id: Long)

    // --- Tâches ---
    @Query("SELECT * FROM tasks ORDER BY dueEpochDay ASC, id DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    // --- Événements Calendrier ---
    @Query("SELECT * FROM events ORDER BY dateEpochDay ASC, startTimeMinutes ASC")
    fun observeAllEvents(): Flow<List<EventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    // --- Rappels locaux ---
    @Query("SELECT * FROM reminders WHERE isDismissed = 0 ORDER BY triggerAtMillis ASC")
    fun observeActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isTriggered = 0 AND isDismissed = 0 AND triggerAtMillis <= :nowMillis")
    suspend fun getDueReminders(nowMillis: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET isTriggered = 1 WHERE id = :id")
    suspend fun markReminderTriggered(id: Long)

    @Query("UPDATE reminders SET isDismissed = 1 WHERE id = :id")
    suspend fun dismissReminder(id: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("DELETE FROM reminders WHERE targetModule = 'TASKS' AND targetId = :taskId")
    suspend fun deleteRemindersForTask(taskId: Long)
}

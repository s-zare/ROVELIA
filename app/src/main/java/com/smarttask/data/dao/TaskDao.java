package com.smarttask.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;

import java.util.List;

/**
 * Room DAO for TaskEntity and relational TaskWithDetails queries.
 * All queries use bound parameters to prevent SQL injection.
 */
@Dao
public interface TaskDao {

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY priority DESC, " +
            "CASE WHEN due_date_time IS NULL THEN 1 ELSE 0 END ASC, " +
            "due_date_time ASC, created_at DESC")
    LiveData<List<TaskWithDetails>> observeAllTasksWithDetails();

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY created_at DESC")
    List<TaskWithDetails> getAllTasksWithDetailsSync();

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    LiveData<TaskWithDetails> observeTaskWithDetailsById(long taskId);

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    TaskWithDetails getTaskWithDetailsByIdSync(long taskId);

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    TaskEntity getTaskByIdSync(long taskId);

    @Transaction
    @Query("SELECT * FROM tasks WHERE due_date_time IS NOT NULL " +
            "AND due_date_time >= :startMillis AND due_date_time <= :endMillis " +
            "ORDER BY is_all_day DESC, due_date_time ASC, priority DESC")
    LiveData<List<TaskWithDetails>> observeTasksInDateRange(long startMillis, long endMillis);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertTask(TaskEntity task);

    @Update
    int updateTask(TaskEntity task);

    @Delete
    int deleteTask(TaskEntity task);

    @Query("DELETE FROM tasks WHERE id = :taskId")
    int deleteTaskByIdSync(long taskId);

    @Query("UPDATE tasks SET status = :newStatus, completed_at = :completedAt, updated_at = :updatedAt WHERE id = :taskId")
    int updateTaskCompletionSync(long taskId, int newStatus, Long completedAt, long updatedAt);

    @Query("UPDATE tasks SET category_id = :fallbackCategoryId, updated_at = :updatedAt WHERE category_id = :deletedCategoryId")
    int reassignTasksCategorySync(long deletedCategoryId, Long fallbackCategoryId, long updatedAt);

    @Query("SELECT COUNT(*) FROM tasks WHERE status != 2 AND completed_at IS NULL " +
            "AND due_date_time >= :startMillis AND due_date_time < :endMillis")
    int countOpenTasksInRangeSync(long startMillis, long endMillis);

    @Query("SELECT * FROM tasks WHERE status != 2 AND completed_at IS NULL " +
            "AND due_date_time >= :startMillis AND due_date_time < :endMillis " +
            "ORDER BY is_all_day ASC, due_date_time ASC, priority DESC LIMIT 1")
    TaskEntity getNextOpenTaskInRangeSync(long startMillis, long endMillis);

    @Query("DELETE FROM tasks")
    void deleteAllTasksSync();
}

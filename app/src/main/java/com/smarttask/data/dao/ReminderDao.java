package com.smarttask.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.smarttask.data.entity.ReminderEntity;

import java.util.List;

/**
 * Room DAO for ReminderEntity scheduling and reboot recovery queries.
 */
@Dao
public interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE task_id = :taskId ORDER BY trigger_at ASC")
    List<ReminderEntity> getRemindersForTaskSync(long taskId);

    @Query("SELECT * FROM reminders WHERE notification_id = :notificationId LIMIT 1")
    ReminderEntity getReminderByNotificationIdSync(int notificationId);

    @Query("SELECT r.* FROM reminders r INNER JOIN tasks t ON r.task_id = t.id " +
            "WHERE r.enabled = 1 AND t.reminder_enabled = 1 AND t.status != 2 AND r.trigger_at > :minTriggerMillis " +
            "ORDER BY r.trigger_at ASC")
    List<ReminderEntity> getActiveUpcomingRemindersSync(long minTriggerMillis);

    @Query("SELECT * FROM reminders")
    List<ReminderEntity> getAllRemindersSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertReminder(ReminderEntity reminder);

    @Update
    void updateReminder(ReminderEntity reminder);

    @Query("UPDATE reminders SET enabled = 0 WHERE task_id = :taskId")
    void disableRemindersForTaskSync(long taskId);

    @Query("DELETE FROM reminders WHERE task_id = :taskId")
    void deleteRemindersForTaskSync(long taskId);

    @Query("DELETE FROM reminders")
    void deleteAllRemindersSync();
}

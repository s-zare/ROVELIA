package com.smarttask.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;

import com.smarttask.data.dao.ReminderDao;
import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.ReminderEntity;
import com.smarttask.notifications.ReminderScheduler;

import java.util.List;

/**
 * Repository managing ReminderEntity database records and AlarmManager synchronization.
 */
public class ReminderRepository {

    private final ReminderDao reminderDao;
    private final ReminderScheduler reminderScheduler;

    public ReminderRepository(@NonNull Context context) {
        this(SmartTaskDatabase.getInstance(context).reminderDao(), new ReminderScheduler(context));
    }

    public ReminderRepository(@NonNull ReminderDao reminderDao, @NonNull ReminderScheduler reminderScheduler) {
        this.reminderDao = reminderDao;
        this.reminderScheduler = reminderScheduler;
    }

    public void syncTaskReminderSync(long taskId,
                                     Long dueDateTimeMillis,
                                     boolean reminderEnabled,
                                     int offsetMinutes,
                                     boolean isCompleted) {
        persistTaskReminderSync(taskId, dueDateTimeMillis, reminderEnabled, offsetMinutes, isCompleted).run();
    }

    Runnable persistTaskReminderSync(long taskId, Long dueDateTimeMillis, boolean reminderEnabled,
                                     int offsetMinutes, boolean isCompleted) {
        int notificationId = ReminderScheduler.computeNotificationIdForTask(taskId);
        reminderDao.deleteRemindersForTaskSync(taskId);

        if (!reminderEnabled || isCompleted || dueDateTimeMillis == null || dueDateTimeMillis <= 0L) {
            return () -> reminderScheduler.cancelReminder(taskId, notificationId);
        }

        long triggerAtMillis = dueDateTimeMillis - (offsetMinutes * 60_000L);
        ReminderEntity entity = new ReminderEntity(
                0L,
                taskId,
                triggerAtMillis,
                Math.max(0, offsetMinutes),
                true,
                notificationId
        );
        reminderDao.insertReminder(entity);

        return () -> {
            if (triggerAtMillis > System.currentTimeMillis()) {
                reminderScheduler.scheduleReminder(taskId, notificationId, triggerAtMillis);
            } else {
                reminderScheduler.cancelReminder(taskId, notificationId);
            }
        };
    }

    public void cancelAndDeleteRemindersForTaskSync(long taskId) {
        List<ReminderEntity> existing = reminderDao.getRemindersForTaskSync(taskId);
        for (ReminderEntity r : existing) {
            reminderScheduler.cancelReminder(taskId, r.getNotificationId());
        }
        reminderScheduler.cancelReminder(taskId, ReminderScheduler.computeNotificationIdForTask(taskId));
        reminderDao.deleteRemindersForTaskSync(taskId);
    }

    public void cancelAllRemindersSync() {
        deleteAllRemindersDeferredSync().run();
    }

    /**
     * Deletes reminder rows now and returns the alarm cancellation, so callers inside a
     * transaction can run it only after the commit succeeds.
     */
    Runnable deleteAllRemindersDeferredSync() {
        List<ReminderEntity> all = reminderDao.getAllRemindersSync();
        reminderDao.deleteAllRemindersSync();
        return () -> {
            for (ReminderEntity r : all) {
                reminderScheduler.cancelReminder(r.getTaskId(), r.getNotificationId());
            }
        };
    }
}

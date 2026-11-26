package com.smarttask.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.ReminderEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.security.SafeLogger;
import com.smarttask.utils.AppExecutors;
import com.smarttask.widget.TaskWidgetProvider;

/**
 * Handles the buttons shown on a reminder notification: "Done" and "Snooze".
 */
public class NotificationActionReceiver extends BroadcastReceiver {

    public static final String ACTION_COMPLETE_TASK = "com.smarttask.action.COMPLETE_TASK_FROM_NOTIFICATION";
    public static final String ACTION_SNOOZE_TASK = "com.smarttask.action.SNOOZE_TASK_FROM_NOTIFICATION";

    static final long SNOOZE_DURATION_MILLIS = 10L * 60L * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        final String action = intent.getAction();
        if (!ACTION_COMPLETE_TASK.equals(action) && !ACTION_SNOOZE_TASK.equals(action)) {
            return;
        }

        final long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
        final int notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1);
        if (taskId <= 0L) {
            return;
        }

        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();

        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                if (ACTION_SNOOZE_TASK.equals(action)) {
                    snooze(appContext, taskId, notificationId);
                } else {
                    complete(appContext, taskId, notificationId);
                }
            } catch (Exception e) {
                SafeLogger.e("NotificationAction", "Failed to handle notification action", e);
            } finally {
                pendingResult.finish();
            }
        });
    }

    private static void complete(Context appContext, long taskId, int notificationId) {
        long now = System.currentTimeMillis();
        SmartTaskDatabase db = SmartTaskDatabase.getInstance(appContext);
        db.runInTransaction(() -> {
            db.taskDao().updateTaskCompletionSync(
                    taskId,
                    TaskStatus.COMPLETED.getCode(),
                    now,
                    now
            );
            db.reminderDao().disableRemindersForTaskSync(taskId);
        });
        new ReminderScheduler(appContext).cancelReminder(taskId, notificationId);
        TaskWidgetProvider.requestUpdate(appContext);
    }

    private static void snooze(Context appContext, long taskId, int notificationId) {
        final int effectiveId = notificationId > 0
                ? notificationId
                : ReminderScheduler.computeNotificationIdForTask(taskId);
        NotificationHelper.cancelNotification(appContext, effectiveId);

        SmartTaskDatabase db = SmartTaskDatabase.getInstance(appContext);
        TaskEntity task = db.taskDao().getTaskByIdSync(taskId);
        if (task == null
                || task.getStatus() == TaskStatus.COMPLETED.getCode()
                || task.getCompletedAt() != null) {
            return;
        }

        final long triggerAt = System.currentTimeMillis() + SNOOZE_DURATION_MILLIS;
        db.runInTransaction(() -> {
            ReminderEntity existing = db.reminderDao().getReminderByNotificationIdSync(effectiveId);
            if (existing != null && existing.getTaskId() == taskId) {
                existing.setTriggerAt(triggerAt);
                existing.setEnabled(true);
                db.reminderDao().updateReminder(existing);
            } else {
                db.reminderDao().insertReminder(
                        new ReminderEntity(0L, taskId, triggerAt, 0, true, effectiveId));
            }
        });
        new ReminderScheduler(appContext).scheduleReminder(taskId, effectiveId, triggerAt);
    }
}

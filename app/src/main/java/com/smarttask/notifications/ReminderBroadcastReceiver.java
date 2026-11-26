package com.smarttask.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.security.SafeLogger;
import com.smarttask.utils.AppExecutors;

/**
 * Non-exported BroadcastReceiver triggered by AlarmManager when a scheduled task reminder is due.
 */
public class ReminderBroadcastReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        if (!ReminderScheduler.ACTION_TRIGGER_REMINDER.equals(intent.getAction())) {
            SafeLogger.w("ReminderReceiver", "Ignored unexpected intent action");
            return;
        }

        final long taskId = intent.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L);
        final int notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1);
        if (taskId <= 0L || notificationId <= 0) {
            SafeLogger.w("ReminderReceiver", "Ignored reminder with invalid taskId or notificationId");
            return;
        }

        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();

        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                SmartTaskDatabase db = SmartTaskDatabase.getInstance(appContext);
                TaskEntity task = db.taskDao().getTaskByIdSync(taskId);
                if (task != null
                        && task.isReminderEnabled()
                        && task.getStatus() != TaskStatus.COMPLETED.getCode()
                        && task.getCompletedAt() == null) {
                    NotificationHelper.showTaskReminderNotification(appContext, task, notificationId);
                }
                db.reminderDao().disableRemindersForTaskSync(taskId);
            } catch (Exception e) {
                SafeLogger.e("ReminderReceiver", "Error processing triggered reminder", e);
            } finally {
                pendingResult.finish();
            }
        });
    }
}

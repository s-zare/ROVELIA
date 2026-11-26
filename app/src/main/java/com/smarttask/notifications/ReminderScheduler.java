package com.smarttask.notifications;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.smarttask.security.SafeLogger;

/**
 * Schedules and cancels task reminder alarms using AlarmManager.
 * Handles Android 12+ (API 31+) SCHEDULE_EXACT_ALARM restrictions by checking
 * canScheduleExactAlarms() and falling back to setAndAllowWhileIdle() when exact alarms are disallowed.
 */
public class ReminderScheduler {

    public static final String ACTION_TRIGGER_REMINDER = "com.smarttask.action.TRIGGER_REMINDER";

    private final Context appContext;
    private final AlarmManager alarmManager;

    public ReminderScheduler(Context context) {
        this.appContext = context.getApplicationContext();
        this.alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
    }

    /**
     * Generates a stable, positive notification and PendingIntent request code for a task ID.
     */
    public static int computeNotificationIdForTask(long taskId) {
        long normalized = Math.abs(taskId % 800_000L);
        return (int) (100_000L + normalized);
    }

    /**
     * Returns true if the OS permits exact alarm scheduling on this device.
     */
    public boolean canScheduleExactAlarms() {
        if (alarmManager == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return alarmManager.canScheduleExactAlarms();
        }
        return true;
    }

    /**
     * Schedules a reminder alarm for the specified task and trigger epoch millis.
     * Cancels any existing PendingIntent with the same notificationId first to prevent duplicates.
     */
    public boolean scheduleReminder(long taskId, int notificationId, long triggerAtMillis) {
        if (alarmManager == null || taskId <= 0 || notificationId <= 0) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (triggerAtMillis <= now) {
            cancelReminder(taskId, notificationId);
            return false;
        }

        PendingIntent pendingIntent = buildReminderPendingIntent(taskId, notificationId, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            }
            return true;
        } catch (SecurityException se) {
            SafeLogger.w("ReminderScheduler", "Exact alarm denied at runtime; falling back to inexact while-idle alarm");
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
                return true;
            } catch (Exception fallbackEx) {
                SafeLogger.e("ReminderScheduler", "Failed to schedule fallback alarm", fallbackEx);
                return false;
            }
        }
    }

    /**
     * Cancels any scheduled alarm and active notification for the specified task and notificationId.
     */
    public void cancelReminder(long taskId, int notificationId) {
        if (notificationId <= 0) {
            notificationId = computeNotificationIdForTask(taskId);
        }
        if (alarmManager != null) {
            PendingIntent existing = buildReminderPendingIntent(taskId, notificationId, PendingIntent.FLAG_NO_CREATE);
            if (existing != null) {
                alarmManager.cancel(existing);
                existing.cancel();
            }
        }
        NotificationHelper.cancelNotification(appContext, notificationId);
    }

    private PendingIntent buildReminderPendingIntent(long taskId, int notificationId, int mutabilityAndCreateFlags) {
        Intent intent = new Intent(appContext, ReminderBroadcastReceiver.class);
        intent.setAction(ACTION_TRIGGER_REMINDER);
        intent.putExtra(NotificationHelper.EXTRA_TASK_ID, taskId);
        intent.putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, notificationId);
        return PendingIntent.getBroadcast(
                appContext,
                notificationId,
                intent,
                mutabilityAndCreateFlags | PendingIntent.FLAG_IMMUTABLE
        );
    }
}

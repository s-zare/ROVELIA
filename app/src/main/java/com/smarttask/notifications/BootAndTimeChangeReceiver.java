package com.smarttask.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.smarttask.security.SafeLogger;

/**
 * System BroadcastReceiver that listens only to allowlisted boot, time-change,
 * timezone-change, and package-replace broadcasts to reschedule pending reminders via WorkManager.
 */
public class BootAndTimeChangeReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!isAllowedSystemAction(action)) {
            SafeLogger.w("BootReceiver", "Rejected non-allowlisted broadcast action");
            return;
        }

        try {
            OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderRescheduleWorker.class)
                    .build();
            WorkManager.getInstance(context.getApplicationContext())
                    .enqueueUniqueWork(
                            ReminderRescheduleWorker.UNIQUE_WORK_NAME,
                            ExistingWorkPolicy.REPLACE,
                            request
                    );
        } catch (Exception e) {
            SafeLogger.e("BootReceiver", "Failed to enqueue ReminderRescheduleWorker", e);
        }
    }

    // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, kept as a literal for API 26-30.
    static final String ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";

    public static boolean isAllowedSystemAction(String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || ACTION_EXACT_ALARM_PERMISSION_CHANGED.equals(action);
    }
}

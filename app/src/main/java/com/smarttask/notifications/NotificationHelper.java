package com.smarttask.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.smarttask.R;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.presentation.main.MainActivity;
import com.smarttask.security.SafeLogger;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.LocaleHelper;
import com.smarttask.utils.SettingsPreferences;

import java.time.ZoneId;

/**
 * Manages NotificationChannel creation, permission checks, and localized notification building
 * with "Open Task" and "Mark as Completed" actions.
 */
public final class NotificationHelper {

    public static final String CHANNEL_ID_REMINDERS = "smarttask_reminders_channel";
    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_NOTIFICATION_ID = "extra_notification_id";

    private NotificationHelper() {
    }

    public static void createNotificationChannels(Context context) {
        Context localizedContext = LocaleHelper.wrapContext(context);
        NotificationManager manager = localizedContext.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        String name = localizedContext.getString(R.string.notif_channel_name);
        String description = localizedContext.getString(R.string.notif_channel_desc);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID_REMINDERS,
                name,
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription(description);
        channel.enableVibration(true);
        manager.createNotificationChannel(channel);
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    public static void showTaskReminderNotification(Context context, TaskEntity task, int notificationId) {
        if (task == null || task.getId() <= 0) {
            return;
        }
        SettingsPreferences prefs = new SettingsPreferences(context);
        if (!prefs.isNotificationsEnabled()) {
            SafeLogger.d("Notifications", "Skipping reminder notification because user disabled notifications in settings");
            return;
        }
        if (!hasNotificationPermission(context)) {
            SafeLogger.w("Notifications", "Skipping reminder notification because POST_NOTIFICATIONS permission is not granted");
            return;
        }

        Context localizedContext = LocaleHelper.wrapContext(context);
        createNotificationChannels(localizedContext);

        // Explicit Intent to open MainActivity focused on the task
        Intent openIntent = new Intent(localizedContext, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openIntent.putExtra(EXTRA_TASK_ID, task.getId());
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                localizedContext,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Explicit Intent to mark task completed directly from the notification
        Intent completeIntent = new Intent(localizedContext, NotificationActionReceiver.class);
        completeIntent.setAction(NotificationActionReceiver.ACTION_COMPLETE_TASK);
        completeIntent.putExtra(EXTRA_TASK_ID, task.getId());
        completeIntent.putExtra(EXTRA_NOTIFICATION_ID, notificationId);
        PendingIntent completePendingIntent = PendingIntent.getBroadcast(
                localizedContext,
                notificationId + 500_000,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent snoozeIntent = new Intent(localizedContext, NotificationActionReceiver.class);
        snoozeIntent.setAction(NotificationActionReceiver.ACTION_SNOOZE_TASK);
        snoozeIntent.putExtra(EXTRA_TASK_ID, task.getId());
        snoozeIntent.putExtra(EXTRA_NOTIFICATION_ID, notificationId);
        PendingIntent snoozePendingIntent = PendingIntent.getBroadcast(
                localizedContext,
                notificationId + 600_000,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String deadlineText = "";
        if (task.getDueDateTime() != null) {
            deadlineText = DateTimeUtils.formatDeadline(
                    task.getDueDateTime(),
                    task.isAllDay(),
                    ZoneId.systemDefault(),
                    prefs.shouldUseJalaliCalendar(),
                    prefs.isUse24HourTime(),
                    prefs.isPersianLanguage()
            );
        }
        String contentText = deadlineText.isEmpty()
                ? localizedContext.getString(R.string.notif_task_reminder_body_generic)
                : localizedContext.getString(R.string.notif_task_due_prefix, deadlineText);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(localizedContext, CHANNEL_ID_REMINDERS)
                .setSmallIcon(R.drawable.ic_stat_smarttask)
                .setColor(ContextCompat.getColor(localizedContext, R.color.brand_teal))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(new NotificationCompat.Builder(localizedContext, CHANNEL_ID_REMINDERS)
                        .setSmallIcon(R.drawable.ic_stat_smarttask)
                        .setContentTitle(localizedContext.getString(R.string.private_reminder))
                        .build())
                .setContentTitle(prefs.getShowReminderTitles() ? task.getTitle()
                        : localizedContext.getString(R.string.private_reminder))
                .setContentText(prefs.getShowReminderTitles() ? contentText : null)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .addAction(
                        R.drawable.ic_nav_tasks,
                        localizedContext.getString(R.string.notif_action_open),
                        openPendingIntent
                )
                .addAction(
                        R.drawable.ic_nav_tasks,
                        localizedContext.getString(R.string.notif_action_complete),
                        completePendingIntent
                )
                .addAction(
                        R.drawable.ic_nav_tasks,
                        localizedContext.getString(R.string.notif_action_snooze),
                        snoozePendingIntent
                );

        try {
            NotificationManagerCompat.from(localizedContext).notify(notificationId, builder.build());
        } catch (SecurityException se) {
            SafeLogger.e("Notifications", "SecurityException posting notification", se);
        }
    }

    public static void cancelNotification(Context context, int notificationId) {
        if (notificationId <= 0) {
            return;
        }
        NotificationManagerCompat.from(context).cancel(notificationId);
    }
}

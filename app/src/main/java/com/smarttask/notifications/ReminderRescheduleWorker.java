package com.smarttask.notifications;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.ReminderEntity;
import com.smarttask.security.SafeLogger;

import java.util.List;

/**
 * WorkManager Worker that restores eligible upcoming task reminder alarms
 * after device reboot, app update, or clock/timezone changes.
 */
public class ReminderRescheduleWorker extends Worker {

    public static final String UNIQUE_WORK_NAME = "smarttask_reschedule_reminders_work";

    public ReminderRescheduleWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            Context appContext = getApplicationContext();
            SmartTaskDatabase db = SmartTaskDatabase.getInstance(appContext);
            ReminderScheduler scheduler = new ReminderScheduler(appContext);
            long now = System.currentTimeMillis();

            List<ReminderEntity> activeReminders = db.reminderDao().getActiveUpcomingRemindersSync(now);
            for (ReminderEntity reminder : activeReminders) {
                scheduler.scheduleReminder(
                        reminder.getTaskId(),
                        reminder.getNotificationId(),
                        reminder.getTriggerAt()
                );
            }
            return Result.success();
        } catch (Exception e) {
            SafeLogger.e("RescheduleWorker", "Failed to reschedule reminders", e);
            return Result.retry();
        }
    }
}

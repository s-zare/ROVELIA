package com.smarttask.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import com.smarttask.R;
import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.presentation.main.MainActivity;
import com.smarttask.security.SafeLogger;
import com.smarttask.utils.AppExecutors;
import com.smarttask.utils.LocaleHelper;
import com.smarttask.utils.SettingsPreferences;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Small home-screen widget: how many tasks are still open today, the next one up,
 * and a button that jumps straight into the task editor.
 */
public class TaskWidgetProvider extends AppWidgetProvider {

    private static final int REQUEST_OPEN_APP = 7001;
    private static final int REQUEST_NEW_TASK = 7002;

    /** Asks every placed widget to redraw. Safe to call from any thread. */
    public static void requestUpdate(Context context) {
        if (context == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        AppWidgetManager manager = AppWidgetManager.getInstance(appContext);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(appContext, TaskWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        Intent intent = new Intent(appContext, TaskWidgetProvider.class);
        intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        appContext.sendBroadcast(intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        if (appWidgetIds == null || appWidgetIds.length == 0) {
            return;
        }
        final PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();
        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                RemoteViews views = buildViews(appContext);
                appWidgetManager.updateAppWidget(appWidgetIds, views);
            } catch (Exception e) {
                SafeLogger.e("TaskWidget", "Failed to refresh widget", e);
            } finally {
                pendingResult.finish();
            }
        });
    }

    private static RemoteViews buildViews(Context appContext) {
        Context localized = LocaleHelper.wrapContext(appContext);
        SettingsPreferences prefs = new SettingsPreferences(appContext);

        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        long start = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();

        SmartTaskDatabase db = SmartTaskDatabase.getInstance(appContext);
        int remaining = db.taskDao().countOpenTasksInRangeSync(start, end);
        TaskEntity next = remaining > 0 ? db.taskDao().getNextOpenTaskInRangeSync(start, end) : null;

        RemoteViews views = new RemoteViews(appContext.getPackageName(), R.layout.widget_today);
        views.setTextViewText(R.id.widget_title, localized.getString(R.string.widget_name));
        if (remaining == 0) {
            views.setTextViewText(R.id.widget_count, localized.getString(R.string.widget_empty));
            views.setViewVisibility(R.id.widget_next, View.GONE);
        } else {
            views.setTextViewText(R.id.widget_count, localized.getString(R.string.widget_count, remaining));
            // Respect the "hide titles" privacy setting: the home screen is just as visible as a notification.
            if (next != null && prefs.getShowReminderTitles()) {
                views.setTextViewText(R.id.widget_next, next.getTitle());
                views.setViewVisibility(R.id.widget_next, View.VISIBLE);
            } else {
                views.setViewVisibility(R.id.widget_next, View.GONE);
            }
        }
        views.setContentDescription(R.id.widget_add, localized.getString(R.string.widget_add));

        Intent openIntent = new Intent(appContext, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                appContext, REQUEST_OPEN_APP, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent newTaskIntent = new Intent(appContext, MainActivity.class);
        newTaskIntent.setAction(MainActivity.ACTION_NEW_TASK);
        newTaskIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        views.setOnClickPendingIntent(R.id.widget_add, PendingIntent.getActivity(
                appContext, REQUEST_NEW_TASK, newTaskIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return views;
    }
}

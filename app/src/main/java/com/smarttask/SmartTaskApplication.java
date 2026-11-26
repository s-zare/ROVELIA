package com.smarttask;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;

import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.notifications.NotificationHelper;
import com.smarttask.utils.AppExecutors;
import com.smarttask.utils.LocaleHelper;
import com.smarttask.utils.SettingsPreferences;
import com.smarttask.widget.TaskWidgetProvider;

/**
 * Application entry point for SmartTask.
 * Initializes global appearance preferences, per-app locale, notification channels,
 * and shared repository instances.
 */
public class SmartTaskApplication extends Application {

    private SettingsPreferences settingsPreferences;
    private TaskRepository taskRepository;
    private CategoryRepository categoryRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        settingsPreferences = new SettingsPreferences(this);
        applyConfiguredTheme();
        // Wallpaper-based colors are opt-in; the brand palette stays the default.
        DynamicColors.applyToActivitiesIfAvailable(this, new DynamicColorsOptions.Builder()
                .setPrecondition((activity, theme) -> settingsPreferences.isDynamicColorEnabled())
                .build());
        LocaleHelper.syncSavedLocale(this);

        taskRepository = new TaskRepository(this);
        categoryRepository = new CategoryRepository(this);

        AppExecutors.getInstance().diskIO().execute(() -> {
            SmartTaskDatabase db = SmartTaskDatabase.getInstance(this);
            SmartTaskDatabase.seedDefaultCategoriesIfNeeded(db.categoryDao());
        });

        NotificationHelper.createNotificationChannels(this);

        // Keep the home-screen widget in sync with anything that changes tasks while the app is alive.
        taskRepository.observeAllTasksWithDetails()
                .observeForever(tasks -> TaskWidgetProvider.requestUpdate(this));
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public TaskRepository getTaskRepository() {
        return taskRepository;
    }

    public CategoryRepository getCategoryRepository() {
        return categoryRepository;
    }

    public void applyConfiguredTheme() {
        AppCompatDelegate.setDefaultNightMode(settingsPreferences.getNightMode());
    }
}

package com.smarttask.utils;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.smarttask.SmartTaskApplication;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.presentation.calendar.CalendarViewModel;
import com.smarttask.presentation.dashboard.DashboardViewModel;
import com.smarttask.presentation.settings.SettingsViewModel;
import com.smarttask.presentation.statistics.StatisticsViewModel;
import com.smarttask.presentation.tasks.TaskEditorViewModel;
import com.smarttask.presentation.tasks.TasksViewModel;

/**
 * Constructor-injected ViewModelProvider.Factory for all SmartTask ViewModels.
 */
public class ViewModelFactory implements ViewModelProvider.Factory {

    private final Application application;
    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final SettingsPreferences settingsPreferences;

    public ViewModelFactory(@NonNull Application application) {
        this.application = application;
        if (application instanceof SmartTaskApplication) {
            SmartTaskApplication smartApp = (SmartTaskApplication) application;
            this.taskRepository = smartApp.getTaskRepository();
            this.categoryRepository = smartApp.getCategoryRepository();
            this.settingsPreferences = smartApp.getSettingsPreferences();
        } else {
            this.taskRepository = new TaskRepository(application);
            this.categoryRepository = new CategoryRepository(application);
            this.settingsPreferences = new SettingsPreferences(application);
        }
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(DashboardViewModel.class)) {
            return (T) new DashboardViewModel(taskRepository, categoryRepository, settingsPreferences);
        } else if (modelClass.isAssignableFrom(TasksViewModel.class)) {
            return (T) new TasksViewModel(taskRepository, categoryRepository);
        } else if (modelClass.isAssignableFrom(TaskEditorViewModel.class)) {
            return (T) new TaskEditorViewModel(taskRepository, categoryRepository, settingsPreferences);
        } else if (modelClass.isAssignableFrom(CalendarViewModel.class)) {
            return (T) new CalendarViewModel(taskRepository, settingsPreferences);
        } else if (modelClass.isAssignableFrom(StatisticsViewModel.class)) {
            return (T) new StatisticsViewModel(taskRepository, categoryRepository, settingsPreferences);
        } else if (modelClass.isAssignableFrom(SettingsViewModel.class)) {
            return (T) new SettingsViewModel(application, taskRepository, categoryRepository, settingsPreferences);
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}

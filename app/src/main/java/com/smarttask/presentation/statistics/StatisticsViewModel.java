package com.smarttask.presentation.statistics;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.ProductivityStats;
import com.smarttask.domain.usecase.ComputeStatisticsUseCase;
import com.smarttask.utils.SettingsPreferences;

import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel for StatisticsFragment, computing live productivity analytics from Room records.
 */
public class StatisticsViewModel extends ViewModel {

    private final SettingsPreferences settingsPreferences;
    private final MediatorLiveData<ProductivityStats> statsLiveData = new MediatorLiveData<>();

    private List<TaskWithDetails> latestTasks = Collections.emptyList();
    private List<CategoryEntity> latestCategories = Collections.emptyList();

    public StatisticsViewModel(@NonNull TaskRepository taskRepository,
                               @NonNull CategoryRepository categoryRepository,
                               @NonNull SettingsPreferences settingsPreferences) {
        this.settingsPreferences = settingsPreferences;

        statsLiveData.addSource(taskRepository.observeAllTasksWithDetails(), tasks -> {
            latestTasks = tasks == null ? Collections.emptyList() : tasks;
            recompute();
        });
        statsLiveData.addSource(categoryRepository.observeAllCategories(), categories -> {
            latestCategories = categories == null ? Collections.emptyList() : categories;
            recompute();
        });
    }

    public LiveData<ProductivityStats> observeStatistics() {
        return statsLiveData;
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public void recompute() {
        ProductivityStats stats = ComputeStatisticsUseCase.compute(
                latestTasks,
                latestCategories,
                System.currentTimeMillis(),
                ZoneId.systemDefault(),
                settingsPreferences.shouldUseJalaliCalendar(),
                settingsPreferences.isPersianLanguage()
        );
        statsLiveData.setValue(stats);
    }
}

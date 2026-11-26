package com.smarttask.presentation.tasks;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.usecase.SaveTaskUseCase;
import com.smarttask.utils.SettingsPreferences;

import java.util.List;
import com.smarttask.domain.model.RepeatSchedule;

/**
 * ViewModel backing TaskEditorDialogFragment for creating and editing tasks.
 */
public class TaskEditorViewModel extends ViewModel {

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final SettingsPreferences settingsPreferences;
    private final SaveTaskUseCase saveTaskUseCase;

    public TaskEditorViewModel(@NonNull TaskRepository taskRepository,
                               @NonNull CategoryRepository categoryRepository,
                               @NonNull SettingsPreferences settingsPreferences) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.settingsPreferences = settingsPreferences;
        this.saveTaskUseCase = new SaveTaskUseCase(taskRepository);
    }

    public LiveData<List<CategoryEntity>> observeCategories() {
        return categoryRepository.observeAllCategories();
    }

    public LiveData<TaskWithDetails> observeTaskById(long taskId) {
        return taskRepository.observeTaskWithDetailsById(taskId);
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public void saveTask(@NonNull TaskEntity draftTask, @Nullable List<String> tags,
                         @NonNull SaveTaskUseCase.Callback callback) {
        saveTask(draftTask, tags, RepeatSchedule.ONCE, callback);
    }

    public void saveTask(@NonNull TaskEntity draftTask,
                         @Nullable List<String> tags,
                         RepeatSchedule schedule, @NonNull SaveTaskUseCase.Callback callback) {
        saveTaskUseCase.executeAsync(draftTask, tags, schedule, callback);
    }
}

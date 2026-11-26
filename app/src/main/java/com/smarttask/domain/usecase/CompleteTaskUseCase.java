package com.smarttask.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.smarttask.data.repository.TaskRepository;

/**
 * Marks a task as completed or reopens a completed task (Undo), updating completion timestamps
 * and cancelling or restoring scheduled reminders.
 */
public class CompleteTaskUseCase {

    private final TaskRepository taskRepository;

    public CompleteTaskUseCase(@NonNull TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public void executeSync(long taskId, boolean completed) {
        if (taskId <= 0L) {
            return;
        }
        taskRepository.setTaskCompletedSync(taskId, completed);
    }

    public void executeAsync(long taskId, boolean completed, @Nullable Runnable onComplete) {
        taskRepository.getExecutors().diskIO().execute(() -> {
            executeSync(taskId, completed);
            if (onComplete != null) {
                taskRepository.getExecutors().mainThread().execute(onComplete);
            }
        });
    }
}

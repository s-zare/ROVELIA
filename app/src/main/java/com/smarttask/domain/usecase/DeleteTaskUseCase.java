package com.smarttask.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.smarttask.data.repository.TaskRepository;

/**
 * Deletes a task and cancels all associated reminders and notifications.
 */
public class DeleteTaskUseCase {

    private final TaskRepository taskRepository;

    public DeleteTaskUseCase(@NonNull TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public void executeSync(long taskId) {
        if (taskId <= 0L) {
            return;
        }
        taskRepository.deleteTaskSync(taskId);
    }

    public void executeAsync(long taskId, @Nullable Runnable onDeleted) {
        taskRepository.getExecutors().diskIO().execute(() -> {
            executeSync(taskId);
            if (onDeleted != null) {
                taskRepository.getExecutors().mainThread().execute(onDeleted);
            }
        });
    }
}

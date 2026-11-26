package com.smarttask.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.security.InputSanitizer;

import java.util.List;
import com.smarttask.domain.model.RepeatSchedule;

/**
 * Validates, sanitizes, and atomically saves a new or edited task alongside its tags and reminder.
 */
public class SaveTaskUseCase {

    public interface Callback {
        void onSaved(long taskId);
        void onValidationError(ValidationResult.ErrorType errorType);
    }

    private final TaskRepository taskRepository;

    public SaveTaskUseCase(@NonNull TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    public ValidationResult executeSync(@NonNull TaskEntity draftTask,
                                        @Nullable List<String> rawTags,
                                        @Nullable long[] outTaskId) {
        return executeSync(draftTask, rawTags, outTaskId, RepeatSchedule.ONCE);
    }

    private ValidationResult executeSync(TaskEntity draftTask, List<String> rawTags,
                                         long[] outTaskId, RepeatSchedule schedule) {
        if (schedule != RepeatSchedule.ONCE && draftTask.getDueDateTime() == null) {
            return ValidationResult.error(ValidationResult.ErrorType.INVALID_DEADLINE);
        }
        ValidationResult validation = TaskValidator.validateTaskInput(
                draftTask.getTitle(),
                draftTask.getDescription(),
                draftTask.getPriority(),
                draftTask.getStatus(),
                draftTask.getDueDateTime(),
                draftTask.isReminderEnabled(),
                draftTask.getReminderOffsetMinutes()
        );
        if (!validation.isValid()) {
            return validation;
        }

        String cleanTitle = InputSanitizer.sanitizeSingleLineBounded(
                draftTask.getTitle(),
                InputSanitizer.MAX_TITLE_LENGTH
        );
        String cleanDesc = InputSanitizer.sanitizeMultiLineBounded(
                draftTask.getDescription(),
                InputSanitizer.MAX_DESCRIPTION_LENGTH
        );
        draftTask.setTitle(cleanTitle);
        draftTask.setDescription(cleanDesc);

        long savedId = taskRepository.saveScheduleSync(draftTask, rawTags, schedule);
        if (outTaskId != null && outTaskId.length > 0) {
            outTaskId[0] = savedId;
        }
        return ValidationResult.success();
    }

    public void executeAsync(@NonNull TaskEntity draftTask,
                             @Nullable List<String> rawTags,
                             @Nullable Callback callback) {
        executeAsync(draftTask, rawTags, RepeatSchedule.ONCE, callback);
    }

    public void executeAsync(TaskEntity draftTask, List<String> rawTags, RepeatSchedule schedule, Callback callback) {
        taskRepository.getExecutors().diskIO().execute(() -> {
            long[] idHolder = new long[1];
            ValidationResult result;
            try {
                result = executeSync(draftTask, rawTags, idHolder, schedule);
            } catch (android.database.SQLException e) {
                if (callback != null) taskRepository.getExecutors().mainThread()
                        .execute(() -> callback.onValidationError(ValidationResult.ErrorType.STORAGE_ERROR));
                return;
            }
            if (callback != null) {
                taskRepository.getExecutors().mainThread().execute(() -> {
                    if (result.isValid()) {
                        callback.onSaved(idHolder[0]);
                    } else {
                        callback.onValidationError(result.getErrorType());
                    }
                });
            }
        });
    }
}

package com.smarttask.domain.usecase;

import androidx.annotation.Nullable;

import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.security.InputSanitizer;

/**
 * Pure domain validation rules for tasks and categories.
 */
public final class TaskValidator {

    private TaskValidator() {
    }

    public static ValidationResult validateTaskInput(@Nullable String rawTitle,
                                                     @Nullable String rawDescription,
                                                     int priorityLevel,
                                                     int statusCode,
                                                     @Nullable Long dueDateTimeMillis,
                                                     boolean reminderEnabled,
                                                     int reminderOffsetMinutes) {
        String sanitizedTitle = InputSanitizer.sanitizeText(rawTitle, false);
        if (sanitizedTitle.isEmpty()) {
            return ValidationResult.error(ValidationResult.ErrorType.EMPTY_TITLE);
        }
        if (sanitizedTitle.length() > InputSanitizer.MAX_TITLE_LENGTH) {
            return ValidationResult.error(ValidationResult.ErrorType.TITLE_TOO_LONG);
        }

        String sanitizedDescription = InputSanitizer.sanitizeText(rawDescription, true);
        if (sanitizedDescription.length() > InputSanitizer.MAX_DESCRIPTION_LENGTH) {
            return ValidationResult.error(ValidationResult.ErrorType.DESCRIPTION_TOO_LONG);
        }

        if (!TaskPriority.isValidLevel(priorityLevel)) {
            return ValidationResult.error(ValidationResult.ErrorType.INVALID_PRIORITY);
        }

        if (!TaskStatus.isValidStoredCode(statusCode)) {
            return ValidationResult.error(ValidationResult.ErrorType.INVALID_STATUS);
        }

        if (dueDateTimeMillis != null && dueDateTimeMillis <= 0L) {
            return ValidationResult.error(ValidationResult.ErrorType.INVALID_DEADLINE);
        }

        if (reminderEnabled) {
            if (dueDateTimeMillis == null) {
                return ValidationResult.error(ValidationResult.ErrorType.REMINDER_WITHOUT_DEADLINE);
            }
            if (reminderOffsetMinutes < 0) {
                return ValidationResult.error(ValidationResult.ErrorType.REMINDER_AFTER_DEADLINE);
            }
        }

        return ValidationResult.success();
    }

    public static ValidationResult validateCategoryName(@Nullable String rawCategoryName) {
        String cleaned = InputSanitizer.sanitizeText(rawCategoryName, false);
        if (cleaned.isEmpty()) {
            return ValidationResult.error(ValidationResult.ErrorType.EMPTY_CATEGORY_NAME);
        }
        if (cleaned.length() > InputSanitizer.MAX_CATEGORY_NAME_LENGTH) {
            return ValidationResult.error(ValidationResult.ErrorType.CATEGORY_NAME_TOO_LONG);
        }
        return ValidationResult.success();
    }
}

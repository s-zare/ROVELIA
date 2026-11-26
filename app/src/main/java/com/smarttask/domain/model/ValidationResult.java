package com.smarttask.domain.model;

/**
 * Represents the outcome of validating task or category input.
 */
public final class ValidationResult {

    public enum ErrorType {
        NONE,
        STORAGE_ERROR,
        EMPTY_TITLE,
        TITLE_TOO_LONG,
        DESCRIPTION_TOO_LONG,
        INVALID_PRIORITY,
        INVALID_STATUS,
        INVALID_DEADLINE,
        REMINDER_WITHOUT_DEADLINE,
        REMINDER_AFTER_DEADLINE,
        EMPTY_CATEGORY_NAME,
        CATEGORY_NAME_TOO_LONG
    }

    private final boolean valid;
    private final ErrorType errorType;

    private ValidationResult(boolean valid, ErrorType errorType) {
        this.valid = valid;
        this.errorType = errorType;
    }

    public static ValidationResult success() {
        return new ValidationResult(true, ErrorType.NONE);
    }

    public static ValidationResult error(ErrorType errorType) {
        return new ValidationResult(false, errorType == null ? ErrorType.EMPTY_TITLE : errorType);
    }

    public boolean isValid() {
        return valid;
    }

    public ErrorType getErrorType() {
        return errorType;
    }
}

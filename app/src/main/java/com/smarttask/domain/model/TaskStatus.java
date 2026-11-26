package com.smarttask.domain.model;

/**
 * Represents task lifecycle statuses.
 * Note: OVERDUE is dynamically evaluated at runtime by OverdueCalculator based on
 * the task's deadline and completion state, in addition to supporting explicit status queries.
 */
public enum TaskStatus {
    PENDING(0),
    IN_PROGRESS(1),
    COMPLETED(2),
    OVERDUE(3);

    private final int code;

    TaskStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static TaskStatus fromCode(int code) {
        for (TaskStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return PENDING;
    }

    public static boolean isValidStoredCode(int code) {
        return code >= 0 && code <= 3;
    }
}

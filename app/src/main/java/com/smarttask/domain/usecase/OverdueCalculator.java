package com.smarttask.domain.usecase;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.utils.DateTimeUtils;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Dynamically calculates whether a task is overdue using its deadline, all-day flag,
 * and completion state rather than relying solely on a manually stored status code.
 */
public final class OverdueCalculator {

    private OverdueCalculator() {
    }

    /**
     * Returns true if the task has a deadline that has elapsed relative to nowMillis
     * and the task is not completed.
     */
    public static boolean isTaskOverdue(TaskEntity task, long nowMillis, ZoneId zoneId) {
        if (task == null) {
            return false;
        }
        if (task.getStatus() == TaskStatus.COMPLETED.getCode() || task.getCompletedAt() != null) {
            return false;
        }
        Long dueMillis = task.getDueDateTime();
        if (dueMillis == null || dueMillis <= 0L) {
            return false;
        }
        if (task.isAllDay()) {
            LocalDate dueDate = DateTimeUtils.epochMillisToLocalDate(dueMillis, zoneId);
            long endOfDueDay = DateTimeUtils.endOfDayMillis(dueDate, zoneId);
            return nowMillis > endOfDueDay;
        }
        return nowMillis > dueMillis;
    }

    /**
     * Convenience overload using the system default timezone.
     */
    public static boolean isTaskOverdue(TaskEntity task, long nowMillis) {
        return isTaskOverdue(task, nowMillis, ZoneId.systemDefault());
    }

    /**
     * Resolves the effective TaskStatus for UI presentation and filtering.
     */
    public static TaskStatus resolveEffectiveStatus(TaskEntity task, long nowMillis, ZoneId zoneId) {
        if (task == null) {
            return TaskStatus.PENDING;
        }
        if (task.getStatus() == TaskStatus.COMPLETED.getCode() || task.getCompletedAt() != null) {
            return TaskStatus.COMPLETED;
        }
        if (isTaskOverdue(task, nowMillis, zoneId)) {
            return TaskStatus.OVERDUE;
        }
        if (task.getStatus() == TaskStatus.IN_PROGRESS.getCode()) {
            return TaskStatus.IN_PROGRESS;
        }
        return TaskStatus.PENDING;
    }
}

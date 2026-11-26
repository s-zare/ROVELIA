package com.smarttask.presentation.calendar;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable UI model representing a single cell in the monthly calendar grid.
 */
public final class CalendarDayModel {

    private final LocalDate gregorianDate;
    private final String displayDayText;
    private final boolean inCurrentMonth;
    private final boolean isToday;
    private final boolean isSelected;
    private final boolean hasActiveTasks;
    private final boolean hasCompletedTasks;
    private final boolean hasOverdueTasks;

    public CalendarDayModel(LocalDate gregorianDate,
                            String displayDayText,
                            boolean inCurrentMonth,
                            boolean isToday,
                            boolean isSelected,
                            boolean hasActiveTasks,
                            boolean hasCompletedTasks,
                            boolean hasOverdueTasks) {
        this.gregorianDate = gregorianDate;
        this.displayDayText = displayDayText;
        this.inCurrentMonth = inCurrentMonth;
        this.isToday = isToday;
        this.isSelected = isSelected;
        this.hasActiveTasks = hasActiveTasks;
        this.hasCompletedTasks = hasCompletedTasks;
        this.hasOverdueTasks = hasOverdueTasks;
    }

    public LocalDate getGregorianDate() {
        return gregorianDate;
    }

    public String getDisplayDayText() {
        return displayDayText;
    }

    public boolean isInCurrentMonth() {
        return inCurrentMonth;
    }

    public boolean isToday() {
        return isToday;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public boolean hasActiveTasks() {
        return hasActiveTasks;
    }

    public boolean hasCompletedTasks() {
        return hasCompletedTasks;
    }

    public boolean hasOverdueTasks() {
        return hasOverdueTasks;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CalendarDayModel)) return false;
        CalendarDayModel that = (CalendarDayModel) o;
        return inCurrentMonth == that.inCurrentMonth
                && isToday == that.isToday
                && isSelected == that.isSelected
                && hasActiveTasks == that.hasActiveTasks
                && hasCompletedTasks == that.hasCompletedTasks
                && hasOverdueTasks == that.hasOverdueTasks
                && Objects.equals(gregorianDate, that.gregorianDate)
                && Objects.equals(displayDayText, that.displayDayText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                gregorianDate,
                displayDayText,
                inCurrentMonth,
                isToday,
                isSelected,
                hasActiveTasks,
                hasCompletedTasks,
                hasOverdueTasks
        );
    }
}

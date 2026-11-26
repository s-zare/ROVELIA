package com.smarttask.presentation.calendar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.CompleteTaskUseCase;
import com.smarttask.domain.usecase.DeleteTaskUseCase;
import com.smarttask.domain.usecase.OverdueCalculator;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.SettingsPreferences;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ViewModel backing CalendarFragment.
 * Supports both Gregorian and Jalali (Solar Hijri) monthly grids, configurable first-day-of-week,
 * and daily task agenda filtering.
 */
public class CalendarViewModel extends ViewModel {

    public static final class CalendarUiState {
        public final String monthTitle;
        public final LocalDate selectedDate;
        public final List<CalendarDayModel> gridDays;
        public final List<TaskWithDetails> selectedDayTasks;

        public CalendarUiState(String monthTitle,
                               LocalDate selectedDate,
                               List<CalendarDayModel> gridDays,
                               List<TaskWithDetails> selectedDayTasks) {
            this.monthTitle = monthTitle;
            this.selectedDate = selectedDate;
            this.gridDays = gridDays;
            this.selectedDayTasks = selectedDayTasks;
        }
    }

    private final TaskRepository taskRepository;
    private final SettingsPreferences settingsPreferences;
    private final CompleteTaskUseCase completeTaskUseCase;
    private final DeleteTaskUseCase deleteTaskUseCase;

    private final MutableLiveData<LocalDate> visibleMonthAnchor = new MutableLiveData<>(LocalDate.now());
    private final MutableLiveData<LocalDate> selectedDateLiveData = new MutableLiveData<>(LocalDate.now());
    private final MediatorLiveData<CalendarUiState> uiStateLiveData = new MediatorLiveData<>();

    private List<TaskWithDetails> latestTasks = Collections.emptyList();

    public CalendarViewModel(@NonNull TaskRepository taskRepository,
                             @NonNull SettingsPreferences settingsPreferences) {
        this.taskRepository = taskRepository;
        this.settingsPreferences = settingsPreferences;
        this.completeTaskUseCase = new CompleteTaskUseCase(taskRepository);
        this.deleteTaskUseCase = new DeleteTaskUseCase(taskRepository);

        uiStateLiveData.addSource(taskRepository.observeAllTasksWithDetails(), tasks -> {
            latestTasks = tasks == null ? Collections.emptyList() : tasks;
            rebuildCalendarState();
        });
        uiStateLiveData.addSource(visibleMonthAnchor, anchor -> rebuildCalendarState());
        uiStateLiveData.addSource(selectedDateLiveData, selected -> rebuildCalendarState());
    }

    public LiveData<CalendarUiState> observeCalendarState() {
        return uiStateLiveData;
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public LocalDate getSelectedDate() {
        LocalDate val = selectedDateLiveData.getValue();
        return val != null ? val : LocalDate.now();
    }

    public void selectDate(@NonNull LocalDate date) {
        selectedDateLiveData.setValue(date);
        visibleMonthAnchor.setValue(date);
    }

    public void jumpToToday() {
        LocalDate today = LocalDate.now();
        selectedDateLiveData.setValue(today);
        visibleMonthAnchor.setValue(today);
    }

    public void navigateMonth(int deltaMonths) {
        LocalDate currentAnchor = visibleMonthAnchor.getValue();
        if (currentAnchor == null) {
            currentAnchor = LocalDate.now();
        }
        boolean useJalali = settingsPreferences.shouldUseJalaliCalendar();
        if (useJalali) {
            JalaliCalendarUtils.JalaliDate jd = JalaliCalendarUtils.gregorianToJalali(currentAnchor);
            int totalMonths = (jd.getYear() * 12) + (jd.getMonth() - 1) + deltaMonths;
            int targetYear = totalMonths / 12;
            int targetMonth = (totalMonths % 12) + 1;
            if (targetMonth <= 0) {
                targetMonth += 12;
                targetYear -= 1;
            }
            LocalDate nextAnchor = JalaliCalendarUtils.jalaliToGregorian(targetYear, targetMonth, 1);
            visibleMonthAnchor.setValue(nextAnchor);
        } else {
            visibleMonthAnchor.setValue(currentAnchor.withDayOfMonth(1).plusMonths(deltaMonths));
        }
    }

    public void refreshForPreferenceChanges() {
        rebuildCalendarState();
    }

    public void toggleTaskCompletion(long taskId, boolean completed, @Nullable Runnable onComplete) {
        completeTaskUseCase.executeAsync(taskId, completed, onComplete);
    }

    public void deleteTask(long taskId, @Nullable Runnable onDeleted) {
        deleteTaskUseCase.executeAsync(taskId, onDeleted);
    }

    private void rebuildCalendarState() {
        LocalDate anchor = visibleMonthAnchor.getValue() != null ? visibleMonthAnchor.getValue() : LocalDate.now();
        LocalDate selected = selectedDateLiveData.getValue() != null ? selectedDateLiveData.getValue() : LocalDate.now();
        LocalDate today = LocalDate.now();
        ZoneId zoneId = ZoneId.systemDefault();
        long nowMillis = System.currentTimeMillis();

        boolean useJalali = settingsPreferences.shouldUseJalaliCalendar();
        boolean isPersian = settingsPreferences.isPersianLanguage();
        DayOfWeek firstDayOfWeek = settingsPreferences.getFirstDayOfWeek();

        // Group tasks by LocalDate
        Map<LocalDate, List<TaskWithDetails>> tasksByDate = new HashMap<>();
        for (TaskWithDetails item : latestTasks) {
            TaskEntity t = item.getTask();
            if (t == null || t.getDueDateTime() == null || t.getDueDateTime() <= 0L) {
                continue;
            }
            LocalDate dueDay = DateTimeUtils.epochMillisToLocalDate(t.getDueDateTime(), zoneId);
            tasksByDate.computeIfAbsent(dueDay, k -> new ArrayList<>()).add(item);
        }

        LocalDate firstDayOfDisplayedMonth;
        int currentJalaliYear = 0;
        int currentJalaliMonth = 0;

        if (useJalali) {
            JalaliCalendarUtils.JalaliDate anchorJalali = JalaliCalendarUtils.gregorianToJalali(anchor);
            currentJalaliYear = anchorJalali.getYear();
            currentJalaliMonth = anchorJalali.getMonth();
            firstDayOfDisplayedMonth = JalaliCalendarUtils.jalaliToGregorian(currentJalaliYear, currentJalaliMonth, 1);
        } else {
            firstDayOfDisplayedMonth = anchor.withDayOfMonth(1);
        }

        int offsetFromWeekStart = (firstDayOfDisplayedMonth.getDayOfWeek().getValue() - firstDayOfWeek.getValue() + 7) % 7;
        LocalDate gridStartDate = firstDayOfDisplayedMonth.minusDays(offsetFromWeekStart);

        List<CalendarDayModel> grid = new ArrayList<>(42);
        for (int i = 0; i < 42; i++) {
            LocalDate cellDate = gridStartDate.plusDays(i);
            boolean inMonth;
            String dayNumberText;

            if (useJalali) {
                JalaliCalendarUtils.JalaliDate cellJalali = JalaliCalendarUtils.gregorianToJalali(cellDate);
                inMonth = (cellJalali.getYear() == currentJalaliYear && cellJalali.getMonth() == currentJalaliMonth);
                dayNumberText = JalaliCalendarUtils.formatDigits(String.valueOf(cellJalali.getDay()), isPersian);
            } else {
                inMonth = (cellDate.getYear() == firstDayOfDisplayedMonth.getYear()
                        && cellDate.getMonth() == firstDayOfDisplayedMonth.getMonth());
                dayNumberText = JalaliCalendarUtils.formatDigits(String.valueOf(cellDate.getDayOfMonth()), isPersian);
            }

            List<TaskWithDetails> dayTasks = tasksByDate.getOrDefault(cellDate, Collections.emptyList());
            boolean hasActive = false;
            boolean hasCompleted = false;
            boolean hasOverdue = false;
            for (TaskWithDetails td : dayTasks) {
                TaskStatus st = OverdueCalculator.resolveEffectiveStatus(td.getTask(), nowMillis, zoneId);
                if (st == TaskStatus.COMPLETED) {
                    hasCompleted = true;
                } else if (st == TaskStatus.OVERDUE) {
                    hasOverdue = true;
                } else {
                    hasActive = true;
                }
            }

            grid.add(new CalendarDayModel(
                    cellDate,
                    dayNumberText,
                    inMonth,
                    cellDate.equals(today),
                    cellDate.equals(selected),
                    hasActive,
                    hasCompleted,
                    hasOverdue
            ));
        }

        String monthHeader = DateTimeUtils.formatMonthYearHeader(firstDayOfDisplayedMonth, useJalali, isPersian);
        List<TaskWithDetails> selectedDayTasks = new ArrayList<>(tasksByDate.getOrDefault(selected, Collections.emptyList()));
        selectedDayTasks.sort((a, b) -> Integer.compare(b.getTask().getPriority(), a.getTask().getPriority()));

        uiStateLiveData.setValue(new CalendarUiState(monthHeader, selected, grid, selectedDayTasks));
    }
}

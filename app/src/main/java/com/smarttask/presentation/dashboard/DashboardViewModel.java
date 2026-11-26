package com.smarttask.presentation.dashboard;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.CompleteTaskUseCase;
import com.smarttask.domain.usecase.DeleteTaskUseCase;
import com.smarttask.domain.usecase.OverdueCalculator;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.SettingsPreferences;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ViewModel backing DashboardFragment, deriving live task counters and prioritized sections
 * directly from Room SQLite LiveData.
 */
public class DashboardViewModel extends ViewModel {

    public static final class DashboardState {
        public final int totalCount;
        public final int completedCount;
        public final int pendingCount;
        public final int overdueCount;
        public final float completionPercentage;
        public final List<TaskWithDetails> todayTasks;
        public final List<TaskWithDetails> highPriorityTasks;
        public final List<TaskWithDetails> upcomingTasks;

        public DashboardState(int totalCount,
                              int completedCount,
                              int pendingCount,
                              int overdueCount,
                              float completionPercentage,
                              List<TaskWithDetails> todayTasks,
                              List<TaskWithDetails> highPriorityTasks,
                              List<TaskWithDetails> upcomingTasks) {
            this.totalCount = totalCount;
            this.completedCount = completedCount;
            this.pendingCount = pendingCount;
            this.overdueCount = overdueCount;
            this.completionPercentage = completionPercentage;
            this.todayTasks = todayTasks;
            this.highPriorityTasks = highPriorityTasks;
            this.upcomingTasks = upcomingTasks;
        }
    }

    private final TaskRepository taskRepository;
    private final SettingsPreferences settingsPreferences;
    private final CompleteTaskUseCase completeTaskUseCase;
    private final DeleteTaskUseCase deleteTaskUseCase;
    private final MediatorLiveData<DashboardState> dashboardStateLiveData = new MediatorLiveData<>();

    public DashboardViewModel(@NonNull TaskRepository taskRepository,
                              @NonNull CategoryRepository categoryRepository,
                              @NonNull SettingsPreferences settingsPreferences) {
        this.taskRepository = taskRepository;
        this.settingsPreferences = settingsPreferences;
        this.completeTaskUseCase = new CompleteTaskUseCase(taskRepository);
        this.deleteTaskUseCase = new DeleteTaskUseCase(taskRepository);

        dashboardStateLiveData.addSource(taskRepository.observeAllTasksWithDetails(), this::computeDashboardState);
    }

    private LocalDate selectedDay = LocalDate.now();
    private List<TaskWithDetails> cachedTasks;
    private boolean followToday = true;

    public LocalDate getSelectedDay() { return selectedDay; }

    public void selectDay(LocalDate day) {
        selectedDay = day;
        followToday = day.equals(LocalDate.now());
        computeDashboardState(cachedTasks);
    }

    public void refreshClock() {
        if (followToday) selectedDay = LocalDate.now();
        computeDashboardState(cachedTasks);
    }

    public void moveToTomorrow(long id, TaskRepository.Callback<Boolean> callback) {
        taskRepository.moveToTomorrow(id, callback);
    }

    public LiveData<DashboardState> observeDashboardState() {
        return dashboardStateLiveData;
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public void toggleTaskCompletion(long taskId, boolean completed, @Nullable Runnable onComplete) {
        completeTaskUseCase.executeAsync(taskId, completed, onComplete);
    }

    public void deleteTask(long taskId, @Nullable Runnable onDeleted) {
        deleteTaskUseCase.executeAsync(taskId, onDeleted);
    }

    private void computeDashboardState(@Nullable List<TaskWithDetails> allTasks) {
        cachedTasks = allTasks;
        if (allTasks == null || allTasks.isEmpty()) {
            dashboardStateLiveData.setValue(new DashboardState(
                    0, 0, 0, 0, 0f,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyList()
            ));
            return;
        }

        long now = System.currentTimeMillis();
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate today = DateTimeUtils.epochMillisToLocalDate(now, zoneId);
        long agendaStart = DateTimeUtils.startOfDayMillis(selectedDay, zoneId);
        long agendaEnd = DateTimeUtils.startOfDayMillis(selectedDay.plusDays(1), zoneId);
        long endOfToday = DateTimeUtils.endOfDayMillis(today, zoneId);

        int total = allTasks.size();
        int completed = 0;
        int pending = 0;
        int overdue = 0;

        List<TaskWithDetails> todayList = new ArrayList<>();
        List<TaskWithDetails> highPriorityList = new ArrayList<>();
        List<TaskWithDetails> upcomingList = new ArrayList<>();

        for (TaskWithDetails item : allTasks) {
            TaskEntity task = item.getTask();
            if (task == null) continue;

            TaskStatus effective = OverdueCalculator.resolveEffectiveStatus(task, now, zoneId);
            switch (effective) {
                case COMPLETED:
                    completed++;
                    break;
                case OVERDUE:
                    overdue++;
                    pending++;
                    break;
                case IN_PROGRESS:
                case PENDING:
                default:
                    pending++;
                    break;
            }

            Long due = task.getDueDateTime();
            if (due != null && due >= agendaStart && due < agendaEnd) {
                todayList.add(item);
            }

            if (effective != TaskStatus.COMPLETED) {
                if (task.getPriority() >= TaskPriority.HIGH.getLevel()) {
                    highPriorityList.add(item);
                }
                if (due != null && due > endOfToday) {
                    upcomingList.add(item);
                }
            }
        }

        todayList.sort(java.util.Comparator
                .comparing((TaskWithDetails t) -> !t.getTask().isAllDay())
                .thenComparingLong(t -> t.getTask().getDueDateTime()));
        upcomingList.sort((a, b) -> {
            Long da = a.getTask().getDueDateTime();
            Long db = b.getTask().getDueDateTime();
            if (da == null || db == null) return 0;
            return Long.compare(da, db);
        });

        float pct = total > 0 ? (completed * 100f) / total : 0f;
        dashboardStateLiveData.setValue(new DashboardState(
                total,
                completed,
                pending,
                overdue,
                pct,
                todayList,
                highPriorityList,
                upcomingList
        ));
    }
}

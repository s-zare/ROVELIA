package com.smarttask.presentation.tasks;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskFilter;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskSortOption;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.CompleteTaskUseCase;
import com.smarttask.domain.usecase.DeleteTaskUseCase;
import com.smarttask.domain.usecase.OverdueCalculator;
import com.smarttask.utils.DateTimeUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * ViewModel for the Tasks discovery screen.
 * Combines search (title, description, tags), category filter, priority filter,
 * status filter (including dynamic overdue and due-today), and multi-criteria sorting.
 */
public class TasksViewModel extends ViewModel {

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final CompleteTaskUseCase completeTaskUseCase;
    private final DeleteTaskUseCase deleteTaskUseCase;

    private final MutableLiveData<TaskFilter> filterLiveData = new MutableLiveData<>(TaskFilter.defaultFilter());
    private final MediatorLiveData<List<TaskWithDetails>> filteredTasksLiveData = new MediatorLiveData<>();
    private List<TaskWithDetails> latestRawTasks = Collections.emptyList();

    public TasksViewModel(@NonNull TaskRepository taskRepository,
                          @NonNull CategoryRepository categoryRepository) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.completeTaskUseCase = new CompleteTaskUseCase(taskRepository);
        this.deleteTaskUseCase = new DeleteTaskUseCase(taskRepository);

        LiveData<List<TaskWithDetails>> dbTasks = taskRepository.observeAllTasksWithDetails();
        filteredTasksLiveData.addSource(dbTasks, tasks -> {
            latestRawTasks = tasks == null ? Collections.emptyList() : tasks;
            recomputeFilteredTasks();
        });
        filteredTasksLiveData.addSource(filterLiveData, filter -> recomputeFilteredTasks());
    }

    public LiveData<List<TaskWithDetails>> observeFilteredTasks() {
        return filteredTasksLiveData;
    }

    public LiveData<List<CategoryEntity>> observeCategories() {
        return categoryRepository.observeAllCategories();
    }

    public LiveData<TaskFilter> observeFilter() {
        return filterLiveData;
    }

    public TaskFilter getCurrentFilter() {
        TaskFilter f = filterLiveData.getValue();
        return f != null ? f : TaskFilter.defaultFilter();
    }

    public void setSearchQuery(String query) {
        TaskFilter next = getCurrentFilter().withSearchQuery(query);
        if (!next.equals(filterLiveData.getValue())) {
            filterLiveData.setValue(next);
        }
    }

    public void setCategoryFilter(@Nullable Long categoryId) {
        TaskFilter next = getCurrentFilter().withCategoryId(categoryId);
        if (!next.equals(filterLiveData.getValue())) {
            filterLiveData.setValue(next);
        }
    }

    public void setPriorityFilter(@Nullable TaskPriority priority) {
        TaskFilter next = getCurrentFilter().withPriority(priority);
        if (!next.equals(filterLiveData.getValue())) {
            filterLiveData.setValue(next);
        }
    }

    public void setStatusFilter(TaskFilter.StatusFilter statusFilter) {
        TaskFilter next = getCurrentFilter().withStatusFilter(statusFilter);
        if (!next.equals(filterLiveData.getValue())) {
            filterLiveData.setValue(next);
        }
    }

    public void setSortOption(TaskSortOption sortOption) {
        TaskFilter next = getCurrentFilter().withSortOption(sortOption);
        if (!next.equals(filterLiveData.getValue())) {
            filterLiveData.setValue(next);
        }
    }

    public void clearAllFilters() {
        TaskSortOption currentSort = getCurrentFilter().getSortOption();
        filterLiveData.setValue(TaskFilter.defaultFilter().withSortOption(currentSort));
    }

    public void toggleTaskCompletion(long taskId, boolean completed, @Nullable Runnable onComplete) {
        completeTaskUseCase.executeAsync(taskId, completed, onComplete);
    }

    public void deleteTask(long taskId, @Nullable Runnable onDeleted) {
        deleteTaskUseCase.executeAsync(taskId, onDeleted);
    }

    private void recomputeFilteredTasks() {
        TaskFilter filter = getCurrentFilter();
        List<TaskWithDetails> result = applyFilterAndSort(
                latestRawTasks,
                filter,
                System.currentTimeMillis(),
                ZoneId.systemDefault()
        );
        filteredTasksLiveData.setValue(result);
    }

    public static List<TaskWithDetails> applyFilterAndSort(List<TaskWithDetails> source,
                                                           TaskFilter filter,
                                                           long nowMillis,
                                                           ZoneId zoneId) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        String queryLower = filter.getSearchQuery().toLowerCase(Locale.ROOT);
        String tagFilterLower = filter.getTagQuery().toLowerCase(Locale.ROOT);

        LocalDate today = DateTimeUtils.epochMillisToLocalDate(nowMillis, zoneId);
        long startOfToday = DateTimeUtils.startOfDayMillis(today, zoneId);
        long endOfToday = DateTimeUtils.endOfDayMillis(today, zoneId);

        List<TaskWithDetails> matched = new ArrayList<>();
        for (TaskWithDetails item : source) {
            TaskEntity task = item.getTask();
            if (task == null) {
                continue;
            }

            // 1. Category filter
            if (filter.getCategoryId() != null) {
                if (task.getCategoryId() == null || !filter.getCategoryId().equals(task.getCategoryId())) {
                    continue;
                }
            }

            // 2. Priority filter
            if (filter.getPriority() != null) {
                if (task.getPriority() != filter.getPriority().getLevel()) {
                    continue;
                }
            }

            // 3. Status filter
            TaskStatus effectiveStatus = OverdueCalculator.resolveEffectiveStatus(task, nowMillis, zoneId);
            switch (filter.getStatusFilter()) {
                case COMPLETED:
                    if (effectiveStatus != TaskStatus.COMPLETED) continue;
                    break;
                case OVERDUE:
                    if (effectiveStatus != TaskStatus.OVERDUE) continue;
                    break;
                case IN_PROGRESS:
                    if (effectiveStatus != TaskStatus.IN_PROGRESS) continue;
                    break;
                case PENDING:
                    if (effectiveStatus != TaskStatus.PENDING) continue;
                    break;
                case DUE_TODAY:
                    Long due = task.getDueDateTime();
                    if (due == null || due < startOfToday || due > endOfToday) continue;
                    break;
                case ALL:
                default:
                    break;
            }

            // 4. Dedicated tag filter
            if (!tagFilterLower.isEmpty()) {
                boolean hasTag = false;
                for (TagEntity tag : item.getTags()) {
                    if (tag.getName().toLowerCase(Locale.ROOT).contains(tagFilterLower)) {
                        hasTag = true;
                        break;
                    }
                }
                if (!hasTag) continue;
            }

            // 5. Search query across title, description, category name, and tags (supports Persian & English)
            if (!queryLower.isEmpty()) {
                String cleanQuery = queryLower.startsWith("#") ? queryLower.substring(1).trim() : queryLower;
                boolean titleMatch = task.getTitle().toLowerCase(Locale.ROOT).contains(cleanQuery);
                boolean descMatch = task.getDescription().toLowerCase(Locale.ROOT).contains(cleanQuery);
                boolean catMatch = item.getCategory() != null
                        && item.getCategory().getName().toLowerCase(Locale.ROOT).contains(cleanQuery);
                boolean tagMatch = false;
                for (TagEntity tag : item.getTags()) {
                    if (tag.getName().toLowerCase(Locale.ROOT).contains(cleanQuery)) {
                        tagMatch = true;
                        break;
                    }
                }
                if (!titleMatch && !descMatch && !catMatch && !tagMatch) {
                    continue;
                }
            }

            matched.add(item);
        }

        // 6. Sorting
        Comparator<TaskWithDetails> comparator;
        switch (filter.getSortOption()) {
            case DUE_DATE_ASC:
                comparator = (a, b) -> {
                    Long da = a.getTask().getDueDateTime();
                    Long db = b.getTask().getDueDateTime();
                    if (da == null && db == null) {
                        return Integer.compare(b.getTask().getPriority(), a.getTask().getPriority());
                    }
                    if (da == null) return 1;
                    if (db == null) return -1;
                    int cmp = Long.compare(da, db);
                    return cmp != 0 ? cmp : Integer.compare(b.getTask().getPriority(), a.getTask().getPriority());
                };
                break;
            case CREATED_DESC:
                comparator = (a, b) -> Long.compare(b.getTask().getCreatedAt(), a.getTask().getCreatedAt());
                break;
            case ALPHABETICAL_ASC:
                comparator = (a, b) -> a.getTask().getTitle().compareToIgnoreCase(b.getTask().getTitle());
                break;
            case PRIORITY_DESC:
            default:
                comparator = (a, b) -> {
                    int pCmp = Integer.compare(b.getTask().getPriority(), a.getTask().getPriority());
                    if (pCmp != 0) return pCmp;
                    Long da = a.getTask().getDueDateTime();
                    Long db = b.getTask().getDueDateTime();
                    if (da != null && db != null) return Long.compare(da, db);
                    if (da != null) return -1;
                    if (db != null) return 1;
                    return Long.compare(b.getTask().getCreatedAt(), a.getTask().getCreatedAt());
                };
                break;
        }
        matched.sort(comparator);
        return matched;
    }
}

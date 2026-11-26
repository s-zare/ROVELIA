package com.smarttask.unit;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.domain.model.ProductivityStats;
import com.smarttask.domain.model.TaskFilter;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskSortOption;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.ComputeStatisticsUseCase;
import com.smarttask.presentation.tasks.TasksViewModel;

import org.junit.Test;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Pure JVM unit tests for task filtering, bilingual search, sorting, and statistics calculations.
 */
public class FilteringSortingAndStatsUnitTest {

    private static TaskWithDetails makeTask(long id,
                                            String title,
                                            int priority,
                                            int status,
                                            Long dueMillis,
                                            Long completedAt,
                                            String tag) {
        TaskEntity entity = new TaskEntity(
                id, title, "Description for " + title, 1L,
                priority, status, dueMillis, false,
                1_700_000_000_000L + id, 1_700_000_000_000L + id,
                completedAt, false, 15
        );
        TaskWithDetails details = new TaskWithDetails();
        details.setTask(entity);
        details.setCategory(new CategoryEntity(1L, CategoryEntity.KEY_EDUCATION, "Education", "#1F639B", "ic", true));
        if (tag != null) {
            details.setTags(Collections.singletonList(new TagEntity(id, tag)));
        }
        return details;
    }

    @Test
    public void applyFilterAndSort_sortsByPriorityAndFiltersByPersianSearchAndStatus() {
        long now = 1_700_050_000_000L;
        ZoneId utc = ZoneId.of("UTC");

        TaskWithDetails lowTask = makeTask(1L, "Read chapter 1", TaskPriority.LOW.getLevel(), TaskStatus.PENDING.getCode(), now + 100_000L, null, "book");
        TaskWithDetails urgentPersian = makeTask(2L, "تحویل پروژه پایانی", TaskPriority.URGENT.getLevel(), TaskStatus.PENDING.getCode(), now - 50_000L, null, "دانشگاه");
        TaskWithDetails completedHigh = makeTask(3L, "Submit lab", TaskPriority.HIGH.getLevel(), TaskStatus.COMPLETED.getCode(), now - 10_000L, now - 5_000L, "lab");

        List<TaskWithDetails> source = Arrays.asList(lowTask, urgentPersian, completedHigh);

        // Default priority sort puts URGENT first, then HIGH, then LOW
        List<TaskWithDetails> sorted = TasksViewModel.applyFilterAndSort(source, TaskFilter.defaultFilter(), now, utc);
        assertEquals(3, sorted.size());
        assertEquals(2L, sorted.get(0).getTask().getId());
        assertEquals(3L, sorted.get(1).getTask().getId());
        assertEquals(1L, sorted.get(2).getTask().getId());

        // Filter by OVERDUE status (only task 2 is overdue because task 3 is completed)
        TaskFilter overdueFilter = TaskFilter.defaultFilter().withStatusFilter(TaskFilter.StatusFilter.OVERDUE);
        List<TaskWithDetails> overdueResult = TasksViewModel.applyFilterAndSort(source, overdueFilter, now, utc);
        assertEquals(1, overdueResult.size());
        assertEquals(2L, overdueResult.get(0).getTask().getId());

        // Search by Persian tag "#دانشگاه"
        TaskFilter persianSearch = TaskFilter.defaultFilter().withSearchQuery("#دانشگاه");
        List<TaskWithDetails> searchResult = TasksViewModel.applyFilterAndSort(source, persianSearch, now, utc);
        assertEquals(1, searchResult.size());
        assertEquals("تحویل پروژه پایانی", searchResult.get(0).getTask().getTitle());

        // Alphabetical sort
        TaskFilter alphaFilter = TaskFilter.defaultFilter().withSortOption(TaskSortOption.ALPHABETICAL_ASC);
        List<TaskWithDetails> alphaResult = TasksViewModel.applyFilterAndSort(source, alphaFilter, now, utc);
        assertEquals("Read chapter 1", alphaResult.get(0).getTask().getTitle());
    }

    @Test
    public void computeStatistics_calculatesExactCountsAndPercentages() {
        long now = 1_700_050_000_000L;
        ZoneId utc = ZoneId.of("UTC");

        TaskWithDetails t1 = makeTask(1L, "T1", TaskPriority.URGENT.getLevel(), TaskStatus.COMPLETED.getCode(), now, now, null);
        TaskWithDetails t2 = makeTask(2L, "T2", TaskPriority.HIGH.getLevel(), TaskStatus.COMPLETED.getCode(), now, now, null);
        TaskWithDetails t3 = makeTask(3L, "T3", TaskPriority.MEDIUM.getLevel(), TaskStatus.PENDING.getCode(), now - 20_000L, null, null);
        TaskWithDetails t4 = makeTask(4L, "T4", TaskPriority.LOW.getLevel(), TaskStatus.PENDING.getCode(), now + 90_000L, null, null);

        ProductivityStats stats = ComputeStatisticsUseCase.compute(
                Arrays.asList(t1, t2, t3, t4),
                Collections.singletonList(new CategoryEntity(1L, CategoryEntity.KEY_EDUCATION, "Education", "#1F639B", "ic", true)),
                now,
                utc,
                true,
                true
        );

        assertEquals(4, stats.getTotalTasks());
        assertEquals(2, stats.getCompletedTasks());
        assertEquals(1, stats.getOverdueTasks());
        assertEquals(1, stats.getPendingTasks());
        assertEquals(50.0f, stats.getCompletionPercentage(), 0.01f);
        assertEquals(7, stats.getDailyPoints().size());
        assertEquals(4, stats.getWeeklyPoints().size());
        assertEquals(6, stats.getMonthlyPoints().size());
    }
}

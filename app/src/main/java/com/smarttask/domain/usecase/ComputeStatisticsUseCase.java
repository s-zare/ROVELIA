package com.smarttask.domain.usecase;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.domain.model.ProductivityStats;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.JalaliCalendarUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Computes real productivity statistics from persisted task and category records.
 * Never produces dummy or hardcoded numbers.
 */
public final class ComputeStatisticsUseCase {

    private ComputeStatisticsUseCase() {
    }

    public static ProductivityStats compute(List<TaskWithDetails> tasks,
                                            List<CategoryEntity> categories,
                                            long nowMillis,
                                            ZoneId zoneId,
                                            boolean useJalali,
                                            boolean isPersianLanguage) {
        if (tasks == null) {
            tasks = Collections.emptyList();
        }
        if (categories == null) {
            categories = Collections.emptyList();
        }

        int total = tasks.size();
        int completed = 0;
        int pending = 0;
        int inProgress = 0;
        int overdue = 0;

        Map<TaskPriority, Integer> priorityCounts = new EnumMap<>(TaskPriority.class);
        priorityCounts.put(TaskPriority.URGENT, 0);
        priorityCounts.put(TaskPriority.HIGH, 0);
        priorityCounts.put(TaskPriority.MEDIUM, 0);
        priorityCounts.put(TaskPriority.LOW, 0);

        Map<Long, Integer> countByCategoryId = new HashMap<>();
        int uncategorizedCount = 0;

        for (TaskWithDetails item : tasks) {
            TaskEntity task = item.getTask();
            if (task == null) {
                continue;
            }
            TaskStatus effectiveStatus = OverdueCalculator.resolveEffectiveStatus(task, nowMillis, zoneId);
            switch (effectiveStatus) {
                case COMPLETED:
                    completed++;
                    break;
                case OVERDUE:
                    overdue++;
                    break;
                case IN_PROGRESS:
                    inProgress++;
                    break;
                case PENDING:
                default:
                    pending++;
                    break;
            }

            TaskPriority priority = TaskPriority.fromLevel(task.getPriority());
            priorityCounts.put(priority, priorityCounts.getOrDefault(priority, 0) + 1);

            Long catId = task.getCategoryId();
            if (catId != null) {
                countByCategoryId.put(catId, countByCategoryId.getOrDefault(catId, 0) + 1);
            } else {
                uncategorizedCount++;
            }
        }

        float completionPercentage = total > 0 ? (completed * 100f) / total : 0f;

        LocalDate today = DateTimeUtils.epochMillisToLocalDate(nowMillis, zoneId);

        // 1. Daily points (last 7 days inclusive of today)
        List<ProductivityStats.BarPoint> dailyPoints = new ArrayList<>(7);
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long start = DateTimeUtils.startOfDayMillis(day, zoneId);
            long end = DateTimeUtils.endOfDayMillis(day, zoneId);
            int dayCompleted = 0;
            int dayCreated = 0;
            for (TaskWithDetails item : tasks) {
                TaskEntity t = item.getTask();
                if (t == null) continue;
                if (t.getCreatedAt() >= start && t.getCreatedAt() <= end) {
                    dayCreated++;
                }
                Long compAt = t.getCompletedAt();
                if (compAt != null && compAt >= start && compAt <= end) {
                    dayCompleted++;
                }
            }
            String label = DateTimeUtils.getWeekdayName(day.getDayOfWeek(), isPersianLanguage);
            dailyPoints.add(new ProductivityStats.BarPoint(label, dayCompleted, dayCreated));
        }

        // 2. Weekly points (last 4 7-day windows)
        List<ProductivityStats.BarPoint> weeklyPoints = new ArrayList<>(4);
        for (int w = 3; w >= 0; w--) {
            LocalDate windowEndDay = today.minusDays(w * 7L);
            LocalDate windowStartDay = windowEndDay.minusDays(6L);
            long start = DateTimeUtils.startOfDayMillis(windowStartDay, zoneId);
            long end = DateTimeUtils.endOfDayMillis(windowEndDay, zoneId);
            int weekCompleted = 0;
            int weekCreated = 0;
            for (TaskWithDetails item : tasks) {
                TaskEntity t = item.getTask();
                if (t == null) continue;
                if (t.getCreatedAt() >= start && t.getCreatedAt() <= end) {
                    weekCreated++;
                }
                Long compAt = t.getCompletedAt();
                if (compAt != null && compAt >= start && compAt <= end) {
                    weekCompleted++;
                }
            }
            String weekLabel = isPersianLanguage
                    ? JalaliCalendarUtils.formatDigits("هفته " + (4 - w), true)
                    : "W" + (4 - w);
            weeklyPoints.add(new ProductivityStats.BarPoint(weekLabel, weekCompleted, weekCreated));
        }

        // 3. Monthly points (last 6 30-day / calendar periods)
        List<ProductivityStats.BarPoint> monthlyPoints = new ArrayList<>(6);
        DateTimeFormatter gregMonthFmt = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
        for (int m = 5; m >= 0; m--) {
            LocalDate monthRef = today.minusMonths(m);
            LocalDate monthStart = monthRef.withDayOfMonth(1);
            LocalDate monthEnd = monthRef.withDayOfMonth(monthRef.lengthOfMonth());
            long start = DateTimeUtils.startOfDayMillis(monthStart, zoneId);
            long end = DateTimeUtils.endOfDayMillis(monthEnd, zoneId);
            int monthCompleted = 0;
            int monthCreated = 0;
            for (TaskWithDetails item : tasks) {
                TaskEntity t = item.getTask();
                if (t == null) continue;
                if (t.getCreatedAt() >= start && t.getCreatedAt() <= end) {
                    monthCreated++;
                }
                Long compAt = t.getCompletedAt();
                if (compAt != null && compAt >= start && compAt <= end) {
                    monthCompleted++;
                }
            }
            String mLabel;
            if (useJalali) {
                JalaliCalendarUtils.JalaliDate jd = JalaliCalendarUtils.gregorianToJalali(monthRef);
                mLabel = JalaliCalendarUtils.getMonthName(jd.getMonth(), isPersianLanguage);
            } else {
                mLabel = monthRef.format(gregMonthFmt);
            }
            monthlyPoints.add(new ProductivityStats.BarPoint(mLabel, monthCompleted, monthCreated));
        }

        // 4. Category distribution
        List<ProductivityStats.CategorySlice> categorySlices = new ArrayList<>();
        for (CategoryEntity cat : categories) {
            int c = countByCategoryId.getOrDefault(cat.getId(), 0);
            if (c > 0 || cat.isDefault()) {
                String keyOrName = cat.isDefault() ? cat.getSystemKey() : cat.getName();
                categorySlices.add(new ProductivityStats.CategorySlice(keyOrName, cat.getColor(), c, cat.isDefault()));
            }
        }
        if (uncategorizedCount > 0) {
            categorySlices.add(new ProductivityStats.CategorySlice(
                    CategoryEntity.KEY_OTHER,
                    "#546E7A",
                    uncategorizedCount,
                    true
            ));
        }
        categorySlices.sort((a, b) -> Integer.compare(b.getCount(), a.getCount()));

        return new ProductivityStats(
                total,
                completed,
                pending,
                inProgress,
                overdue,
                completionPercentage,
                dailyPoints,
                weeklyPoints,
                monthlyPoints,
                priorityCounts,
                categorySlices
        );
    }
}

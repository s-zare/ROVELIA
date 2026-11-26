package com.smarttask.domain.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregated productivity statistics calculated directly from persisted database records.
 */
public final class ProductivityStats {

    public static final class BarPoint {
        private final String label;
        private final int completedCount;
        private final int createdCount;

        public BarPoint(String label, int completedCount, int createdCount) {
            this.label = label;
            this.completedCount = completedCount;
            this.createdCount = createdCount;
        }

        public String getLabel() {
            return label;
        }

        public int getCompletedCount() {
            return completedCount;
        }

        public int getCreatedCount() {
            return createdCount;
        }
    }

    public static final class CategorySlice {
        private final String categoryKeyOrName;
        private final String colorHex;
        private final int count;
        private final boolean isDefault;

        public CategorySlice(String categoryKeyOrName, String colorHex, int count, boolean isDefault) {
            this.categoryKeyOrName = categoryKeyOrName;
            this.colorHex = colorHex;
            this.count = count;
            this.isDefault = isDefault;
        }

        public String getCategoryKeyOrName() {
            return categoryKeyOrName;
        }

        public String getColorHex() {
            return colorHex;
        }

        public int getCount() {
            return count;
        }

        public boolean isDefault() {
            return isDefault;
        }
    }

    private final int totalTasks;
    private final int completedTasks;
    private final int pendingTasks;
    private final int inProgressTasks;
    private final int overdueTasks;
    private final float completionPercentage;
    private final List<BarPoint> dailyPoints;
    private final List<BarPoint> weeklyPoints;
    private final List<BarPoint> monthlyPoints;
    private final Map<TaskPriority, Integer> priorityCounts;
    private final List<CategorySlice> categorySlices;

    public ProductivityStats(int totalTasks,
                             int completedTasks,
                             int pendingTasks,
                             int inProgressTasks,
                             int overdueTasks,
                             float completionPercentage,
                             List<BarPoint> dailyPoints,
                             List<BarPoint> weeklyPoints,
                             List<BarPoint> monthlyPoints,
                             Map<TaskPriority, Integer> priorityCounts,
                             List<CategorySlice> categorySlices) {
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.pendingTasks = pendingTasks;
        this.inProgressTasks = inProgressTasks;
        this.overdueTasks = overdueTasks;
        this.completionPercentage = completionPercentage;
        this.dailyPoints = dailyPoints == null ? Collections.emptyList() : Collections.unmodifiableList(dailyPoints);
        this.weeklyPoints = weeklyPoints == null ? Collections.emptyList() : Collections.unmodifiableList(weeklyPoints);
        this.monthlyPoints = monthlyPoints == null ? Collections.emptyList() : Collections.unmodifiableList(monthlyPoints);
        this.priorityCounts = priorityCounts == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(priorityCounts));
        this.categorySlices = categorySlices == null ? Collections.emptyList() : Collections.unmodifiableList(categorySlices);
    }

    public static ProductivityStats empty() {
        return new ProductivityStats(
                0, 0, 0, 0, 0, 0f,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyMap(),
                Collections.emptyList()
        );
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public int getPendingTasks() {
        return pendingTasks;
    }

    public int getInProgressTasks() {
        return inProgressTasks;
    }

    public int getOverdueTasks() {
        return overdueTasks;
    }

    public float getCompletionPercentage() {
        return completionPercentage;
    }

    public List<BarPoint> getDailyPoints() {
        return dailyPoints;
    }

    public List<BarPoint> getWeeklyPoints() {
        return weeklyPoints;
    }

    public List<BarPoint> getMonthlyPoints() {
        return monthlyPoints;
    }

    public Map<TaskPriority, Integer> getPriorityCounts() {
        return priorityCounts;
    }

    public List<CategorySlice> getCategorySlices() {
        return categorySlices;
    }
}

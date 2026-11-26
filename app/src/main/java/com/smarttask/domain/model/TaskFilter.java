package com.smarttask.domain.model;

import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Immutable representation of active search, filter, and sort criteria for task discovery.
 */
public final class TaskFilter {

    public enum StatusFilter {
        ALL,
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        OVERDUE,
        DUE_TODAY
    }

    private final String searchQuery;
    @Nullable
    private final Long categoryId;
    @Nullable
    private final TaskPriority priority;
    private final StatusFilter statusFilter;
    private final String tagQuery;
    private final TaskSortOption sortOption;

    public TaskFilter(String searchQuery,
                      @Nullable Long categoryId,
                      @Nullable TaskPriority priority,
                      StatusFilter statusFilter,
                      String tagQuery,
                      TaskSortOption sortOption) {
        this.searchQuery = searchQuery == null ? "" : searchQuery.trim();
        this.categoryId = categoryId;
        this.priority = priority;
        this.statusFilter = statusFilter == null ? StatusFilter.ALL : statusFilter;
        this.tagQuery = tagQuery == null ? "" : tagQuery.trim();
        this.sortOption = sortOption == null ? TaskSortOption.PRIORITY_DESC : sortOption;
    }

    public static TaskFilter defaultFilter() {
        return new TaskFilter("", null, null, StatusFilter.ALL, "", TaskSortOption.PRIORITY_DESC);
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    @Nullable
    public Long getCategoryId() {
        return categoryId;
    }

    @Nullable
    public TaskPriority getPriority() {
        return priority;
    }

    public StatusFilter getStatusFilter() {
        return statusFilter;
    }

    public String getTagQuery() {
        return tagQuery;
    }

    public TaskSortOption getSortOption() {
        return sortOption;
    }

    public boolean hasActiveFilters() {
        return !searchQuery.isEmpty()
                || categoryId != null
                || priority != null
                || statusFilter != StatusFilter.ALL
                || !tagQuery.isEmpty();
    }

    public TaskFilter withSearchQuery(String query) {
        return new TaskFilter(query, categoryId, priority, statusFilter, tagQuery, sortOption);
    }

    public TaskFilter withCategoryId(@Nullable Long newCategoryId) {
        return new TaskFilter(searchQuery, newCategoryId, priority, statusFilter, tagQuery, sortOption);
    }

    public TaskFilter withPriority(@Nullable TaskPriority newPriority) {
        return new TaskFilter(searchQuery, categoryId, newPriority, statusFilter, tagQuery, sortOption);
    }

    public TaskFilter withStatusFilter(StatusFilter newStatusFilter) {
        return new TaskFilter(searchQuery, categoryId, priority, newStatusFilter, tagQuery, sortOption);
    }

    public TaskFilter withTagQuery(String newTagQuery) {
        return new TaskFilter(searchQuery, categoryId, priority, statusFilter, newTagQuery, sortOption);
    }

    public TaskFilter withSortOption(TaskSortOption newSortOption) {
        return new TaskFilter(searchQuery, categoryId, priority, statusFilter, tagQuery, newSortOption);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TaskFilter)) return false;
        TaskFilter that = (TaskFilter) o;
        return Objects.equals(searchQuery, that.searchQuery)
                && Objects.equals(categoryId, that.categoryId)
                && priority == that.priority
                && statusFilter == that.statusFilter
                && Objects.equals(tagQuery, that.tagQuery)
                && sortOption == that.sortOption;
    }

    @Override
    public int hashCode() {
        return Objects.hash(searchQuery, categoryId, priority, statusFilter, tagQuery, sortOption);
    }
}

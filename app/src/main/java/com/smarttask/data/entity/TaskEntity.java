package com.smarttask.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room entity representing a user task.
 * Foreign key to CategoryEntity uses ON DELETE SET NULL so deleting a category never deletes tasks.
 */
@Entity(
        tableName = "tasks",
        foreignKeys = {
                @ForeignKey(
                        entity = CategoryEntity.class,
                        parentColumns = "id",
                        childColumns = "category_id",
                        onDelete = ForeignKey.SET_NULL,
                        onUpdate = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"category_id"}),
                @Index(value = {"due_date_time"}),
                @Index(value = {"priority"}),
                @Index(value = {"status"}),
                @Index(value = {"created_at"})
        }
)
public class TaskEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    private long id;

    @NonNull
    @ColumnInfo(name = "title")
    private String title;

    @NonNull
    @ColumnInfo(name = "description")
    private String description;

    @Nullable
    @ColumnInfo(name = "category_id")
    private Long categoryId;

    @ColumnInfo(name = "priority")
    private int priority;

    @ColumnInfo(name = "status")
    private int status;

    @Nullable
    @ColumnInfo(name = "due_date_time")
    private Long dueDateTime;

    @ColumnInfo(name = "is_all_day")
    private boolean isAllDay;

    @ColumnInfo(name = "created_at")
    private long createdAt;

    @ColumnInfo(name = "updated_at")
    private long updatedAt;

    @Nullable
    @ColumnInfo(name = "completed_at")
    private Long completedAt;

    @ColumnInfo(name = "reminder_enabled")
    private boolean reminderEnabled;

    @ColumnInfo(name = "reminder_offset_minutes")
    private int reminderOffsetMinutes;

    public TaskEntity(long id,
                      @NonNull String title,
                      @NonNull String description,
                      @Nullable Long categoryId,
                      int priority,
                      int status,
                      @Nullable Long dueDateTime,
                      boolean isAllDay,
                      long createdAt,
                      long updatedAt,
                      @Nullable Long completedAt,
                      boolean reminderEnabled,
                      int reminderOffsetMinutes) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.categoryId = categoryId;
        this.priority = priority;
        this.status = status;
        this.dueDateTime = dueDateTime;
        this.isAllDay = isAllDay;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.completedAt = completedAt;
        this.reminderEnabled = reminderEnabled;
        this.reminderOffsetMinutes = reminderOffsetMinutes;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    public void setTitle(@NonNull String title) {
        this.title = title;
    }

    @NonNull
    public String getDescription() {
        return description;
    }

    public void setDescription(@NonNull String description) {
        this.description = description;
    }

    @Nullable
    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(@Nullable Long categoryId) {
        this.categoryId = categoryId;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    @Nullable
    public Long getDueDateTime() {
        return dueDateTime;
    }

    public void setDueDateTime(@Nullable Long dueDateTime) {
        this.dueDateTime = dueDateTime;
    }

    public boolean isAllDay() {
        return isAllDay;
    }

    public void setAllDay(boolean allDay) {
        isAllDay = allDay;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Nullable
    public Long getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(@Nullable Long completedAt) {
        this.completedAt = completedAt;
    }

    public boolean isReminderEnabled() {
        return reminderEnabled;
    }

    public void setReminderEnabled(boolean reminderEnabled) {
        this.reminderEnabled = reminderEnabled;
    }

    public int getReminderOffsetMinutes() {
        return reminderOffsetMinutes;
    }

    public void setReminderOffsetMinutes(int reminderOffsetMinutes) {
        this.reminderOffsetMinutes = reminderOffsetMinutes;
    }
}

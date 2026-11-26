package com.smarttask.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room entity storing scheduled reminder configuration and stable notification IDs for a task.
 */
@Entity(
        tableName = "reminders",
        foreignKeys = {
                @ForeignKey(
                        entity = TaskEntity.class,
                        parentColumns = "id",
                        childColumns = "task_id",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"task_id"}),
                @Index(value = {"trigger_at"}),
                @Index(value = {"notification_id"}, unique = true)
        }
)
public class ReminderEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    private long id;

    @ColumnInfo(name = "task_id")
    private long taskId;

    @ColumnInfo(name = "trigger_at")
    private long triggerAt;

    @ColumnInfo(name = "offset_minutes")
    private int offsetMinutes;

    @ColumnInfo(name = "enabled")
    private boolean enabled;

    @ColumnInfo(name = "notification_id")
    private int notificationId;

    public ReminderEntity(long id,
                          long taskId,
                          long triggerAt,
                          int offsetMinutes,
                          boolean enabled,
                          int notificationId) {
        this.id = id;
        this.taskId = taskId;
        this.triggerAt = triggerAt;
        this.offsetMinutes = offsetMinutes;
        this.enabled = enabled;
        this.notificationId = notificationId;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getTaskId() {
        return taskId;
    }

    public void setTaskId(long taskId) {
        this.taskId = taskId;
    }

    public long getTriggerAt() {
        return triggerAt;
    }

    public void setTriggerAt(long triggerAt) {
        this.triggerAt = triggerAt;
    }

    public int getOffsetMinutes() {
        return offsetMinutes;
    }

    public void setOffsetMinutes(int offsetMinutes) {
        this.offsetMinutes = offsetMinutes;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(int notificationId) {
        this.notificationId = notificationId;
    }
}

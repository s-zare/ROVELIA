package com.smarttask.data.database;

import androidx.room.TypeConverter;

import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;

/**
 * Room type converters for domain enums.
 */
public final class Converters {

    private Converters() {
    }

    @TypeConverter
    public static int fromPriority(TaskPriority priority) {
        return priority == null ? TaskPriority.MEDIUM.getLevel() : priority.getLevel();
    }

    @TypeConverter
    public static TaskPriority toPriority(int level) {
        return TaskPriority.fromLevel(level);
    }

    @TypeConverter
    public static int fromStatus(TaskStatus status) {
        return status == null ? TaskStatus.PENDING.getCode() : status.getCode();
    }

    @TypeConverter
    public static TaskStatus toStatus(int code) {
        return TaskStatus.fromCode(code);
    }
}

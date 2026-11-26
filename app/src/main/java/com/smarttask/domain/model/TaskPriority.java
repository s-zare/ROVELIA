package com.smarttask.domain.model;

/**
 * Represents the four priority levels supported by SmartTask.
 */
public enum TaskPriority {
    LOW(0),
    MEDIUM(1),
    HIGH(2),
    URGENT(3);

    private final int level;

    TaskPriority(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }

    public static TaskPriority fromLevel(int level) {
        for (TaskPriority priority : values()) {
            if (priority.level == level) {
                return priority;
            }
        }
        return MEDIUM;
    }

    public static boolean isValidLevel(int level) {
        return level >= 0 && level <= 3;
    }
}

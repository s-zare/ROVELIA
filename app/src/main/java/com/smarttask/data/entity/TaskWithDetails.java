package com.smarttask.data.entity;

import androidx.annotation.Nullable;
import androidx.room.Embedded;
import androidx.room.Junction;
import androidx.room.Relation;

import java.util.Collections;
import java.util.List;

/**
 * Relational Room POJO combining a TaskEntity with its CategoryEntity, TagEntities, and ReminderEntities.
 */
public class TaskWithDetails {

    @Embedded
    private TaskEntity task;

    @Nullable
    @Relation(
            parentColumn = "category_id",
            entityColumn = "id"
    )
    private CategoryEntity category;

    @Relation(
            parentColumn = "id",
            entityColumn = "id",
            associateBy = @Junction(
                    value = TaskTagCrossRef.class,
                    parentColumn = "task_id",
                    entityColumn = "tag_id"
            )
    )
    private List<TagEntity> tags;

    @Relation(
            parentColumn = "id",
            entityColumn = "task_id"
    )
    private List<ReminderEntity> reminders;

    public TaskEntity getTask() {
        return task;
    }

    public void setTask(TaskEntity task) {
        this.task = task;
    }

    @Nullable
    public CategoryEntity getCategory() {
        return category;
    }

    public void setCategory(@Nullable CategoryEntity category) {
        this.category = category;
    }

    public List<TagEntity> getTags() {
        return tags == null ? Collections.emptyList() : tags;
    }

    public void setTags(List<TagEntity> tags) {
        this.tags = tags;
    }

    public List<ReminderEntity> getReminders() {
        return reminders == null ? Collections.emptyList() : reminders;
    }

    public void setReminders(List<ReminderEntity> reminders) {
        this.reminders = reminders;
    }
}

package com.smarttask.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * Many-to-many junction table connecting tasks and tags with cascading deletes.
 */
@Entity(
        tableName = "task_tag_cross_ref",
        primaryKeys = {"task_id", "tag_id"},
        foreignKeys = {
                @ForeignKey(
                        entity = TaskEntity.class,
                        parentColumns = "id",
                        childColumns = "task_id",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = TagEntity.class,
                        parentColumns = "id",
                        childColumns = "tag_id",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"task_id"}),
                @Index(value = {"tag_id"})
        }
)
public class TaskTagCrossRef {

    @ColumnInfo(name = "task_id")
    private long taskId;

    @ColumnInfo(name = "tag_id")
    private long tagId;

    public TaskTagCrossRef(long taskId, long tagId) {
        this.taskId = taskId;
        this.tagId = tagId;
    }

    public long getTaskId() {
        return taskId;
    }

    public void setTaskId(long taskId) {
        this.taskId = taskId;
    }

    public long getTagId() {
        return tagId;
    }

    public void setTagId(long tagId) {
        this.tagId = tagId;
    }
}

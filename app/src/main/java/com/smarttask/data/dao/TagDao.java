package com.smarttask.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskTagCrossRef;

import java.util.List;

/**
 * Room DAO for TagEntity and TaskTagCrossRef relationships.
 */
@Dao
public interface TagDao {

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    LiveData<List<TagEntity>> observeAllTags();

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    List<TagEntity> getAllTagsSync();

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    TagEntity getTagByNameSync(String name);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertTag(TagEntity tag);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertTaskTagCrossRef(TaskTagCrossRef crossRef);

    @Query("DELETE FROM task_tag_cross_ref WHERE task_id = :taskId")
    void deleteCrossRefsForTask(long taskId);

    @Query("DELETE FROM tags WHERE id NOT IN (SELECT DISTINCT tag_id FROM task_tag_cross_ref)")
    void deleteOrphanedTagsSync();

    @Query("DELETE FROM tags")
    void deleteAllTagsSync();
}

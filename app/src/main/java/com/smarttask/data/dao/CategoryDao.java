package com.smarttask.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.smarttask.data.entity.CategoryEntity;

import java.util.List;

/**
 * Room DAO for CategoryEntity with parameterized SQLite queries.
 */
@Dao
public interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY is_default DESC, name COLLATE NOCASE ASC")
    LiveData<List<CategoryEntity>> observeAllCategories();

    @Query("SELECT * FROM categories ORDER BY is_default DESC, name COLLATE NOCASE ASC")
    List<CategoryEntity> getAllCategoriesSync();

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    CategoryEntity getCategoryByIdSync(long id);

    @Query("SELECT * FROM categories WHERE system_key = :systemKey LIMIT 1")
    CategoryEntity getCategoryBySystemKeySync(String systemKey);

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    CategoryEntity getCategoryByNameSync(String name);

    @Query("SELECT COUNT(*) FROM categories")
    int getCategoryCountSync();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertCategory(CategoryEntity category);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertCategories(List<CategoryEntity> categories);

    @Update
    int updateCategory(CategoryEntity category);

    @Delete
    int deleteCategory(CategoryEntity category);

    @Query("DELETE FROM categories WHERE is_default = 0")
    void deleteAllCustomCategoriesSync();
}

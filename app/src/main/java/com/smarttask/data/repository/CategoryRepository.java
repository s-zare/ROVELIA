package com.smarttask.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.smarttask.R;
import com.smarttask.data.dao.CategoryDao;
import com.smarttask.data.dao.TaskDao;
import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.domain.usecase.TaskValidator;
import com.smarttask.security.InputSanitizer;
import com.smarttask.utils.AppExecutors;

import java.util.List;

/**
 * Repository mediating category persistence and safe custom category deletion.
 */
public class CategoryRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    private final SmartTaskDatabase database;
    private final CategoryDao categoryDao;
    private final TaskDao taskDao;
    private final AppExecutors executors;

    public CategoryRepository(@NonNull Context context) {
        this(SmartTaskDatabase.getInstance(context), AppExecutors.getInstance());
    }

    public CategoryRepository(@NonNull SmartTaskDatabase database, @NonNull AppExecutors executors) {
        this.database = database;
        this.categoryDao = database.categoryDao();
        this.taskDao = database.taskDao();
        this.executors = executors;
    }

    public LiveData<List<CategoryEntity>> observeAllCategories() {
        return categoryDao.observeAllCategories();
    }

    public List<CategoryEntity> getAllCategoriesSync() {
        SmartTaskDatabase.seedDefaultCategoriesIfNeeded(categoryDao);
        return categoryDao.getAllCategoriesSync();
    }

    public void createCustomCategory(String rawName, String colorHex, String iconName, Callback<ValidationResult> callback) {
        executors.diskIO().execute(() -> {
            ValidationResult validation = TaskValidator.validateCategoryName(rawName);
            if (!validation.isValid()) {
                if (callback != null) {
                    executors.mainThread().execute(() -> callback.onResult(validation));
                }
                return;
            }
            String cleanName = InputSanitizer.sanitizeSingleLineBounded(rawName, InputSanitizer.MAX_CATEGORY_NAME_LENGTH);
            String cleanColor = InputSanitizer.sanitizeHexColorOrDefault(colorHex, "#0F6D6A");
            String cleanIcon = (iconName == null || iconName.trim().isEmpty()) ? "ic_cat_custom" : iconName.trim();

            CategoryEntity existing = categoryDao.getCategoryByNameSync(cleanName);
            if (existing != null) {
                if (callback != null) {
                    executors.mainThread().execute(() -> callback.onResult(ValidationResult.success()));
                }
                return;
            }

            CategoryEntity entity = new CategoryEntity(
                    0L,
                    CategoryEntity.KEY_CUSTOM,
                    cleanName,
                    cleanColor,
                    cleanIcon,
                    false
            );
            categoryDao.insertCategory(entity);
            if (callback != null) {
                executors.mainThread().execute(() -> callback.onResult(ValidationResult.success()));
            }
        });
    }

    public void renameCategory(long categoryId, String newRawName, String newColorHex, Callback<ValidationResult> callback) {
        executors.diskIO().execute(() -> {
            ValidationResult validation = TaskValidator.validateCategoryName(newRawName);
            if (!validation.isValid()) {
                if (callback != null) {
                    executors.mainThread().execute(() -> callback.onResult(validation));
                }
                return;
            }
            CategoryEntity existing = categoryDao.getCategoryByIdSync(categoryId);
            if (existing != null && !existing.isDefault()) {
                existing.setName(InputSanitizer.sanitizeSingleLineBounded(newRawName, InputSanitizer.MAX_CATEGORY_NAME_LENGTH));
                if (newColorHex != null) {
                    existing.setColor(InputSanitizer.sanitizeHexColorOrDefault(newColorHex, existing.getColor()));
                }
                categoryDao.updateCategory(existing);
            }
            if (callback != null) {
                executors.mainThread().execute(() -> callback.onResult(ValidationResult.success()));
            }
        });
    }

    /**
     * Safely deletes a custom category inside a transaction, reassigning its tasks to the
     * built-in "Other" category so no tasks are deleted or lost.
     */
    public void deleteCustomCategorySafely(long categoryId, @Nullable Runnable onComplete) {
        executors.diskIO().execute(() -> {
            deleteCustomCategorySafelySync(categoryId);
            if (onComplete != null) {
                executors.mainThread().execute(onComplete);
            }
        });
    }

    public boolean deleteCustomCategorySafelySync(long categoryId) {
        CategoryEntity target = categoryDao.getCategoryByIdSync(categoryId);
        if (target == null || target.isDefault()) {
            return false;
        }
        database.runInTransaction(() -> {
            SmartTaskDatabase.seedDefaultCategoriesIfNeeded(categoryDao);
            CategoryEntity fallback = categoryDao.getCategoryBySystemKeySync(CategoryEntity.KEY_OTHER);
            Long fallbackId = fallback != null ? fallback.getId() : null;
            taskDao.reassignTasksCategorySync(categoryId, fallbackId, System.currentTimeMillis());
            categoryDao.deleteCategory(target);
        });
        return true;
    }

    /**
     * Resolves a localized display name for default categories in English or Persian,
     * while returning the user's custom name for user-created categories.
     */
    public static String getLocalizedCategoryName(@NonNull Context context, @Nullable CategoryEntity category) {
        if (category == null) {
            return context.getString(R.string.cat_other);
        }
        if (!category.isDefault()) {
            return category.getName();
        }
        return getLocalizedCategoryNameByKey(context, category.getSystemKey(), category.getName());
    }

    public static String getLocalizedCategoryNameByKey(@NonNull Context context,
                                                       @Nullable String systemKeyOrName,
                                                       @Nullable String fallbackName) {
        if (systemKeyOrName == null) {
            return fallbackName != null ? fallbackName : context.getString(R.string.cat_other);
        }
        switch (systemKeyOrName) {
            case CategoryEntity.KEY_PERSONAL:
                return context.getString(R.string.cat_personal);
            case CategoryEntity.KEY_EDUCATION:
                return context.getString(R.string.cat_education);
            case CategoryEntity.KEY_WORK:
                return context.getString(R.string.cat_work);
            case CategoryEntity.KEY_HEALTH:
                return context.getString(R.string.cat_health);
            case CategoryEntity.KEY_SHOPPING:
                return context.getString(R.string.cat_shopping);
            case CategoryEntity.KEY_OTHER:
                return context.getString(R.string.cat_other);
            default:
                return fallbackName != null ? fallbackName : systemKeyOrName;
        }
    }
}

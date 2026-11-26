package com.smarttask.data.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.smarttask.data.dao.CategoryDao;
import com.smarttask.data.dao.ReminderDao;
import com.smarttask.data.dao.TagDao;
import com.smarttask.data.dao.TaskDao;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.ReminderEntity;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskTagCrossRef;
import com.smarttask.utils.AppExecutors;

import java.util.Arrays;
import java.util.List;

/**
 * Room SQLite database for SmartTask.
 * Schema version 1 with automatic seeding of built-in categories.
 */
@Database(
        entities = {
                TaskEntity.class,
                CategoryEntity.class,
                TagEntity.class,
                TaskTagCrossRef.class,
                ReminderEntity.class
        },
        version = 1,
        exportSchema = true
)
@TypeConverters({Converters.class})
public abstract class SmartTaskDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "smarttask_db";
    private static volatile SmartTaskDatabase instance;

    public abstract TaskDao taskDao();

    public abstract CategoryDao categoryDao();

    public abstract TagDao tagDao();

    public abstract ReminderDao reminderDao();

    public static SmartTaskDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (SmartTaskDatabase.class) {
                if (instance == null) {
                    Context appContext = context.getApplicationContext();
                    instance = Room.databaseBuilder(appContext, SmartTaskDatabase.class, DATABASE_NAME)
                            .addCallback(new RoomDatabase.Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    AppExecutors.getInstance().diskIO().execute(() -> {
                                        if (instance != null) {
                                            seedDefaultCategoriesIfNeeded(instance.categoryDao());
                                        }
                                    });
                                }

                                @Override
                                public void onOpen(@NonNull SupportSQLiteDatabase db) {
                                    super.onOpen(db);
                                    AppExecutors.getInstance().diskIO().execute(() -> {
                                        if (instance != null) {
                                            seedDefaultCategoriesIfNeeded(instance.categoryDao());
                                        }
                                    });
                                }
                            })
                            .build();
                }
            }
        }
        return instance;
    }

    /**
     * Ensures the six default categories exist using stable system keys so their names
     * can be localized dynamically in English and Persian.
     */
    // Called from the Room callbacks and Application.onCreate on different threads; keep it serialized.
    public static synchronized void seedDefaultCategoriesIfNeeded(@NonNull CategoryDao categoryDao) {
        List<CategoryEntity> defaults = getDefaultCategoryDefinitions();
        for (CategoryEntity def : defaults) {
            CategoryEntity existing = categoryDao.getCategoryBySystemKeySync(def.getSystemKey());
            if (existing == null) {
                categoryDao.insertCategory(def);
            }
        }
    }

    public static List<CategoryEntity> getDefaultCategoryDefinitions() {
        return Arrays.asList(
                new CategoryEntity(0L, CategoryEntity.KEY_PERSONAL, "Personal", "#0F6D6A", "ic_cat_personal", true),
                new CategoryEntity(0L, CategoryEntity.KEY_EDUCATION, "Education", "#1F639B", "ic_cat_education", true),
                new CategoryEntity(0L, CategoryEntity.KEY_WORK, "Work", "#5E35B1", "ic_cat_work", true),
                new CategoryEntity(0L, CategoryEntity.KEY_HEALTH, "Health", "#2E7D32", "ic_cat_health", true),
                new CategoryEntity(0L, CategoryEntity.KEY_SHOPPING, "Shopping", "#D85E12", "ic_cat_shopping", true),
                new CategoryEntity(0L, CategoryEntity.KEY_OTHER, "Other", "#546E7A", "ic_cat_other", true)
        );
    }
}

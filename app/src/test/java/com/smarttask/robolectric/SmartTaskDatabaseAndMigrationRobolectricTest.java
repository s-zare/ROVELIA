package com.smarttask.robolectric;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;

import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.ReminderRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.notifications.ReminderScheduler;
import com.smarttask.security.BackupExportImportManager;
import com.smarttask.utils.AppExecutors;

import org.json.JSONException;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Robolectric JVM tests verifying Room CRUD, foreign keys, safe custom category deletion,
 * version 1 schema reopen, and encrypted/JSON backup & atomic restore.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class SmartTaskDatabaseAndMigrationRobolectricTest {

    private Context context;
    private SmartTaskDatabase db;
    private TaskRepository taskRepository;
    private CategoryRepository categoryRepository;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, SmartTaskDatabase.class)
                .allowMainThreadQueries()
                .build();
        SmartTaskDatabase.seedDefaultCategoriesIfNeeded(db.categoryDao());

        AppExecutors directExecutors = new AppExecutors(Runnable::run, Runnable::run, Runnable::run);
        ReminderRepository reminderRepo = new ReminderRepository(db.reminderDao(), new ReminderScheduler(context));
        taskRepository = new TaskRepository(db, reminderRepo, directExecutors);
        categoryRepository = new CategoryRepository(db, directExecutors);
    }

    @Test
    public void repeatingEntries_keepTagsAndRemindersWhenOneEntryMoves() {
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.ZonedDateTime first = java.time.LocalDate.now(zone).plusDays(3).atTime(10, 30).atZone(zone);
        long due = first.toInstant().toEpochMilli();
        TaskEntity draft = new TaskEntity(0, "Review", "", null, TaskPriority.MEDIUM.getLevel(),
                TaskStatus.PENDING.getCode(), due, false, 0, 0, null, true, 15);
        long firstId = taskRepository.saveScheduleSync(draft, Arrays.asList("review"),
                com.smarttask.domain.model.RepeatSchedule.DAILY_WEEK);
        assertEquals(7, taskRepository.getAllTasksWithDetailsSync().size());
        taskRepository.moveToTomorrow(firstId, moved -> assertTrue(moved));
        TaskWithDetails moved = taskRepository.getTaskWithDetailsByIdSync(firstId);
        long expected = java.time.LocalDate.now(zone).plusDays(1).atTime(10, 30)
                .atZone(zone).toInstant().toEpochMilli();
        assertEquals(expected, moved.getTask().getDueDateTime().longValue());
        assertEquals(expected - 900_000, moved.getReminders().get(0).getTriggerAt());
        assertEquals("review", moved.getTags().get(0).getName());
        for (TaskWithDetails entry : taskRepository.getAllTasksWithDetailsSync()) {
            if (entry.getTask().getId() != firstId) assertTrue(entry.getTask().getDueDateTime() > due);
        }
    }

    @After
    public void tearDown() {
        if (db != null) {
            db.close();
        }
    }

    @Test
    public void taskCrudAndCustomCategoryDeletion_preservesTasksByReassigningToOther() {
        categoryRepository.createCustomCategory("Research Lab", "#123456", "ic", null);
        CategoryEntity customCat = db.categoryDao().getCategoryByNameSync("Research Lab");
        assertNotNull(customCat);

        long now = System.currentTimeMillis();
        TaskEntity task = new TaskEntity(
                0L,
                "Write thesis methodology",
                "Include architecture diagram",
                customCat.getId(),
                TaskPriority.HIGH.getLevel(),
                TaskStatus.PENDING.getCode(),
                now + 3_600_000L,
                false,
                now,
                now,
                null,
                true,
                15
        );
        long taskId = taskRepository.saveTaskWithTagsAndReminderSync(task, Arrays.asList("thesis", "architecture"));
        assertTrue(taskId > 0L);

        TaskWithDetails saved = taskRepository.getTaskWithDetailsByIdSync(taskId);
        assertNotNull(saved);
        assertEquals(2, saved.getTags().size());
        assertEquals(1, saved.getReminders().size());

        // Editing a title without changing the deadline retains all related data.
        Long originalDeadline = saved.getTask().getDueDateTime();
        saved.getTask().setTitle("Revised thesis methodology");
        taskRepository.saveTaskWithTagsAndReminderSync(saved.getTask(), Arrays.asList("thesis", "architecture"));
        TaskWithDetails edited = taskRepository.getTaskWithDetailsByIdSync(taskId);
        assertEquals("Revised thesis methodology", edited.getTask().getTitle());
        assertEquals(originalDeadline, edited.getTask().getDueDateTime());
        assertEquals(2, edited.getTags().size());
        assertEquals(1, edited.getReminders().size());

        // Complete and reopen task
        taskRepository.setTaskCompletedSync(taskId, true);
        TaskWithDetails completed = taskRepository.getTaskWithDetailsByIdSync(taskId);
        assertEquals(TaskStatus.COMPLETED.getCode(), completed.getTask().getStatus());
        assertNotNull(completed.getTask().getCompletedAt());

        taskRepository.setTaskCompletedSync(taskId, false);
        TaskWithDetails reopened = taskRepository.getTaskWithDetailsByIdSync(taskId);
        assertEquals(TaskStatus.PENDING.getCode(), reopened.getTask().getStatus());
        assertNull(reopened.getTask().getCompletedAt());

        // Delete custom category safely: task must NOT be deleted, and must move to 'OTHER'
        assertTrue(categoryRepository.deleteCustomCategorySafelySync(customCat.getId()));
        TaskWithDetails afterCatDelete = taskRepository.getTaskWithDetailsByIdSync(taskId);
        assertNotNull(afterCatDelete);
        assertNotNull(afterCatDelete.getCategory());
        assertEquals(CategoryEntity.KEY_OTHER, afterCatDelete.getCategory().getSystemKey());
    }

    @Test
    public void exportedVersion1_reopensWithRelationshipsIntact() throws Exception {
        String name = "existing-v1-test";
        context.deleteDatabase(name);
        java.io.File path = context.getDatabasePath(name);
        path.getParentFile().mkdirs();
        Path schemaPath = Paths.get("schemas/com.smarttask.data.database.SmartTaskDatabase/1.json");
        if (!Files.exists(schemaPath)) schemaPath = Paths.get("app").resolve(schemaPath);
        JSONObject schema = new JSONObject(Files.readString(schemaPath, StandardCharsets.UTF_8)).getJSONObject("database");
        SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(path, null);
        try {
            JSONArray entities = schema.getJSONArray("entities");
            for (int i = 0; i < entities.length(); i++) {
                JSONObject entity = entities.getJSONObject(i);
                String table = entity.getString("tableName");
                old.execSQL(entity.getString("createSql").replace("${TABLE_NAME}", table));
                JSONArray indices = entity.optJSONArray("indices");
                if (indices != null) for (int j = 0; j < indices.length(); j++)
                    old.execSQL(indices.getJSONObject(j).getString("createSql").replace("${TABLE_NAME}", table));
            }
            JSONArray setup = schema.getJSONArray("setupQueries");
            for (int i = 0; i < setup.length(); i++) old.execSQL(setup.getString(i));
            old.setVersion(1);
            old.execSQL("INSERT INTO categories (id, system_key, name, color, icon, is_default) VALUES (7, 'custom', 'Work', '#123456', 'ic', 0)");
            old.execSQL("INSERT INTO tasks (id, title, description, category_id, priority, status, due_date_time, is_all_day, created_at, updated_at, reminder_enabled, reminder_offset_minutes) VALUES (11, 'Existing', 'Keep', 7, 1, 0, 1700000000000, 0, 100, 100, 1, 15)");
            old.execSQL("INSERT INTO tags (id, name) VALUES (13, 'tag')");
            old.execSQL("INSERT INTO task_tag_cross_ref (task_id, tag_id) VALUES (11, 13)");
            old.execSQL("INSERT INTO reminders (id, task_id, trigger_at, offset_minutes, enabled, notification_id) VALUES (17, 11, 1699999100000, 15, 1, 71)");
        } finally { old.close(); }
        SmartTaskDatabase reopened = Room.databaseBuilder(context, SmartTaskDatabase.class, name)
                .allowMainThreadQueries().build();
        try {
            assertEquals(1, reopened.getOpenHelper().getReadableDatabase().getVersion());
            TaskWithDetails task = reopened.taskDao().getTaskWithDetailsByIdSync(11);
            assertNotNull(task);
            assertEquals("Existing", task.getTask().getTitle());
            assertEquals(Long.valueOf(1700000000000L), task.getTask().getDueDateTime());
            assertNotNull(task.getCategory());
            assertEquals(7L, task.getCategory().getId());
            assertEquals(1, task.getTags().size());
            assertEquals("tag", task.getTags().get(0).getName());
            assertEquals(1, task.getReminders().size());
            assertEquals(17L, task.getReminders().get(0).getId());
        } finally {
            reopened.close();
            context.deleteDatabase(name);
        }
    }

    @Test
    public void backupExportAndAtomicImport_roundTripsEncryptedAndRejectsMalformedInput() throws Exception {
        BackupExportImportManager backupManager = new BackupExportImportManager(context, taskRepository);
        long now = System.currentTimeMillis();

        TaskEntity t1 = new TaskEntity(
                0L, "Bilingual Task آزمون", "Persian description", null,
                TaskPriority.URGENT.getLevel(), TaskStatus.PENDING.getCode(),
                now + 7_200_000L, false, now, now, null, true, 60
        );
        taskRepository.saveTaskWithTagsAndReminderSync(t1, Arrays.asList("امنیت", "test"));

        char[] passphrase = "AcademicBackupKey2026".toCharArray();
        String encryptedBackup = backupManager.createBackupPayloadJsonSync(passphrase);

        // Wipe database and verify 0 tasks
        taskRepository.wipeAllDataSync();
        assertEquals(0, taskRepository.getAllTasksWithDetailsSync().size());

        // Restore encrypted backup
        int importedCount = backupManager.validateAndImportBackupSync(encryptedBackup, passphrase, false);
        assertEquals(1, importedCount);

        List<TaskWithDetails> restored = taskRepository.getAllTasksWithDetailsSync();
        assertEquals(1, restored.size());
        assertEquals("Bilingual Task آزمون", restored.get(0).getTask().getTitle());
        assertEquals(2, restored.get(0).getTags().size());

        // Attempt to import malformed backup with replaceExistingData = true:
        // Validation must fail BEFORE transaction wipes existing data!
        String malformedJson = "{\"backupFormatVersion\":1,\"tasks\":[{\"title\":\"\"}]}";
        try {
            backupManager.validateAndImportBackupSync(malformedJson, null, true);
            fail("Expected JSONException for invalid task with empty title");
        } catch (JSONException expected) {
            // Expected pre-transaction validation rejection
        }

        // Existing task must still be intact
        assertEquals(1, taskRepository.getAllTasksWithDetailsSync().size());
    }
}

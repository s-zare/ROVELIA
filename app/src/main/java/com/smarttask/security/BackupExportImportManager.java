package com.smarttask.security;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.smarttask.data.dao.CategoryDao;
import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.domain.usecase.TaskValidator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages safe, user-initiated backup export and atomic restore via Storage Access Framework.
 * Supports both versioned JSON and AES-256-GCM encrypted backups (portable PBKDF2 or AndroidKeyStore).
 */
public class BackupExportImportManager {

    public static final int BACKUP_FORMAT_VERSION = 1;

    private final Context appContext;
    private final TaskRepository taskRepository;
    private final KeystoreCryptoManager cryptoManager;

    public BackupExportImportManager(@NonNull Context context, @NonNull TaskRepository taskRepository) {
        this.appContext = context.getApplicationContext();
        this.taskRepository = taskRepository;
        this.cryptoManager = new KeystoreCryptoManager();
    }

    /**
     * Builds the versioned JSON payload representing all categories, tasks, tags, and reminders.
     */
    public String createBackupPayloadJsonSync(@Nullable char[] passphraseForEncryption)
            throws JSONException, GeneralSecurityException {
        SmartTaskDatabase db = taskRepository.getDatabase();
        CategoryDao categoryDao = db.categoryDao();
        SmartTaskDatabase.seedDefaultCategoriesIfNeeded(categoryDao);

        List<CategoryEntity> categories = categoryDao.getAllCategoriesSync();
        List<TaskWithDetails> tasks = taskRepository.getAllTasksWithDetailsSync();

        JSONObject root = new JSONObject();
        root.put("backupFormatVersion", BACKUP_FORMAT_VERSION);
        root.put("exportedAt", System.currentTimeMillis());

        JSONArray categoriesArray = new JSONArray();
        for (CategoryEntity cat : categories) {
            JSONObject catObj = new JSONObject();
            catObj.put("systemKey", cat.getSystemKey());
            catObj.put("name", cat.getName());
            catObj.put("color", cat.getColor());
            catObj.put("icon", cat.getIcon());
            catObj.put("isDefault", cat.isDefault());
            categoriesArray.put(catObj);
        }
        root.put("categories", categoriesArray);

        JSONArray tasksArray = new JSONArray();
        for (TaskWithDetails item : tasks) {
            TaskEntity t = item.getTask();
            if (t == null) continue;
            JSONObject taskObj = new JSONObject();
            taskObj.put("title", t.getTitle());
            taskObj.put("description", t.getDescription());
            taskObj.put("priority", t.getPriority());
            taskObj.put("status", t.getStatus());
            if (t.getDueDateTime() != null) {
                taskObj.put("dueDateTime", t.getDueDateTime());
            }
            taskObj.put("isAllDay", t.isAllDay());
            taskObj.put("createdAt", t.getCreatedAt());
            taskObj.put("updatedAt", t.getUpdatedAt());
            if (t.getCompletedAt() != null) {
                taskObj.put("completedAt", t.getCompletedAt());
            }
            taskObj.put("reminderEnabled", t.isReminderEnabled());
            taskObj.put("reminderOffsetMinutes", t.getReminderOffsetMinutes());

            CategoryEntity cat = item.getCategory();
            if (cat != null) {
                taskObj.put("categorySystemKey", cat.getSystemKey());
                taskObj.put("categoryName", cat.getName());
            }

            JSONArray tagsArray = new JSONArray();
            for (TagEntity tag : item.getTags()) {
                tagsArray.put(tag.getName());
            }
            taskObj.put("tags", tagsArray);
            tasksArray.put(taskObj);
        }
        root.put("tasks", tasksArray);

        String plainJson = root.toString();
        if (passphraseForEncryption != null) {
            return cryptoManager.encryptWithPassphrase(plainJson, passphraseForEncryption);
        }
        return plainJson;
    }

    /**
     * Validates and atomically imports a backup JSON or encrypted envelope into the database.
     * Returns the number of imported tasks, or throws an exception without altering existing data.
     */
    public int validateAndImportBackupSync(@NonNull String rawFileContent,
                                           @Nullable char[] passphraseIfEncrypted,
                                           boolean replaceExistingData)
            throws IOException, JSONException, GeneralSecurityException {
        byte[] rawBytes = rawFileContent.getBytes(StandardCharsets.UTF_8);
        if (rawBytes.length == 0) {
            throw new IOException("Backup file is empty");
        }
        if (rawBytes.length > InputSanitizer.MAX_BACKUP_BYTES) {
            throw new IOException("Backup file exceeds maximum allowed size of 5 MB");
        }

        JSONObject parsed = new JSONObject(rawFileContent);
        if (parsed.has("cipherType")) {
            String cipherType = parsed.optString("cipherType", "");
            String decryptedJson;
            if (KeystoreCryptoManager.ENVELOPE_TYPE_PORTABLE_PBKDF2.equals(cipherType)) {
                if (passphraseIfEncrypted == null || passphraseIfEncrypted.length == 0) {
                    throw new GeneralSecurityException("Passphrase required for encrypted backup");
                }
                decryptedJson = cryptoManager.decryptWithPassphrase(rawFileContent, passphraseIfEncrypted);
            } else if (KeystoreCryptoManager.ENVELOPE_TYPE_KEYSTORE_LOCAL.equals(cipherType)) {
                decryptedJson = cryptoManager.decryptWithAndroidKeystore(rawFileContent);
            } else {
                throw new GeneralSecurityException("Unknown backup encryption format");
            }
            parsed = new JSONObject(decryptedJson);
        }

        int version = parsed.optInt("backupFormatVersion", -1);
        if (version != BACKUP_FORMAT_VERSION) {
            throw new JSONException("Unsupported backupFormatVersion: " + version);
        }

        JSONArray categoriesJson = parsed.optJSONArray("categories");
        JSONArray tasksJson = parsed.getJSONArray("tasks");
        if (tasksJson.length() > InputSanitizer.MAX_BACKUP_TASKS
                || (categoriesJson != null && categoriesJson.length() > InputSanitizer.MAX_BACKUP_CATEGORIES)) {
            throw new JSONException("Backup contains too many records");
        }

        // Pre-validate every task record BEFORE opening the database transaction
        final List<ValidatedImportTask> validatedTasks = new ArrayList<>(tasksJson.length());
        for (int i = 0; i < tasksJson.length(); i++) {
            JSONObject obj = tasksJson.getJSONObject(i);
            String title = InputSanitizer.sanitizeSingleLineBounded(
                    obj.optString("title", ""),
                    InputSanitizer.MAX_TITLE_LENGTH
            );
            String description = InputSanitizer.sanitizeMultiLineBounded(
                    obj.optString("description", ""),
                    InputSanitizer.MAX_DESCRIPTION_LENGTH
            );
            int priority = obj.optInt("priority", TaskPriority.MEDIUM.getLevel());
            int status = obj.optInt("status", TaskStatus.PENDING.getCode());
            Long dueDateTime = obj.has("dueDateTime") && !obj.isNull("dueDateTime")
                    ? obj.getLong("dueDateTime")
                    : null;
            boolean isAllDay = obj.optBoolean("isAllDay", false);
            long createdAt = obj.optLong("createdAt", System.currentTimeMillis());
            long updatedAt = obj.optLong("updatedAt", createdAt);
            Long completedAt = obj.has("completedAt") && !obj.isNull("completedAt")
                    ? obj.getLong("completedAt")
                    : null;
            boolean reminderEnabled = obj.optBoolean("reminderEnabled", false);
            int reminderOffsetMinutes = Math.min(InputSanitizer.MAX_REMINDER_OFFSET_MINUTES,
                    Math.max(0, obj.optInt("reminderOffsetMinutes", 15)));
            if (completedAt != null && completedAt <= 0L) {
                completedAt = null;
            }

            ValidationResult vr = TaskValidator.validateTaskInput(
                    title,
                    description,
                    priority,
                    status,
                    dueDateTime,
                    reminderEnabled,
                    reminderOffsetMinutes
            );
            if (!vr.isValid()) {
                throw new JSONException("Invalid task at index " + i + ": " + vr.getErrorType());
            }

            List<String> tags = new ArrayList<>();
            JSONArray tagArr = obj.optJSONArray("tags");
            if (tagArr != null) {
                for (int tIdx = 0; tIdx < tagArr.length() && tags.size() < InputSanitizer.MAX_TAGS_PER_TASK; tIdx++) {
                    String cleanTag = InputSanitizer.sanitizeTagName(tagArr.optString(tIdx, ""));
                    if (!cleanTag.isEmpty()) {
                        tags.add(cleanTag);
                    }
                }
            }

            String categorySystemKey = obj.optString("categorySystemKey", "");
            String categoryName = InputSanitizer.sanitizeSingleLineBounded(
                    obj.optString("categoryName", ""),
                    InputSanitizer.MAX_CATEGORY_NAME_LENGTH
            );

            TaskEntity entity = new TaskEntity(
                    0L,
                    title,
                    description,
                    null,
                    priority,
                    status,
                    dueDateTime,
                    isAllDay,
                    createdAt,
                    updatedAt,
                    completedAt,
                    reminderEnabled,
                    reminderOffsetMinutes
            );
            validatedTasks.add(new ValidatedImportTask(entity, categorySystemKey, categoryName, tags));
        }

        // Pre-validate custom categories
        final List<CategoryEntity> validatedCategories = new ArrayList<>();
        if (categoriesJson != null) {
            for (int cIdx = 0; cIdx < categoriesJson.length(); cIdx++) {
                JSONObject cObj = categoriesJson.getJSONObject(cIdx);
                boolean isDefault = cObj.optBoolean("isDefault", false);
                if (isDefault) {
                    continue;
                }
                String name = InputSanitizer.sanitizeSingleLineBounded(
                        cObj.optString("name", ""),
                        InputSanitizer.MAX_CATEGORY_NAME_LENGTH
                );
                if (name.isEmpty()) {
                    throw new JSONException("Invalid custom category name in backup");
                }
                String color = InputSanitizer.sanitizeHexColorOrDefault(cObj.optString("color", "#0F6D6A"), "#0F6D6A");
                String icon = InputSanitizer.sanitizeIconNameOrDefault(cObj.optString("icon", ""), "ic_cat_custom");
                validatedCategories.add(new CategoryEntity(0L, CategoryEntity.KEY_CUSTOM, name, color, icon, false));
            }
        }

        SmartTaskDatabase db = taskRepository.getDatabase();
        // Alarm changes are applied only after the restore commits, so a failed import
        // leaves both the data and the scheduled reminders exactly as they were.
        final List<Runnable> afterCommit = new ArrayList<>();
        db.runInTransaction(() -> {
            if (replaceExistingData) {
                taskRepository.wipeAllDataDeferringAlarmsSync(afterCommit);
            } else {
                SmartTaskDatabase.seedDefaultCategoriesIfNeeded(db.categoryDao());
            }

            CategoryDao categoryDao = db.categoryDao();
            for (CategoryEntity customCat : validatedCategories) {
                CategoryEntity existing = categoryDao.getCategoryByNameSync(customCat.getName());
                if (existing == null) {
                    categoryDao.insertCategory(customCat);
                }
            }

            Map<String, Long> categoryByKey = new HashMap<>();
            Map<String, Long> categoryByNameLower = new HashMap<>();
            for (CategoryEntity cat : categoryDao.getAllCategoriesSync()) {
                if (cat.isDefault()) {
                    categoryByKey.put(cat.getSystemKey(), cat.getId());
                }
                categoryByNameLower.put(cat.getName().toLowerCase(java.util.Locale.ROOT), cat.getId());
            }

            Long fallbackOtherId = categoryByKey.get(CategoryEntity.KEY_OTHER);

            for (ValidatedImportTask item : validatedTasks) {
                Long resolvedCatId = null;
                if (!item.categorySystemKey.isEmpty() && categoryByKey.containsKey(item.categorySystemKey)) {
                    resolvedCatId = categoryByKey.get(item.categorySystemKey);
                } else if (!item.categoryName.isEmpty()) {
                    resolvedCatId = categoryByNameLower.get(item.categoryName.toLowerCase(java.util.Locale.ROOT));
                }
                if (resolvedCatId == null) {
                    resolvedCatId = fallbackOtherId;
                }
                item.taskEntity.setCategoryId(resolvedCatId);
                taskRepository.saveTaskDeferringAlarmSync(item.taskEntity, item.tags, afterCommit);
            }
        });
        for (Runnable action : afterCommit) {
            action.run();
        }

        return validatedTasks.size();
    }

    public void exportToUriSync(@NonNull Uri destinationUri, @Nullable char[] passphrase)
            throws IOException, JSONException, GeneralSecurityException {
        String payload = createBackupPayloadJsonSync(passphrase);
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > InputSanitizer.MAX_BACKUP_BYTES) {
            throw new IOException("Export exceeds supported restore size");
        }
        try (OutputStream os = appContext.getContentResolver().openOutputStream(destinationUri, "wt")) {
            if (os == null) {
                throw new IOException("Cannot open destination URI for writing");
            }
            os.write(bytes);
            os.flush();
        }
    }

    public int importFromUriSync(@NonNull Uri sourceUri,
                                 @Nullable char[] passphrase,
                                 boolean replaceExistingData)
            throws IOException, JSONException, GeneralSecurityException {
        try (InputStream is = appContext.getContentResolver().openInputStream(sourceUri)) {
            if (is == null) {
                throw new IOException("Cannot open source URI for reading");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int totalRead = 0;
            int read;
            while ((read = is.read(chunk)) != -1) {
                totalRead += read;
                if (totalRead > InputSanitizer.MAX_BACKUP_BYTES) {
                    throw new IOException("Backup file exceeds maximum allowed size of 5 MB");
                }
                buffer.write(chunk, 0, read);
            }
            String content = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            return validateAndImportBackupSync(content, passphrase, replaceExistingData);
        }
    }

    private static final class ValidatedImportTask {
        final TaskEntity taskEntity;
        final String categorySystemKey;
        final String categoryName;
        final List<String> tags;

        ValidatedImportTask(TaskEntity taskEntity,
                            String categorySystemKey,
                            String categoryName,
                            List<String> tags) {
            this.taskEntity = taskEntity;
            this.categorySystemKey = categorySystemKey == null ? "" : categorySystemKey;
            this.categoryName = categoryName == null ? "" : categoryName;
            this.tags = tags;
        }
    }
}

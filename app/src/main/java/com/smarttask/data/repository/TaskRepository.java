package com.smarttask.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.smarttask.data.dao.CategoryDao;
import com.smarttask.data.dao.TagDao;
import com.smarttask.data.dao.TaskDao;
import com.smarttask.data.database.SmartTaskDatabase;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskTagCrossRef;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.security.InputSanitizer;
import com.smarttask.utils.AppExecutors;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import com.smarttask.domain.model.RepeatSchedule;
import java.util.Set;

/**
 * Repository coordinating Task, Tag, Category, and Reminder persistence on background threads.
 */
public class TaskRepository {

    public interface Callback<T> {
        void onComplete(T result);
    }

    private final SmartTaskDatabase database;
    private final TaskDao taskDao;
    private final CategoryDao categoryDao;
    private final TagDao tagDao;
    private final ReminderRepository reminderRepository;
    private final AppExecutors executors;

    public TaskRepository(@NonNull Context context) {
        this(
                SmartTaskDatabase.getInstance(context),
                new ReminderRepository(context),
                AppExecutors.getInstance()
        );
    }

    public TaskRepository(@NonNull SmartTaskDatabase database,
                          @NonNull ReminderRepository reminderRepository,
                          @NonNull AppExecutors executors) {
        this.database = database;
        this.taskDao = database.taskDao();
        this.categoryDao = database.categoryDao();
        this.tagDao = database.tagDao();
        this.reminderRepository = reminderRepository;
        this.executors = executors;
    }

    public LiveData<List<TaskWithDetails>> observeAllTasksWithDetails() {
        return taskDao.observeAllTasksWithDetails();
    }

    public LiveData<TaskWithDetails> observeTaskWithDetailsById(long taskId) {
        return taskDao.observeTaskWithDetailsById(taskId);
    }

    public LiveData<List<TaskWithDetails>> observeTasksInDateRange(long startMillis, long endMillis) {
        return taskDao.observeTasksInDateRange(startMillis, endMillis);
    }

    public List<TaskWithDetails> getAllTasksWithDetailsSync() {
        return taskDao.getAllTasksWithDetailsSync();
    }

    public TaskWithDetails getTaskWithDetailsByIdSync(long taskId) {
        return taskDao.getTaskWithDetailsByIdSync(taskId);
    }

    /**
     * Atomically saves a task (create or edit), its associated tags, and its reminder schedule.
     */
    public long saveTaskWithTagsAndReminderSync(@NonNull TaskEntity taskEntity,
                                                @Nullable List<String> rawTagNames) {
        return saveTaskSync(taskEntity, rawTagNames, null);
    }

    /**
     * Same as {@link #saveTaskWithTagsAndReminderSync(TaskEntity, List)} but queues the alarm
     * change in {@code afterCommit}. Use it inside an outer transaction (for example a restore)
     * so no alarm is touched if that transaction rolls back.
     */
    public long saveTaskDeferringAlarmSync(@NonNull TaskEntity taskEntity,
                                           @Nullable List<String> rawTagNames,
                                           @NonNull List<Runnable> afterCommit) {
        return saveTaskSync(taskEntity, rawTagNames, afterCommit);
    }

    private long saveTaskSync(TaskEntity taskEntity, List<String> rawTagNames, List<Runnable> afterCommit) {
        final long[] savedTaskIdHolder = new long[1];
        database.runInTransaction(() -> {
            SmartTaskDatabase.seedDefaultCategoriesIfNeeded(categoryDao);
            long now = System.currentTimeMillis();
            long taskId = taskEntity.getId();

            if (taskId <= 0L) {
                if (taskEntity.getCreatedAt() <= 0L) {
                    taskEntity.setCreatedAt(now);
                }
                taskEntity.setUpdatedAt(now);
                if (taskEntity.getStatus() == TaskStatus.COMPLETED.getCode() && taskEntity.getCompletedAt() == null) {
                    taskEntity.setCompletedAt(now);
                } else if (taskEntity.getStatus() != TaskStatus.COMPLETED.getCode()) {
                    taskEntity.setCompletedAt(null);
                }
                taskId = taskDao.insertTask(taskEntity);
                taskEntity.setId(taskId);
            } else {
                TaskEntity existing = taskDao.getTaskByIdSync(taskId);
                if (existing != null) {
                    taskEntity.setCreatedAt(existing.getCreatedAt());
                }
                taskEntity.setUpdatedAt(now);
                if (taskEntity.getStatus() == TaskStatus.COMPLETED.getCode()) {
                    if (taskEntity.getCompletedAt() == null) {
                        taskEntity.setCompletedAt(existing != null && existing.getCompletedAt() != null
                                ? existing.getCompletedAt()
                                : now);
                    }
                } else {
                    taskEntity.setCompletedAt(null);
                }
                taskDao.updateTask(taskEntity);
            }

            // Replace tag associations
            tagDao.deleteCrossRefsForTask(taskId);
            if (rawTagNames != null && !rawTagNames.isEmpty()) {
                Set<String> deduplicated = new LinkedHashSet<>();
                for (String rawTag : rawTagNames) {
                    String cleanTag = InputSanitizer.sanitizeTagName(rawTag);
                    if (!cleanTag.isEmpty() && deduplicated.size() < InputSanitizer.MAX_TAGS_PER_TASK) {
                        deduplicated.add(cleanTag);
                    }
                }
                for (String tagName : deduplicated) {
                    TagEntity tag = tagDao.getTagByNameSync(tagName);
                    long tagId;
                    if (tag == null) {
                        tagId = tagDao.insertTag(new TagEntity(0L, tagName));
                        if (tagId <= 0L) {
                            TagEntity retry = tagDao.getTagByNameSync(tagName);
                            tagId = retry != null ? retry.getId() : -1L;
                        }
                    } else {
                        tagId = tag.getId();
                    }
                    if (tagId > 0L) {
                        tagDao.insertTaskTagCrossRef(new TaskTagCrossRef(taskId, tagId));
                    }
                }
            }
            tagDao.deleteOrphanedTagsSync();

            boolean isCompleted = taskEntity.getStatus() == TaskStatus.COMPLETED.getCode();
            Runnable applyAlarm = reminderRepository.persistTaskReminderSync(
                    taskId,
                    taskEntity.getDueDateTime(),
                    taskEntity.isReminderEnabled(),
                    taskEntity.getReminderOffsetMinutes(),
                    isCompleted
            );

            if (afterCommit == null) applyAlarm.run();
            else afterCommit.add(applyAlarm);
            savedTaskIdHolder[0] = taskId;
        });
        return savedTaskIdHolder[0];
    }

    public long saveScheduleSync(TaskEntity draft, List<String> tags, RepeatSchedule schedule) {
        if (schedule == RepeatSchedule.ONCE) return saveTaskWithTagsAndReminderSync(draft, tags);
        if (draft.getId() > 0 || draft.getDueDateTime() == null) {
            throw new IllegalArgumentException("A series requires a new task with a deadline");
        }
        long firstDue = draft.getDueDateTime();
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        List<Runnable> afterCommit = new ArrayList<>();
        long seriesId = database.runInTransaction(() -> {
            long firstId = 0;
            for (int i = 0; i < schedule.count; i++) {
                TaskEntity entry = new TaskEntity(0, draft.getTitle(), draft.getDescription(),
                        draft.getCategoryId(), draft.getPriority(), draft.getStatus(),
                        schedule.occurrence(firstDue, i, zone), draft.isAllDay(), draft.getCreatedAt(),
                        draft.getUpdatedAt(), draft.getCompletedAt(), draft.isReminderEnabled(),
                        draft.getReminderOffsetMinutes());
                long id = saveTaskSync(entry, tags, afterCommit);
                if (i == 0) firstId = id;
            }
            return firstId;
        });
        for (Runnable applyAlarm : afterCommit) applyAlarm.run();
        return seriesId;
    }

    public void moveToTomorrow(long taskId, Callback<Boolean> callback) {
        executors.diskIO().execute(() -> {
            final Runnable[] applyAlarm = new Runnable[1];
            boolean moved = database.runInTransaction(() -> {
                TaskEntity task = taskDao.getTaskByIdSync(taskId);
                if (task == null || task.getDueDateTime() == null
                        || task.getStatus() == TaskStatus.COMPLETED.getCode()) return false;
                java.time.ZoneId zone = java.time.ZoneId.systemDefault();
                long due = RepeatSchedule.moveToDate(task.getDueDateTime(),
                        java.time.LocalDate.now(zone).plusDays(1), zone);
                if (task.getDueDateTime() == due) return false;
                task.setDueDateTime(due);
                task.setUpdatedAt(System.currentTimeMillis());
                taskDao.updateTask(task);
                applyAlarm[0] = reminderRepository.persistTaskReminderSync(taskId, due,
                        task.isReminderEnabled(), task.getReminderOffsetMinutes(), false);
                return true;
            });
            if (applyAlarm[0] != null) applyAlarm[0].run();
            if (callback != null) {
                executors.mainThread().execute(() -> callback.onComplete(moved));
            }
        });
    }

    public void setTaskCompletedSync(long taskId, boolean completed) {
        database.runInTransaction(() -> {
            TaskEntity existing = taskDao.getTaskByIdSync(taskId);
            if (existing == null) {
                return;
            }
            long now = System.currentTimeMillis();
            if (completed) {
                taskDao.updateTaskCompletionSync(
                        taskId,
                        TaskStatus.COMPLETED.getCode(),
                        now,
                        now
                );
                reminderRepository.cancelAndDeleteRemindersForTaskSync(taskId);
            } else {
                taskDao.updateTaskCompletionSync(
                        taskId,
                        TaskStatus.PENDING.getCode(),
                        null,
                        now
                );
                reminderRepository.syncTaskReminderSync(
                        taskId,
                        existing.getDueDateTime(),
                        existing.isReminderEnabled(),
                        existing.getReminderOffsetMinutes(),
                        false
                );
            }
        });
    }

    public void deleteTaskSync(long taskId) {
        database.runInTransaction(() -> {
            reminderRepository.cancelAndDeleteRemindersForTaskSync(taskId);
            taskDao.deleteTaskByIdSync(taskId);
            tagDao.deleteOrphanedTagsSync();
        });
    }

    public void wipeAllData(@Nullable Runnable onComplete) {
        executors.diskIO().execute(() -> {
            wipeAllDataSync();
            if (onComplete != null) {
                executors.mainThread().execute(onComplete);
            }
        });
    }

    public void wipeAllDataSync() {
        List<Runnable> afterCommit = new ArrayList<>();
        wipeAllDataDeferringAlarmsSync(afterCommit);
        for (Runnable action : afterCommit) action.run();
    }

    /** Deletes all rows; alarm cancellation is queued in {@code afterCommit}. */
    public void wipeAllDataDeferringAlarmsSync(@NonNull List<Runnable> afterCommit) {
        database.runInTransaction(() -> {
            afterCommit.add(reminderRepository.deleteAllRemindersDeferredSync());
            taskDao.deleteAllTasksSync();
            tagDao.deleteAllTagsSync();
            categoryDao.deleteAllCustomCategoriesSync();
            SmartTaskDatabase.seedDefaultCategoriesIfNeeded(categoryDao);
        });
    }

    public SmartTaskDatabase getDatabase() {
        return database;
    }

    public AppExecutors getExecutors() {
        return executors;
    }

    public static List<String> parseCommaSeparatedTags(@Nullable String input) {
        List<String> result = new ArrayList<>();
        if (input == null || input.trim().isEmpty()) {
            return result;
        }
        String[] parts = input.split("[,،]");
        for (String part : parts) {
            String cleaned = InputSanitizer.sanitizeTagName(part);
            if (!cleaned.isEmpty()) {
                result.add(cleaned);
            }
        }
        return result;
    }
}

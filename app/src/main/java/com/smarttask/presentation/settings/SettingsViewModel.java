package com.smarttask.presentation.settings;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.security.BackupExportImportManager;
import com.smarttask.security.SafeLogger;
import com.smarttask.utils.SettingsPreferences;

import java.util.List;

/**
 * ViewModel for SettingsFragment managing personalization preferences, custom categories,
 * encrypted/JSON backup export & restore, and full local data wipe.
 */
public class SettingsViewModel extends ViewModel {

    public interface BackupCallback {
        void onSuccess(int affectedTasks);
        void onError();
    }

    private final TaskRepository taskRepository;
    private final CategoryRepository categoryRepository;
    private final SettingsPreferences settingsPreferences;
    private final BackupExportImportManager backupManager;

    public SettingsViewModel(@NonNull Application application,
                             @NonNull TaskRepository taskRepository,
                             @NonNull CategoryRepository categoryRepository,
                             @NonNull SettingsPreferences settingsPreferences) {
        this.taskRepository = taskRepository;
        this.categoryRepository = categoryRepository;
        this.settingsPreferences = settingsPreferences;
        this.backupManager = new BackupExportImportManager(application, taskRepository);
    }

    public SettingsPreferences getSettingsPreferences() {
        return settingsPreferences;
    }

    public LiveData<List<CategoryEntity>> observeCategories() {
        return categoryRepository.observeAllCategories();
    }

    public void createCustomCategory(String name, String colorHex, CategoryRepository.Callback<ValidationResult> callback) {
        categoryRepository.createCustomCategory(name, colorHex, "ic_cat_custom", callback);
    }

    public void renameCustomCategory(long categoryId, String newName, String colorHex, @Nullable CategoryRepository.Callback<ValidationResult> callback) {
        categoryRepository.renameCategory(categoryId, newName, colorHex, callback);
    }

    public void deleteCustomCategory(long categoryId, @Nullable Runnable onComplete) {
        categoryRepository.deleteCustomCategorySafely(categoryId, onComplete);
    }

    public void exportBackup(@NonNull Uri destinationUri,
                             @Nullable char[] passphrase,
                             @NonNull BackupCallback callback) {
        taskRepository.getExecutors().diskIO().execute(() -> {
            try {
                backupManager.exportToUriSync(destinationUri, passphrase);
                taskRepository.getExecutors().mainThread().execute(() -> callback.onSuccess(0));
            } catch (Exception e) {
                SafeLogger.e("SettingsVM", "Backup export failed", e);
                taskRepository.getExecutors().mainThread().execute(callback::onError);
            } finally {
                if (passphrase != null) java.util.Arrays.fill(passphrase, (char) 0);
            }
        });
    }

    public void importBackup(@NonNull Uri sourceUri,
                             @Nullable char[] passphrase,
                             boolean replaceExistingData,
                             @NonNull BackupCallback callback) {
        taskRepository.getExecutors().diskIO().execute(() -> {
            try {
                int count = backupManager.importFromUriSync(sourceUri, passphrase, replaceExistingData);
                taskRepository.getExecutors().mainThread().execute(() -> callback.onSuccess(count));
            } catch (Exception e) {
                SafeLogger.e("SettingsVM", "Backup import failed", e);
                taskRepository.getExecutors().mainThread().execute(callback::onError);
            } finally {
                if (passphrase != null) java.util.Arrays.fill(passphrase, (char) 0);
            }
        });
    }

    public void wipeAllLocalData(@Nullable Runnable onComplete) {
        taskRepository.wipeAllData(onComplete);
    }
}

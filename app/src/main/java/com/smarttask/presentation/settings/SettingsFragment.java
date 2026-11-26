package com.smarttask.presentation.settings;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.smarttask.BuildConfig;
import com.smarttask.R;
import com.smarttask.databinding.DialogBackupWarningBinding;
import com.smarttask.databinding.FragmentSettingsBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.smarttask.notifications.NotificationHelper;
import com.smarttask.utils.LocaleHelper;
import com.smarttask.utils.SettingsPreferences;
import com.smarttask.utils.ViewModelFactory;

import java.time.DayOfWeek;

/**
 * Settings screen providing bilingual language switching (Persian/English), calendar system selection
 * (Auto/Gregorian/Jalali), Light/Dark/System themes, notification permission handling, defaults,
 * SAF AES-256-GCM / JSON backup & restore, privacy notice, and confirmed local data wipe.
 */
public class SettingsFragment extends Fragment {

    private static final int[] REMINDER_OFFSETS = {0, 15, 60, 1440};
    private static final DayOfWeek[] WEEK_START_DAYS = {
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY,
            DayOfWeek.MONDAY
    };

    private FragmentSettingsBinding binding;
    private SettingsViewModel viewModel;

    private final ActivityResultLauncher<String> requestNotificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                refreshPermissionStatusUi();
            });

    private final ActivityResultLauncher<String> createBackupDocumentLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) showBackupDialog(true, uri);
            });

    private final ActivityResultLauncher<String[]> openBackupDocumentLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) showBackupDialog(false, uri);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(SettingsViewModel.class);

        bindAppearanceAndLanguageControls();
        bindTaskAndReminderDefaultControls();
        bindBackupAndPrivacyControls();
        refreshPermissionStatusUi();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPermissionStatusUi();
    }

    private void bindAppearanceAndLanguageControls() {
        SettingsPreferences prefs = viewModel.getSettingsPreferences();

        // Language RadioGroup
        if (prefs.isPersianLanguage()) {
            binding.rbLangPersian.setChecked(true);
        } else if (prefs.isChineseLanguage()) {
            binding.rbLangChinese.setChecked(true);
        } else {
            binding.rbLangEnglish.setChecked(true);
        }
        binding.rgLanguageMode.setOnCheckedChangeListener((group, checkedId) -> {
            String targetLang;
            if (checkedId == R.id.rb_lang_persian) {
                targetLang = SettingsPreferences.LANG_PERSIAN;
            } else if (checkedId == R.id.rb_lang_chinese) {
                targetLang = SettingsPreferences.LANG_CHINESE;
            } else {
                targetLang = SettingsPreferences.LANG_ENGLISH;
            }
            if (!targetLang.equalsIgnoreCase(prefs.getLanguageCode())) {
                LocaleHelper.setApplicationLanguage(requireContext(), targetLang);
                requireActivity().recreate();
            }
        });

        // Calendar System RadioGroup
        String calType = prefs.getCalendarType();
        if (SettingsPreferences.CALENDAR_GREGORIAN.equals(calType)) {
            binding.rbCalGregorian.setChecked(true);
        } else if (SettingsPreferences.CALENDAR_JALALI.equals(calType)) {
            binding.rbCalJalali.setChecked(true);
        } else {
            binding.rbCalAuto.setChecked(true);
        }
        binding.rgCalendarMode.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rb_cal_gregorian) {
                prefs.setCalendarType(SettingsPreferences.CALENDAR_GREGORIAN);
            } else if (checkedId == R.id.rb_cal_jalali) {
                prefs.setCalendarType(SettingsPreferences.CALENDAR_JALALI);
            } else {
                prefs.setCalendarType(SettingsPreferences.CALENDAR_AUTO);
            }
        });

        // Theme RadioGroup
        int nightMode = prefs.getNightMode();
        if (nightMode == AppCompatDelegate.MODE_NIGHT_NO) {
            binding.rbThemeLight.setChecked(true);
        } else if (nightMode == AppCompatDelegate.MODE_NIGHT_YES) {
            binding.rbThemeDark.setChecked(true);
        } else {
            binding.rbThemeSystem.setChecked(true);
        }
        binding.rgThemeMode.setOnCheckedChangeListener((group, checkedId) -> {
            int newMode;
            if (checkedId == R.id.rb_theme_light) {
                newMode = AppCompatDelegate.MODE_NIGHT_NO;
            } else if (checkedId == R.id.rb_theme_dark) {
                newMode = AppCompatDelegate.MODE_NIGHT_YES;
            } else {
                newMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            }
            if (newMode != prefs.getNightMode()) {
                prefs.setNightMode(newMode);
                AppCompatDelegate.setDefaultNightMode(newMode);
            }
        });

        boolean dynamicAvailable = com.google.android.material.color.DynamicColors.isDynamicColorAvailable();
        binding.switchDynamicColor.setVisibility(dynamicAvailable ? View.VISIBLE : View.GONE);
        binding.switchDynamicColor.setChecked(prefs.isDynamicColorEnabled());
        binding.switchDynamicColor.setOnCheckedChangeListener((button, enabled) -> {
            if (enabled != prefs.isDynamicColorEnabled()) {
                prefs.setDynamicColorEnabled(enabled);
                requireActivity().recreate();
            }
        });
    }

    private void bindTaskAndReminderDefaultControls() {
        SettingsPreferences prefs = viewModel.getSettingsPreferences();

        binding.showTitles.setChecked(prefs.getShowReminderTitles());
        binding.showTitles.setOnCheckedChangeListener((button, enabled) -> prefs.setShowReminderTitles(enabled));
        binding.reduceMotion.setChecked(prefs.getReduceMotion());
        binding.reduceMotion.setOnCheckedChangeListener((button, enabled) -> prefs.setReduceMotion(enabled));
        binding.switchSettingsNotifications.setChecked(prefs.isNotificationsEnabled());
        binding.switchSettingsNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setNotificationsEnabled(isChecked);
            refreshPermissionStatusUi();
        });

        binding.btnRequestNotifPermission.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        // Default Priority Spinner
        String[] priorities = {
                getString(R.string.priority_low),
                getString(R.string.priority_medium),
                getString(R.string.priority_high),
                getString(R.string.priority_urgent)
        };
        ArrayAdapter<String> prioAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                priorities
        );
        binding.spinnerDefaultPriority.setAdapter(prioAdapter);
        binding.spinnerDefaultPriority.setSelection(prefs.getDefaultPriorityLevel());
        binding.spinnerDefaultPriority.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.setDefaultPriorityLevel(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Default Reminder Spinner
        String[] reminders = {
                getString(R.string.reminder_at_deadline),
                getString(R.string.reminder_15_min),
                getString(R.string.reminder_1_hour),
                getString(R.string.reminder_1_day)
        };
        ArrayAdapter<String> remAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                reminders
        );
        binding.spinnerDefaultReminder.setAdapter(remAdapter);
        int currentRemMinutes = prefs.getDefaultReminderOffsetMinutes();
        int remSelection = 1;
        for (int i = 0; i < REMINDER_OFFSETS.length; i++) {
            if (REMINDER_OFFSETS[i] == currentRemMinutes) {
                remSelection = i;
                break;
            }
        }
        binding.spinnerDefaultReminder.setSelection(remSelection);
        binding.spinnerDefaultReminder.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < REMINDER_OFFSETS.length) {
                    prefs.setDefaultReminderOffsetMinutes(REMINDER_OFFSETS[position]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Start of Week Spinner
        String[] weekDays = {
                getString(R.string.week_start_saturday),
                getString(R.string.week_start_sunday),
                getString(R.string.week_start_monday)
        };
        ArrayAdapter<String> weekAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                weekDays
        );
        binding.spinnerStartOfWeek.setAdapter(weekAdapter);
        DayOfWeek savedDow = prefs.getFirstDayOfWeek();
        int dowSelection = 2;
        for (int i = 0; i < WEEK_START_DAYS.length; i++) {
            if (WEEK_START_DAYS[i] == savedDow) {
                dowSelection = i;
                break;
            }
        }
        binding.spinnerStartOfWeek.setSelection(dowSelection);
        binding.spinnerStartOfWeek.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < WEEK_START_DAYS.length) {
                    prefs.setFirstDayOfWeek(WEEK_START_DAYS[position]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        binding.switch24hTime.setChecked(prefs.isUse24HourTime());
        binding.switch24hTime.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.setUse24HourTime(isChecked));

        binding.btnManageCategories.setOnClickListener(v ->
                new CategoryManagerDialogFragment().show(getChildFragmentManager(), CategoryManagerDialogFragment.TAG));
    }

    private void bindBackupAndPrivacyControls() {
        binding.btnExportBackup.setOnClickListener(v -> createBackupDocumentLauncher.launch("rovelia_backup.json"));
        binding.btnImportBackup.setOnClickListener(v -> openBackupDocumentLauncher.launch(new String[]{"*/*"}));
        binding.btnDeleteAllData.setOnClickListener(v -> showConfirmWipeDialog());
        binding.btnPrivacyAbout.setOnClickListener(v -> showPrivacyDialog());

        binding.tvAppVersion.setText(getString(R.string.settings_version_format, BuildConfig.VERSION_NAME));
    }

    private void refreshPermissionStatusUi() {
        if (binding == null) return;
        boolean hasPerm = NotificationHelper.hasNotificationPermission(requireContext());
        if (hasPerm) {
            binding.tvPermissionStatus.setText(R.string.settings_permission_status_granted);
            binding.btnRequestNotifPermission.setVisibility(View.GONE);
        } else {
            binding.tvPermissionStatus.setText(R.string.settings_permission_status_denied);
            binding.btnRequestNotifPermission.setVisibility(
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? View.VISIBLE : View.GONE
            );
        }
    }

    private void showBackupDialog(boolean isExport, android.net.Uri uri) {
        DialogBackupWarningBinding dialogBinding = DialogBackupWarningBinding.inflate(LayoutInflater.from(requireContext()));
        dialogBinding.tvBackupWarningBody.setText(isExport ? R.string.backup_export_warning : R.string.backup_import_warning);
        dialogBinding.cbBackupReplaceExisting.setVisibility(isExport ? View.GONE : View.VISIBLE);

        dialogBinding.cbPlainExport.setVisibility(isExport ? View.VISIBLE : View.GONE);
        dialogBinding.cbPlainExport.setOnCheckedChangeListener((button, plain) ->
                dialogBinding.etBackupPassphrase.setEnabled(!plain));

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(isExport ? R.string.backup_export_dialog_title : R.string.backup_import_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, null)
                .create();
        if (dialog.getWindow() != null) {
            // Keep the passphrase out of screenshots and the recent-apps thumbnail.
            dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
        dialog.show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            android.text.Editable input = dialogBinding.etBackupPassphrase.getText();
            boolean plain = isExport && dialogBinding.cbPlainExport.isChecked();
            int length = input == null ? 0 : input.length();
            if (isExport && !plain && length < com.smarttask.security.KeystoreCryptoManager.MIN_EXPORT_PASSPHRASE) {
                dialogBinding.etBackupPassphrase.setError(getString(R.string.backup_min_length));
                return;
            }
            char[] pass = null;
            if (!plain && length > 0) {
                pass = new char[length];
                input.getChars(0, length, pass, 0);
            }
            if (input != null) input.clear();
            boolean replace = dialogBinding.cbBackupReplaceExisting.isChecked();
            dialog.dismiss();
            SettingsViewModel.BackupCallback callback = new SettingsViewModel.BackupCallback() {
                @Override public void onSuccess(int count) {
                    if (binding == null) return;
                    String message = isExport ? getString(R.string.backup_export_success)
                            : getString(R.string.backup_import_success, count);
                    Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                }
                @Override public void onError() {
                    if (binding != null) Snackbar.make(binding.getRoot(), R.string.backup_error_message, Snackbar.LENGTH_LONG).show();
                }
            };
            if (isExport) viewModel.exportBackup(uri, pass, callback);
            else viewModel.importBackup(uri, pass, replace, callback);
        });
    }

    private void showConfirmWipeDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.wipe_dialog_title)
                .setMessage(R.string.wipe_dialog_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        viewModel.wipeAllLocalData(() -> {
                            if (isAdded() && binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.wipe_success_message, Snackbar.LENGTH_LONG).show();
                            }
                        }))
                .show();
    }

    private void showPrivacyDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.privacy_dialog_title)
                .setMessage(R.string.privacy_dialog_body)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

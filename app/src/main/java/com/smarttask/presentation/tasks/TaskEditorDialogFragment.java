package com.smarttask.presentation.tasks;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.smarttask.R;
import com.smarttask.databinding.DialogTaskEditorBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.smarttask.data.entity.CategoryEntity;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.data.repository.TaskRepository;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.domain.usecase.SaveTaskUseCase;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.SettingsPreferences;
import com.smarttask.utils.ViewModelFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import com.smarttask.domain.model.RepeatSchedule;

/**
 * DialogFragment providing a validated form to create or edit a task, including category,
 * priority, status, deadline date/time, all-day toggle, tags, and reminder offset.
 */
public class TaskEditorDialogFragment extends DialogFragment {

    public static final String TAG = "TaskEditorDialogFragment";
    private static final String ARG_TASK_ID = "arg_task_id";
    private static final String ARG_PRESET_DATE_MILLIS = "arg_preset_date_millis";

    private static final int[] REMINDER_OFFSETS_MINUTES = {0, 15, 60, 1440};

    private DialogTaskEditorBinding binding;
    private TaskEditorViewModel viewModel;
    private final List<CategoryEntity> availableCategories = new ArrayList<>();

    private long editingTaskId = -1L;
    private long existingCreatedAt = 0L;
    @Nullable
    private Long existingCompletedAt = null;
    @Nullable
    private LocalDate selectedDueDate = null;
    @NonNull
    private LocalTime selectedDueTime = LocalTime.of(9, 0);
    private boolean hasLoadedExistingTask = false;
    @Nullable
    private Long originalDueMillis = null;
    private boolean originalAllDay = false;

    public static TaskEditorDialogFragment newInstance(long taskId, @Nullable Long presetDateMillis) {
        TaskEditorDialogFragment fragment = new TaskEditorDialogFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_TASK_ID, taskId);
        if (presetDateMillis != null) {
            args.putLong(ARG_PRESET_DATE_MILLIS, presetDateMillis);
        }
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = DialogTaskEditorBinding.inflate(LayoutInflater.from(requireContext()));
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(TaskEditorViewModel.class);

        if (getArguments() != null) {
            editingTaskId = getArguments().getLong(ARG_TASK_ID, -1L);
            if (getArguments().containsKey(ARG_PRESET_DATE_MILLIS) && editingTaskId <= 0L) {
                long preset = getArguments().getLong(ARG_PRESET_DATE_MILLIS);
                selectedDueDate = DateTimeUtils.epochMillisToLocalDate(preset, ZoneId.systemDefault());
            }
        }

        setupStaticSpinners();
        setupDeadlineAndReminderControls();
        observeCategoriesAndTask();

        binding.btnSaveTask.setEnabled(editingTaskId <= 0 || hasLoadedExistingTask);
        binding.btnCancelTask.setOnClickListener(v -> dismiss());
        binding.btnSaveTask.setOnClickListener(v -> attemptSaveTask());

        return new MaterialAlertDialogBuilder(requireContext())
                .setView(binding.getRoot())
                .create();
    }

    private void setupStaticSpinners() {
        SettingsPreferences prefs = viewModel.getSettingsPreferences();

        binding.repeatControls.setVisibility(editingTaskId > 0 ? View.GONE : View.VISIBLE);
        binding.spinnerRepeat.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, new String[]{getString(R.string.repeat_once),
                getString(R.string.repeat_daily), getString(R.string.repeat_weekly)}));

        // Priority Spinner (Low, Medium, High, Urgent)
        String[] priorityLabels = {
                getString(R.string.priority_low),
                getString(R.string.priority_medium),
                getString(R.string.priority_high),
                getString(R.string.priority_urgent)
        };
        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                priorityLabels
        );
        binding.spinnerPriority.setAdapter(priorityAdapter);
        binding.spinnerPriority.setSelection(prefs.getDefaultPriorityLevel());

        // Status Spinner (Pending, In Progress, Completed)
        String[] statusLabels = {
                getString(R.string.status_pending),
                getString(R.string.status_in_progress),
                getString(R.string.status_completed)
        };
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                statusLabels
        );
        binding.spinnerStatus.setAdapter(statusAdapter);

        // Reminder Offset Spinner
        String[] reminderLabels = {
                getString(R.string.reminder_at_deadline),
                getString(R.string.reminder_15_min),
                getString(R.string.reminder_1_hour),
                getString(R.string.reminder_1_day)
        };
        ArrayAdapter<String> reminderAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                reminderLabels
        );
        binding.spinnerReminderOffset.setAdapter(reminderAdapter);
        setReminderOffsetSpinnerByMinutes(prefs.getDefaultReminderOffsetMinutes());
    }

    private void setupDeadlineAndReminderControls() {
        binding.tvEditorDialogTitle.setText(
                editingTaskId > 0L ? R.string.editor_title_edit : R.string.editor_title_create
        );

        binding.btnPickDate.setOnClickListener(v -> {
            LocalDate base = selectedDueDate != null ? selectedDueDate : LocalDate.now();
            TaskDatePicker.show(requireContext(), base, viewModel.getSettingsPreferences(), date -> {
                selectedDueDate = date;
                refreshDeadlineDisplay();
            });
        });

        binding.btnPickTime.setOnClickListener(v -> {
            boolean is24Hour = viewModel.getSettingsPreferences().isUse24HourTime();
            TimePickerDialog dialog = new TimePickerDialog(
                    requireContext(),
                    (view, hourOfDay, minute) -> {
                        selectedDueTime = LocalTime.of(hourOfDay, minute);
                        if (selectedDueDate == null) {
                            selectedDueDate = LocalDate.now();
                        }
                        binding.cbAllDay.setChecked(false);
                        refreshDeadlineDisplay();
                    },
                    selectedDueTime.getHour(),
                    selectedDueTime.getMinute(),
                    is24Hour
            );
            dialog.show();
        });

        binding.cbAllDay.setOnCheckedChangeListener((buttonView, isChecked) -> {
            binding.btnPickTime.setEnabled(!isChecked);
            refreshDeadlineDisplay();
        });

        binding.btnClearDeadline.setOnClickListener(v -> {
            selectedDueDate = null;
            binding.switchReminderEnabled.setChecked(false);
            refreshDeadlineDisplay();
        });

        binding.switchReminderEnabled.setOnCheckedChangeListener((buttonView, isChecked) ->
                binding.spinnerReminderOffset.setEnabled(isChecked));
        binding.spinnerReminderOffset.setEnabled(binding.switchReminderEnabled.isChecked());

        refreshDeadlineDisplay();
    }

    private void observeCategoriesAndTask() {
        viewModel.observeCategories().observe(this, categories -> {
            availableCategories.clear();
            if (categories != null) {
                availableCategories.addAll(categories);
            }
            List<String> catNames = new ArrayList<>(availableCategories.size());
            for (CategoryEntity cat : availableCategories) {
                catNames.add(CategoryRepository.getLocalizedCategoryName(requireContext(), cat));
            }
            ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_dropdown_item,
                    catNames
            );
            binding.spinnerCategory.setAdapter(catAdapter);

            if (editingTaskId > 0L && !hasLoadedExistingTask) {
                loadExistingTask(editingTaskId);
            }
        });
    }

    private void loadExistingTask(long taskId) {
        viewModel.observeTaskById(taskId).observe(this, details -> {
            if (details == null || details.getTask() == null || hasLoadedExistingTask) {
                return;
            }
            hasLoadedExistingTask = true;
            binding.btnSaveTask.setEnabled(true);
            TaskEntity task = details.getTask();
            existingCreatedAt = task.getCreatedAt();
            existingCompletedAt = task.getCompletedAt();

            binding.etTaskTitle.setText(task.getTitle());
            binding.etTaskDescription.setText(task.getDescription());
            binding.spinnerPriority.setSelection(Math.max(0, Math.min(3, task.getPriority())));

            int statusIdx = task.getStatus() == TaskStatus.COMPLETED.getCode()
                    ? 2
                    : (task.getStatus() == TaskStatus.IN_PROGRESS.getCode() ? 1 : 0);
            binding.spinnerStatus.setSelection(statusIdx);

            if (task.getCategoryId() != null) {
                for (int i = 0; i < availableCategories.size(); i++) {
                    if (availableCategories.get(i).getId() == task.getCategoryId()) {
                        binding.spinnerCategory.setSelection(i);
                        break;
                    }
                }
            }

            originalDueMillis = task.getDueDateTime();
            originalAllDay = task.isAllDay();
            if (originalDueMillis != null) {
                ZonedDateTime zdt = Instant.ofEpochMilli(originalDueMillis).atZone(ZoneId.systemDefault());
                selectedDueDate = zdt.toLocalDate();
                selectedDueTime = zdt.toLocalTime();
            } else {
                selectedDueDate = null;
            }
            binding.cbAllDay.setChecked(task.isAllDay());
            binding.switchReminderEnabled.setChecked(task.isReminderEnabled());
            setReminderOffsetSpinnerByMinutes(task.getReminderOffsetMinutes());

            List<TagEntity> tags = details.getTags();
            if (tags != null && !tags.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < tags.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(tags.get(i).getName());
                }
                binding.etTaskTags.setText(sb.toString());
            }

            refreshDeadlineDisplay();
        });
    }

    private void setReminderOffsetSpinnerByMinutes(int minutes) {
        for (int i = 0; i < REMINDER_OFFSETS_MINUTES.length; i++) {
            if (REMINDER_OFFSETS_MINUTES[i] == minutes) {
                binding.spinnerReminderOffset.setSelection(i);
                return;
            }
        }
        binding.spinnerReminderOffset.setSelection(1); // 15 min default
    }

    private void refreshDeadlineDisplay() {
        if (binding == null) {
            return;
        }
        if (selectedDueDate == null) {
            binding.tvSelectedDeadline.setText(R.string.editor_no_deadline_set);
            return;
        }
        SettingsPreferences prefs = viewModel.getSettingsPreferences();
        LocalTime effectiveTime = binding.cbAllDay.isChecked() ? LocalTime.of(9, 0) : selectedDueTime;
        long millis = DateTimeUtils.localDateTimeToEpochMillis(selectedDueDate, effectiveTime, ZoneId.systemDefault());
        String formatted = DateTimeUtils.formatDeadline(
                millis,
                binding.cbAllDay.isChecked(),
                ZoneId.systemDefault(),
                prefs.shouldUseJalaliCalendar(),
                prefs.isUse24HourTime(),
                prefs.isPersianLanguage()
        );
        binding.tvSelectedDeadline.setText(formatted);
    }

    private void attemptSaveTask() {
        binding.tilTaskTitle.setError(null);
        binding.tvEditorError.setVisibility(View.GONE);

        String rawTitle = binding.etTaskTitle.getText() != null ? binding.etTaskTitle.getText().toString() : "";
        String rawDesc = binding.etTaskDescription.getText() != null ? binding.etTaskDescription.getText().toString() : "";
        String rawTags = binding.etTaskTags.getText() != null ? binding.etTaskTags.getText().toString() : "";

        int priorityLevel = binding.spinnerPriority.getSelectedItemPosition();
        if (!TaskPriority.isValidLevel(priorityLevel)) {
            priorityLevel = TaskPriority.MEDIUM.getLevel();
        }

        int statusSpinnerIdx = binding.spinnerStatus.getSelectedItemPosition();
        int statusCode = statusSpinnerIdx == 2
                ? TaskStatus.COMPLETED.getCode()
                : (statusSpinnerIdx == 1 ? TaskStatus.IN_PROGRESS.getCode() : TaskStatus.PENDING.getCode());

        Long categoryId = null;
        int catIdx = binding.spinnerCategory.getSelectedItemPosition();
        if (catIdx >= 0 && catIdx < availableCategories.size()) {
            categoryId = availableCategories.get(catIdx).getId();
        }

        boolean isAllDay = binding.cbAllDay.isChecked();
        Long dueMillis = resolveDueMillis(selectedDueDate, selectedDueTime, isAllDay,
                originalDueMillis, originalAllDay, ZoneId.systemDefault());

        boolean reminderEnabled = binding.switchReminderEnabled.isChecked();
        int reminderIdx = Math.max(0, Math.min(REMINDER_OFFSETS_MINUTES.length - 1, binding.spinnerReminderOffset.getSelectedItemPosition()));
        int reminderOffsetMinutes = REMINDER_OFFSETS_MINUTES[reminderIdx];

        long now = System.currentTimeMillis();
        TaskEntity draft = new TaskEntity(
                editingTaskId > 0L ? editingTaskId : 0L,
                rawTitle,
                rawDesc,
                categoryId,
                priorityLevel,
                statusCode,
                dueMillis,
                isAllDay,
                existingCreatedAt > 0L ? existingCreatedAt : now,
                now,
                statusCode == TaskStatus.COMPLETED.getCode()
                        ? (existingCompletedAt != null ? existingCompletedAt : now)
                        : null,
                reminderEnabled,
                reminderOffsetMinutes
        );

        List<String> parsedTags = TaskRepository.parseCommaSeparatedTags(rawTags);
        RepeatSchedule schedule = RepeatSchedule.values()[binding.spinnerRepeat.getSelectedItemPosition()];
        if (schedule != RepeatSchedule.ONCE && dueMillis == null) {
            binding.tvEditorError.setText(R.string.repeat_date);
            binding.tvEditorError.setVisibility(View.VISIBLE);
            return;
        }
        binding.btnSaveTask.setEnabled(false);
        viewModel.saveTask(draft, parsedTags, schedule, new SaveTaskUseCase.Callback() {
            @Override
            public void onSaved(long taskId) {
                if (isAdded()) {
                    dismissAllowingStateLoss();
                }
            }

            @Override
            public void onValidationError(ValidationResult.ErrorType errorType) {
                if (!isAdded() || binding == null) {
                    return;
                }
                binding.btnSaveTask.setEnabled(true);
                showValidationError(errorType);
            }
        });
    }

    // Keep the exact instant for unchanged deadlines, including DST overlaps.
    @Nullable
    static Long resolveDueMillis(@Nullable LocalDate date, @NonNull LocalTime time,
                                 boolean allDay, @Nullable Long originalMillis,
                                 boolean originalAllDay, @NonNull ZoneId zone) {
        if (date == null) return null;
        if (originalMillis != null && allDay == originalAllDay) {
            ZonedDateTime original = Instant.ofEpochMilli(originalMillis).atZone(zone);
            if (date.equals(original.toLocalDate()) && (allDay || time.equals(original.toLocalTime()))) {
                return originalMillis;
            }
        }
        return DateTimeUtils.localDateTimeToEpochMillis(date, allDay ? LocalTime.of(9, 0) : time, zone);
    }

    private void showValidationError(ValidationResult.ErrorType errorType) {
        switch (errorType) {
            case STORAGE_ERROR:
                binding.tvEditorError.setText(R.string.save_failed);
                binding.tvEditorError.setVisibility(View.VISIBLE);
                break;
            case EMPTY_TITLE:
                binding.tilTaskTitle.setError(getString(R.string.error_empty_title));
                break;
            case TITLE_TOO_LONG:
                binding.tilTaskTitle.setError(getString(R.string.error_title_too_long));
                break;
            case DESCRIPTION_TOO_LONG:
                binding.tvEditorError.setText(R.string.error_desc_too_long);
                binding.tvEditorError.setVisibility(View.VISIBLE);
                break;
            case REMINDER_WITHOUT_DEADLINE:
                binding.tvEditorError.setText(R.string.error_reminder_needs_deadline);
                binding.tvEditorError.setVisibility(View.VISIBLE);
                break;
            case INVALID_DEADLINE:
            default:
                binding.tvEditorError.setText(R.string.error_invalid_deadline);
                binding.tvEditorError.setVisibility(View.VISIBLE);
                break;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

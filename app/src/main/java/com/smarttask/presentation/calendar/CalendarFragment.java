package com.smarttask.presentation.calendar;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.smarttask.R;
import com.smarttask.databinding.FragmentCalendarBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.presentation.common.TaskAdapter;
import com.smarttask.presentation.tasks.TaskEditorDialogFragment;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.SettingsPreferences;
import com.smarttask.utils.ViewModelFactory;

import java.time.DayOfWeek;

/**
 * Calendar screen displaying a monthly Gregorian or Jalali calendar grid with task status indicators
 * and a daily agenda list for the selected date.
 */
public class CalendarFragment extends Fragment implements TaskAdapter.TaskActionListener {

    private FragmentCalendarBinding binding;
    private CalendarViewModel viewModel;
    private CalendarGridAdapter gridAdapter;
    private TaskAdapter dayTasksAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCalendarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(CalendarViewModel.class);

        gridAdapter = new CalendarGridAdapter(date -> viewModel.selectDate(date));
        binding.rvCalendarGrid.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        binding.rvCalendarGrid.setAdapter(gridAdapter);

        dayTasksAdapter = new TaskAdapter(this, false);
        binding.rvSelectedDayTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSelectedDayTasks.setAdapter(dayTasksAdapter);

        binding.btnPrevMonth.setOnClickListener(v -> viewModel.navigateMonth(-1));
        binding.btnNextMonth.setOnClickListener(v -> viewModel.navigateMonth(1));
        binding.btnCalendarToday.setOnClickListener(v -> viewModel.jumpToToday());

        populateWeekdayHeaders();
        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        populateWeekdayHeaders();
        viewModel.refreshForPreferenceChanges();
    }

    private void populateWeekdayHeaders() {
        if (binding == null) return;
        binding.layoutWeekdayHeaders.removeAllViews();
        SettingsPreferences prefs = viewModel.getSettingsPreferences();
        DayOfWeek startDay = prefs.getFirstDayOfWeek();
        boolean isPersian = prefs.isPersianLanguage();

        for (int i = 0; i < 7; i++) {
            int dayVal = ((startDay.getValue() - 1 + i) % 7) + 1;
            DayOfWeek dow = DayOfWeek.of(dayVal);
            TextView tv = new TextView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(lp);
            tv.setGravity(Gravity.CENTER);
            tv.setText(DateTimeUtils.getWeekdayShortLabel(dow, isPersian));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurfaceVariant));
            tv.setTextSize(12f);
            binding.layoutWeekdayHeaders.addView(tv);
        }
    }

    private void observeViewModel() {
        viewModel.observeCalendarState().observe(getViewLifecycleOwner(), state -> {
            if (binding == null || state == null) return;
            binding.tvCalendarMonthTitle.setText(state.monthTitle);
            gridAdapter.submitList(state.gridDays);

            SettingsPreferences prefs = viewModel.getSettingsPreferences();
            String formattedDay = DateTimeUtils.formatDate(
                    state.selectedDate,
                    prefs.shouldUseJalaliCalendar(),
                    prefs.isPersianLanguage()
            );
            binding.tvSelectedDayHeader.setText(getString(R.string.calendar_selected_day_tasks, formattedDay));

            dayTasksAdapter.submitList(state.selectedDayTasks);
            boolean empty = state.selectedDayTasks.isEmpty();
            binding.tvCalendarEmptyDay.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvSelectedDayTasks.setVisibility(empty ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    public void onToggleCompleted(@NonNull TaskWithDetails taskWithDetails, boolean isCompleted) {
        if (taskWithDetails.getTask() == null) return;
        long taskId = taskWithDetails.getTask().getId();
        viewModel.toggleTaskCompletion(taskId, isCompleted, () -> {
            if (!isAdded() || binding == null) return;
            int msgRes = isCompleted ? R.string.task_completed_snackbar : R.string.task_reopened_snackbar;
            Snackbar.make(binding.getRoot(), msgRes, Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_undo, v -> viewModel.toggleTaskCompletion(taskId, !isCompleted, null))
                    .show();
        });
    }

    @Override
    public void onEditTask(@NonNull TaskWithDetails taskWithDetails) {
        if (taskWithDetails.getTask() == null) return;
        TaskEditorDialogFragment.newInstance(taskWithDetails.getTask().getId(), null)
                .show(getChildFragmentManager(), TaskEditorDialogFragment.TAG);
    }

    @Override
    public void onDeleteTask(@NonNull TaskWithDetails taskWithDetails) {
        if (taskWithDetails.getTask() == null) return;
        long taskId = taskWithDetails.getTask().getId();
        String title = taskWithDetails.getTask().getTitle();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_task_title)
                .setMessage(getString(R.string.dialog_delete_task_message, title))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        viewModel.deleteTask(taskId, () -> {
                            if (isAdded() && binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.task_deleted_snackbar, Snackbar.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

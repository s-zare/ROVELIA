package com.smarttask.presentation.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.smarttask.R;
import com.smarttask.databinding.FragmentDashboardBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.presentation.common.TaskAdapter;
import com.smarttask.presentation.tasks.TaskEditorDialogFragment;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.SettingsPreferences;
import com.smarttask.utils.ViewModelFactory;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Dashboard home screen presenting a personalized greeting, localized date (Gregorian or Jalali),
 * completion ring, 4 summary counters, and Today / High-Priority / Upcoming task sections.
 */
public class DashboardFragment extends Fragment implements AgendaAdapter.Actions {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;

    private LocalDate renderedDay;
    private AgendaAdapter todayAdapter;
    private final Runnable refreshMinute = new Runnable() {
        @Override public void run() {
            if (binding == null) return;
            viewModel.refreshClock();
            bindGreetingAndDate();
            binding.getRoot().postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L);
        }
    };
    private TaskAdapter highPriorityAdapter;
    private TaskAdapter upcomingAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(DashboardViewModel.class);

        if (savedInstanceState != null && savedInstanceState.containsKey("selected_day")) {
            viewModel.selectDay(LocalDate.ofEpochDay(savedInstanceState.getLong("selected_day")));
        }
        todayAdapter = new AgendaAdapter(this, viewModel.getSettingsPreferences());
        binding.weekBack.setOnClickListener(v -> selectDay(viewModel.getSelectedDay().minusWeeks(1)));
        binding.weekNext.setOnClickListener(v -> selectDay(viewModel.getSelectedDay().plusWeeks(1)));
        binding.today.setOnClickListener(v -> selectDay(LocalDate.now()));
        highPriorityAdapter = new TaskAdapter(this, true);
        upcomingAdapter = new TaskAdapter(this, true);

        binding.rvTodayTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTodayTasks.setAdapter(todayAdapter);

        binding.rvHighPriorityTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHighPriorityTasks.setAdapter(highPriorityAdapter);

        binding.rvUpcomingTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvUpcomingTasks.setAdapter(upcomingAdapter);

        observeDashboard();
    }

    @Override
    public void onResume() {
        super.onResume();
        renderedDay = null;
        refreshMinute.run();
    }

    @Override public void onPause() {
        binding.getRoot().removeCallbacks(refreshMinute);
        super.onPause();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (viewModel != null && !viewModel.getSelectedDay().equals(LocalDate.now())) {
            out.putLong("selected_day", viewModel.getSelectedDay().toEpochDay());
        }
    }

    public long getPresetDayMillis() {
        return DateTimeUtils.startOfDayMillis(viewModel.getSelectedDay(), java.time.ZoneId.systemDefault());
    }

    private void selectDay(LocalDate day) {
        viewModel.selectDay(day);
        bindGreetingAndDate();
        if (!viewModel.getSettingsPreferences().getReduceMotion() && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            binding.layoutSectionToday.setAlpha(0.7f);
            binding.layoutSectionToday.animate().alpha(1f).setDuration(160).start();
        }
    }

    private void drawWeek(SettingsPreferences prefs) {
        LocalDate selected = viewModel.getSelectedDay();
        if (selected.equals(renderedDay)) return;
        renderedDay = selected;
        LocalDate start = selected.with(java.time.temporal.TemporalAdjusters.previousOrSame(prefs.getFirstDayOfWeek()));
        boolean fa = prefs.isPersianLanguage();
        binding.weekStrip.removeAllViews();
        for (int i = 0; i < 7; i++) {
            LocalDate day = start.plusDays(i);
            boolean active = day.equals(selected);
            int number = prefs.shouldUseJalaliCalendar() ? JalaliCalendarUtils.gregorianToJalali(day).getDay() : day.getDayOfMonth();
            android.widget.Button button = new androidx.appcompat.widget.AppCompatButton(requireContext());
            button.setAllCaps(false);
            button.setPadding(0, 0, 0, 0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setTextSize(14);
            button.setSelected(active);
            button.setText(DateTimeUtils.getWeekdayShortLabel(day.getDayOfWeek(), fa) + "\n"
                    + JalaliCalendarUtils.formatDigits(Integer.toString(number), fa));
            button.setTextColor(requireContext().getColor(active ? R.color.md_theme_onPrimary : R.color.md_theme_onSurface));
            button.setBackgroundResource(active ? R.drawable.aurora_day_selected : R.drawable.aurora_day_rest);
            button.setBackgroundTintList(null);
            String label = DateTimeUtils.formatDate(day, prefs.shouldUseJalaliCalendar(), fa);
            button.setContentDescription(day.equals(LocalDate.now()) ? getString(R.string.current_day, label) : label);
            button.setOnClickListener(v -> selectDay(day));
            float density = getResources().getDisplayMetrics().density;
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    Math.round(48 * density), android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            button.setMinimumHeight(Math.round(60 * density));
            lp.setMarginEnd(Math.round(2 * density));
            binding.weekStrip.addView(button, lp);
            if (active) button.post(() -> {
                if (binding == null || !button.isAttachedToWindow()) return;
                android.widget.HorizontalScrollView scroll = (android.widget.HorizontalScrollView) binding.weekStrip.getParent();
                scroll.scrollTo(button.getLeft() - (scroll.getWidth() - button.getWidth()) / 2, 0);
            });
        }
    }

    @Override public void onMoveToTomorrow(long taskId) {
        viewModel.moveToTomorrow(taskId, moved -> {
            if (moved && binding != null) Snackbar.make(binding.getRoot(), R.string.moved_to_tomorrow, Snackbar.LENGTH_SHORT).show();
        });
    }

    private void bindGreetingAndDate() {
        if (binding == null) return;
        int hour = LocalTime.now().getHour();
        int greetingRes;
        if (hour < 12) {
            greetingRes = R.string.greeting_morning;
        } else if (hour < 17) {
            greetingRes = R.string.greeting_afternoon;
        } else {
            greetingRes = R.string.greeting_evening;
        }
        binding.tvDashboardGreeting.setText(greetingRes);

        SettingsPreferences prefs = viewModel.getSettingsPreferences();
        String formattedDate = DateTimeUtils.formatDate(
                LocalDate.now(),
                prefs.shouldUseJalaliCalendar(),
                prefs.isPersianLanguage()
        );
        binding.tvDashboardDate.setText(formattedDate);
        binding.agendaTitle.setText(DateTimeUtils.formatDate(viewModel.getSelectedDay(),
                prefs.shouldUseJalaliCalendar(), prefs.isPersianLanguage()));
        drawWeek(prefs);
    }

    private void observeDashboard() {
        viewModel.observeDashboardState().observe(getViewLifecycleOwner(), state -> {
            if (binding == null || state == null) return;
            boolean persianDigits = viewModel.getSettingsPreferences().isPersianLanguage();

            binding.tvMetricTotal.setText(JalaliCalendarUtils.formatDigits(String.valueOf(state.totalCount), persianDigits));
            binding.tvMetricCompleted.setText(JalaliCalendarUtils.formatDigits(String.valueOf(state.completedCount), persianDigits));
            binding.tvMetricPending.setText(JalaliCalendarUtils.formatDigits(String.valueOf(state.pendingCount), persianDigits));
            binding.tvMetricOverdue.setText(JalaliCalendarUtils.formatDigits(String.valueOf(state.overdueCount), persianDigits));
            binding.ringDashboardCompletion.setCompletionPercentage(state.completionPercentage, persianDigits);

            boolean isEmpty = state.totalCount == 0;
            binding.cardDashboardEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);

            todayAdapter.show(state.todayTasks, viewModel.getSelectedDay());
            binding.agendaEmpty.setVisibility(!isEmpty && state.todayTasks.isEmpty() ? View.VISIBLE : View.GONE);

            highPriorityAdapter.submitList(state.highPriorityTasks);
            binding.layoutSectionHighPriority.setVisibility(state.highPriorityTasks.isEmpty() ? View.GONE : View.VISIBLE);

            upcomingAdapter.submitList(state.upcomingTasks);
            binding.layoutSectionUpcoming.setVisibility(state.upcomingTasks.isEmpty() ? View.GONE : View.VISIBLE);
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

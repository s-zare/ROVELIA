package com.smarttask.presentation.statistics;

import android.os.Bundle;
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

import com.smarttask.R;
import com.smarttask.databinding.FragmentStatisticsBinding;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.domain.model.ProductivityStats;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.ViewModelFactory;

import java.util.List;
import java.util.Map;

/**
 * Statistics screen displaying completion rate, daily/weekly/monthly productivity bar charts,
 * priority distribution, and category distribution calculated from persisted database records.
 */
public class StatisticsFragment extends Fragment {

    private enum ChartPeriod {
        DAILY,
        WEEKLY,
        MONTHLY
    }

    private FragmentStatisticsBinding binding;
    private StatisticsViewModel viewModel;
    private ChartPeriod activePeriod = ChartPeriod.DAILY;
    @Nullable
    private ProductivityStats latestStats = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatisticsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, new ViewModelFactory(requireActivity().getApplication()))
                .get(StatisticsViewModel.class);

        binding.btnStatsDaily.setOnClickListener(v -> {
            activePeriod = ChartPeriod.DAILY;
            renderChartPeriod();
        });
        binding.btnStatsWeekly.setOnClickListener(v -> {
            activePeriod = ChartPeriod.WEEKLY;
            renderChartPeriod();
        });
        binding.btnStatsMonthly.setOnClickListener(v -> {
            activePeriod = ChartPeriod.MONTHLY;
            renderChartPeriod();
        });

        viewModel.observeStatistics().observe(getViewLifecycleOwner(), stats -> {
            latestStats = stats;
            bindStats(stats);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.recompute();
    }

    private void bindStats(@Nullable ProductivityStats stats) {
        if (binding == null || stats == null) return;
        boolean persianDigits = viewModel.getSettingsPreferences().isPersianLanguage();

        binding.ringStatsCompletion.setCompletionPercentage(stats.getCompletionPercentage(), persianDigits);

        String line1 = getString(R.string.dashboard_metric_total) + ": "
                + JalaliCalendarUtils.formatDigits(String.valueOf(stats.getTotalTasks()), persianDigits)
                + "  •  " + getString(R.string.dashboard_metric_completed) + ": "
                + JalaliCalendarUtils.formatDigits(String.valueOf(stats.getCompletedTasks()), persianDigits);
        String line2 = getString(R.string.dashboard_metric_pending) + ": "
                + JalaliCalendarUtils.formatDigits(String.valueOf(stats.getPendingTasks() + stats.getInProgressTasks()), persianDigits)
                + "  •  " + getString(R.string.dashboard_metric_overdue) + ": "
                + JalaliCalendarUtils.formatDigits(String.valueOf(stats.getOverdueTasks()), persianDigits);

        binding.tvStatsSummaryLine1.setText(line1);
        binding.tvStatsSummaryLine2.setText(line2);

        renderChartPeriod();
        renderPriorityDistribution(stats, persianDigits);
        renderCategoryDistribution(stats, persianDigits);
    }

    private void renderChartPeriod() {
        if (binding == null || latestStats == null) return;
        boolean persianDigits = viewModel.getSettingsPreferences().isPersianLanguage();
        List<ProductivityStats.BarPoint> points;
        switch (activePeriod) {
            case WEEKLY:
                points = latestStats.getWeeklyPoints();
                break;
            case MONTHLY:
                points = latestStats.getMonthlyPoints();
                break;
            case DAILY:
            default:
                points = latestStats.getDailyPoints();
                break;
        }
        binding.chartProductivity.setData(points, persianDigits);
    }

    private void renderPriorityDistribution(ProductivityStats stats, boolean persianDigits) {
        binding.containerPriorityDistribution.removeAllViews();
        int total = Math.max(1, stats.getTotalTasks());
        Map<TaskPriority, Integer> map = stats.getPriorityCounts();

        addDistributionBar(
                binding.containerPriorityDistribution,
                "▲▲ " + getString(R.string.priority_urgent),
                map.getOrDefault(TaskPriority.URGENT, 0),
                total,
                ContextCompat.getColor(requireContext(), R.color.priority_urgent),
                persianDigits
        );
        addDistributionBar(
                binding.containerPriorityDistribution,
                "▲ " + getString(R.string.priority_high),
                map.getOrDefault(TaskPriority.HIGH, 0),
                total,
                ContextCompat.getColor(requireContext(), R.color.priority_high),
                persianDigits
        );
        addDistributionBar(
                binding.containerPriorityDistribution,
                "● " + getString(R.string.priority_medium),
                map.getOrDefault(TaskPriority.MEDIUM, 0),
                total,
                ContextCompat.getColor(requireContext(), R.color.priority_medium),
                persianDigits
        );
        addDistributionBar(
                binding.containerPriorityDistribution,
                "▽ " + getString(R.string.priority_low),
                map.getOrDefault(TaskPriority.LOW, 0),
                total,
                ContextCompat.getColor(requireContext(), R.color.priority_low),
                persianDigits
        );
    }

    private void renderCategoryDistribution(ProductivityStats stats, boolean persianDigits) {
        binding.containerCategoryDistribution.removeAllViews();
        int total = Math.max(1, stats.getTotalTasks());
        int primaryColor = ContextCompat.getColor(requireContext(), R.color.md_theme_primary);

        for (ProductivityStats.CategorySlice slice : stats.getCategorySlices()) {
            String displayName = slice.isDefault()
                    ? CategoryRepository.getLocalizedCategoryNameByKey(requireContext(), slice.getCategoryKeyOrName(), slice.getCategoryKeyOrName())
                    : slice.getCategoryKeyOrName();
            addDistributionBar(
                    binding.containerCategoryDistribution,
                    displayName,
                    slice.getCount(),
                    total,
                    primaryColor,
                    persianDigits
            );
        }
    }

    private void addDistributionBar(LinearLayout parent,
                                    String label,
                                    int count,
                                    int total,
                                    int indicatorColor,
                                    boolean persianDigits) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowLp.bottomMargin = 16;
        row.setLayoutParams(rowLp);

        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView tvLabel = new TextView(requireContext());
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvLabel.setText(label);
        tvLabel.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurface));

        TextView tvCount = new TextView(requireContext());
        tvCount.setText(JalaliCalendarUtils.formatDigits(String.valueOf(count), persianDigits));
        tvCount.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurfaceVariant));

        header.addView(tvLabel);
        header.addView(tvCount);

        LinearProgressIndicator progress = new LinearProgressIndicator(requireContext());
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        progLp.topMargin = 6;
        progress.setLayoutParams(progLp);
        progress.setMax(100);
        int pct = Math.round((count * 100f) / total);
        progress.setProgress(pct);
        progress.setIndicatorColor(indicatorColor);
        progress.setTrackCornerRadius(8);

        row.addView(header);
        row.addView(progress);
        parent.addView(row);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

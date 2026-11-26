package com.smarttask.presentation.common;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.smarttask.R;
import com.smarttask.databinding.ItemTaskCardBinding;
import com.smarttask.data.entity.TagEntity;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.data.repository.CategoryRepository;
import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.OverdueCalculator;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.SettingsPreferences;

import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

/**
 * Reusable RecyclerView ListAdapter for rendering TaskWithDetails cards across Dashboard,
 * Tasks, and Calendar screens with DiffUtil efficiency and full English/Persian RTL formatting.
 */
public class TaskAdapter extends ListAdapter<TaskWithDetails, TaskAdapter.TaskViewHolder> {

    public interface TaskActionListener {
        void onToggleCompleted(@NonNull TaskWithDetails taskWithDetails, boolean isCompleted);
        void onEditTask(@NonNull TaskWithDetails taskWithDetails);
        void onDeleteTask(@NonNull TaskWithDetails taskWithDetails);
    }

    private final TaskActionListener listener;
    private final boolean compactMode;

    public TaskAdapter(@NonNull TaskActionListener listener, boolean compactMode) {
        super(DIFF_CALLBACK);
        this.listener = listener;
        this.compactMode = compactMode;
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTaskCardBinding binding = ItemTaskCardBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new TaskViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        holder.bind(getItem(position), listener, compactMode);
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {

        private final ItemTaskCardBinding binding;

        TaskViewHolder(@NonNull ItemTaskCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TaskWithDetails item, TaskActionListener listener, boolean compactMode) {
            if (item == null || item.getTask() == null) {
                return;
            }
            Context context = binding.getRoot().getContext();
            SettingsPreferences prefs = new SettingsPreferences(context);
            TaskEntity task = item.getTask();
            long now = System.currentTimeMillis();
            ZoneId zoneId = ZoneId.systemDefault();

            TaskStatus effectiveStatus = OverdueCalculator.resolveEffectiveStatus(task, now, zoneId);
            boolean isCompleted = effectiveStatus == TaskStatus.COMPLETED;

            // Title & Strikethrough
            binding.tvTaskTitle.setText(task.getTitle());
            if (isCompleted) {
                binding.tvTaskTitle.setPaintFlags(binding.tvTaskTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                binding.tvTaskTitle.setAlpha(0.65f);
            } else {
                binding.tvTaskTitle.setPaintFlags(binding.tvTaskTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                binding.tvTaskTitle.setAlpha(1.0f);
            }

            // Description
            String desc = task.getDescription();
            if (!compactMode && desc != null && !desc.trim().isEmpty()) {
                binding.tvTaskDescription.setText(desc);
                binding.tvTaskDescription.setVisibility(View.VISIBLE);
            } else {
                binding.tvTaskDescription.setVisibility(View.GONE);
            }

            // Checkbox
            binding.cbTaskCompleted.setOnCheckedChangeListener(null);
            binding.cbTaskCompleted.setChecked(isCompleted);
            binding.cbTaskCompleted.setOnCheckedChangeListener((buttonView, checked) -> {
                if (listener != null) {
                    listener.onToggleCompleted(item, checked);
                }
            });

            // Priority Visual Indicator + Accessible Symbol + Text
            TaskPriority priority = TaskPriority.fromLevel(task.getPriority());
            int priorityColor;
            int priorityBgColor;
            String priorityText;
            switch (priority) {
                case URGENT:
                    priorityColor = ContextCompat.getColor(context, R.color.priority_urgent);
                    priorityBgColor = ContextCompat.getColor(context, R.color.priority_urgent_container);
                    priorityText = "▲▲ " + context.getString(R.string.priority_urgent);
                    break;
                case HIGH:
                    priorityColor = ContextCompat.getColor(context, R.color.priority_high);
                    priorityBgColor = ContextCompat.getColor(context, R.color.priority_high_container);
                    priorityText = "▲ " + context.getString(R.string.priority_high);
                    break;
                case LOW:
                    priorityColor = ContextCompat.getColor(context, R.color.priority_low);
                    priorityBgColor = ContextCompat.getColor(context, R.color.priority_low_container);
                    priorityText = "▽ " + context.getString(R.string.priority_low);
                    break;
                case MEDIUM:
                default:
                    priorityColor = ContextCompat.getColor(context, R.color.priority_medium);
                    priorityBgColor = ContextCompat.getColor(context, R.color.priority_medium_container);
                    priorityText = "● " + context.getString(R.string.priority_medium);
                    break;
            }
            binding.viewPriorityIndicator.setBackgroundColor(priorityColor);
            binding.tvPriorityBadge.setText(priorityText);
            binding.tvPriorityBadge.setTextColor(priorityColor);
            binding.tvPriorityBadge.setBackgroundColor(priorityBgColor);

            // Status Badge
            String statusLabel;
            int statusTextColor;
            switch (effectiveStatus) {
                case COMPLETED:
                    statusLabel = "✓ " + context.getString(R.string.status_completed);
                    statusTextColor = ContextCompat.getColor(context, R.color.status_completed);
                    break;
                case OVERDUE:
                    statusLabel = "! " + context.getString(R.string.status_overdue);
                    statusTextColor = ContextCompat.getColor(context, R.color.status_overdue);
                    break;
                case IN_PROGRESS:
                    statusLabel = "◐ " + context.getString(R.string.status_in_progress);
                    statusTextColor = ContextCompat.getColor(context, R.color.md_theme_primary);
                    break;
                case PENDING:
                default:
                    statusLabel = "○ " + context.getString(R.string.status_pending);
                    statusTextColor = ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant);
                    break;
            }
            binding.tvStatusBadge.setText(statusLabel);
            binding.tvStatusBadge.setTextColor(statusTextColor);

            // Category Badge
            String categoryName = CategoryRepository.getLocalizedCategoryName(context, item.getCategory());
            binding.tvCategoryBadge.setText(categoryName);

            // Due Date & Tags
            String dueFormatted = "";
            if (task.getDueDateTime() != null && task.getDueDateTime() > 0L) {
                dueFormatted = DateTimeUtils.formatDeadline(
                        task.getDueDateTime(),
                        task.isAllDay(),
                        zoneId,
                        prefs.shouldUseJalaliCalendar(),
                        prefs.isUse24HourTime(),
                        prefs.isPersianLanguage()
                );
            }
            if (!dueFormatted.isEmpty()) {
                binding.tvTaskDue.setText(dueFormatted);
                binding.tvTaskDue.setVisibility(View.VISIBLE);
                binding.tvTaskDue.setTextColor(effectiveStatus == TaskStatus.OVERDUE
                        ? ContextCompat.getColor(context, R.color.status_overdue)
                        : ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant));
            } else {
                binding.tvTaskDue.setVisibility(View.GONE);
            }

            List<TagEntity> tags = item.getTags();
            if (tags != null && !tags.isEmpty()) {
                StringBuilder tagBuilder = new StringBuilder();
                for (int i = 0; i < tags.size(); i++) {
                    if (i > 0) tagBuilder.append("  ");
                    tagBuilder.append("#").append(tags.get(i).getName());
                }
                binding.tvTaskTags.setText(tagBuilder.toString());
                binding.tvTaskTags.setVisibility(View.VISIBLE);
            } else {
                binding.tvTaskTags.setVisibility(View.GONE);
            }

            binding.layoutDeadlineAndTags.setVisibility(
                    (binding.tvTaskDue.getVisibility() == View.VISIBLE || binding.tvTaskTags.getVisibility() == View.VISIBLE)
                            ? View.VISIBLE
                            : View.GONE
            );

            binding.cardTaskRoot.setOnClickListener(v -> {
                if (listener != null) listener.onEditTask(item);
            });
            binding.btnEditTask.setOnClickListener(v -> {
                if (listener != null) listener.onEditTask(item);
            });
            binding.btnDeleteTask.setOnClickListener(v -> {
                if (listener != null) listener.onDeleteTask(item);
            });
        }
    }

    private static final DiffUtil.ItemCallback<TaskWithDetails> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<TaskWithDetails>() {
                @Override
                public boolean areItemsTheSame(@NonNull TaskWithDetails oldItem, @NonNull TaskWithDetails newItem) {
                    if (oldItem.getTask() == null || newItem.getTask() == null) return false;
                    return oldItem.getTask().getId() == newItem.getTask().getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull TaskWithDetails oldItem, @NonNull TaskWithDetails newItem) {
                    TaskEntity a = oldItem.getTask();
                    TaskEntity b = newItem.getTask();
                    if (a == null || b == null) return false;
                    return a.getUpdatedAt() == b.getUpdatedAt()
                            && a.getStatus() == b.getStatus()
                            && a.getPriority() == b.getPriority()
                            && Objects.equals(a.getTitle(), b.getTitle())
                            && Objects.equals(a.getDescription(), b.getDescription())
                            && Objects.equals(a.getCategoryId(), b.getCategoryId())
                            && Objects.equals(a.getDueDateTime(), b.getDueDateTime())
                            && Objects.equals(a.getCompletedAt(), b.getCompletedAt())
                            && oldItem.getTags().size() == newItem.getTags().size();
                }
            };
}

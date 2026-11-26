package com.smarttask.presentation.dashboard;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.smarttask.R;
import com.smarttask.data.entity.TaskEntity;
import com.smarttask.data.entity.TaskWithDetails;
import com.smarttask.databinding.ItemAgendaBinding;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.presentation.common.TaskAdapter;
import com.smarttask.utils.DateTimeUtils;
import com.smarttask.utils.SettingsPreferences;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;

final class AgendaAdapter extends RecyclerView.Adapter<AgendaAdapter.Row> {
    interface Actions extends TaskAdapter.TaskActionListener {
        void onMoveToTomorrow(long taskId);
    }

    private final Actions actions;
    private final SettingsPreferences prefs;
    private List<TaskWithDetails> entries = Collections.emptyList();
    private long nextId = -1;

    AgendaAdapter(Actions actions, SettingsPreferences prefs) {
        this.actions = actions;
        this.prefs = prefs;
        setHasStableIds(true);
    }

    void show(List<TaskWithDetails> entries, LocalDate day) {
        this.entries = entries;
        nextId = -1;
        long now = System.currentTimeMillis();
        if (!day.isBefore(LocalDate.now())) {
            for (TaskWithDetails details : entries) {
                TaskEntity task = details.getTask();
                if (task.getStatus() != TaskStatus.COMPLETED.getCode() && !task.isAllDay()
                        && task.getDueDateTime() >= now) {
                    nextId = task.getId();
                    break;
                }
            }
        }
        notifyDataSetChanged();
    }

    @Override public long getItemId(int position) { return entries.get(position).getTask().getId(); }
    @Override public int getItemCount() { return entries.size(); }

    @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Row(ItemAgendaBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Row row, int position) {
        TaskWithDetails item = entries.get(position);
        TaskEntity task = item.getTask();
        ItemAgendaBinding b = row.binding;
        ZonedDateTime due = Instant.ofEpochMilli(task.getDueDateTime()).atZone(ZoneId.systemDefault());
        boolean done = task.getStatus() == TaskStatus.COMPLETED.getCode();
        boolean next = task.getId() == nextId;
        b.next.setVisibility(next ? View.VISIBLE : View.GONE);
        b.marker.setScaleX(next ? 1f : 0.48f);
        b.marker.setScaleY(next ? 1f : 0.48f);
        b.marker.setBackgroundResource(next ? R.drawable.aurora_marker_active : R.drawable.aurora_marker);
        b.marker.setAlpha(next ? 1f : 0.55f);
        b.time.setText(task.isAllDay() ? b.time.getContext().getString(R.string.aurora_all_day)
                : DateTimeUtils.formatTime(due.toLocalTime(), prefs.isUse24HourTime(), prefs.isPersianLanguage()));
        b.complete.setOnCheckedChangeListener(null);
        b.complete.setText(task.getTitle());
        b.complete.setChecked(done);
        int flags = b.complete.getPaintFlags();
        b.complete.setPaintFlags(done ? flags | Paint.STRIKE_THRU_TEXT_FLAG : flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
        b.complete.setOnCheckedChangeListener((button, checked) -> actions.onToggleCompleted(item, checked));
        b.postpone.setVisibility(done || due.toLocalDate().equals(LocalDate.now().plusDays(1)) ? View.GONE : View.VISIBLE);
        b.postpone.setOnClickListener(v -> actions.onMoveToTomorrow(task.getId()));
        b.edit.setOnClickListener(v -> actions.onEditTask(item));
        b.delete.setOnClickListener(v -> actions.onDeleteTask(item));
    }

    static final class Row extends RecyclerView.ViewHolder {
        final ItemAgendaBinding binding;
        Row(ItemAgendaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}

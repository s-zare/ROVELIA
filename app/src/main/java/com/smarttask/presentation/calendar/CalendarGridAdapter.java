package com.smarttask.presentation.calendar;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.smarttask.R;
import com.smarttask.databinding.ItemCalendarDayBinding;

import java.time.LocalDate;

/**
 * RecyclerView adapter rendering the 42-cell monthly calendar grid with today highlight,
 * selection pill, and active/completed/overdue task indicators.
 */
public class CalendarGridAdapter extends ListAdapter<CalendarDayModel, CalendarGridAdapter.DayViewHolder> {

    public interface OnDaySelectedListener {
        void onDaySelected(@NonNull LocalDate date);
    }

    private final OnDaySelectedListener listener;

    public CalendarGridAdapter(@NonNull OnDaySelectedListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public DayViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarDayBinding binding = ItemCalendarDayBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new DayViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DayViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class DayViewHolder extends RecyclerView.ViewHolder {

        private final ItemCalendarDayBinding binding;

        DayViewHolder(@NonNull ItemCalendarDayBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(CalendarDayModel model, OnDaySelectedListener listener) {
            if (model == null) return;
            Context context = binding.getRoot().getContext();

            binding.tvCalendarDayNumber.setText(model.getDisplayDayText());
            binding.tvCalendarDayNumber.setAlpha(model.isInCurrentMonth() ? 1.0f : 0.38f);

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(32f);

            if (model.isSelected()) {
                bg.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));
                binding.tvCalendarDayNumber.setBackground(bg);
                binding.tvCalendarDayNumber.setTextColor(ContextCompat.getColor(context, R.color.md_theme_onPrimary));
                binding.tvCalendarDayNumber.setTypeface(null, Typeface.BOLD);
            } else if (model.isToday()) {
                bg.setColor(ContextCompat.getColor(context, R.color.md_theme_primaryContainer));
                bg.setStroke(2, ContextCompat.getColor(context, R.color.md_theme_primary));
                binding.tvCalendarDayNumber.setBackground(bg);
                binding.tvCalendarDayNumber.setTextColor(ContextCompat.getColor(context, R.color.md_theme_onPrimaryContainer));
                binding.tvCalendarDayNumber.setTypeface(null, Typeface.BOLD);
            } else {
                binding.tvCalendarDayNumber.setBackground(null);
                binding.tvCalendarDayNumber.setTextColor(ContextCompat.getColor(context, R.color.md_theme_onSurface));
                binding.tvCalendarDayNumber.setTypeface(null, Typeface.NORMAL);
            }

            binding.dotActive.setVisibility(model.hasActiveTasks() ? View.VISIBLE : View.GONE);
            binding.dotCompleted.setVisibility(model.hasCompletedTasks() ? View.VISIBLE : View.GONE);
            binding.dotOverdue.setVisibility(model.hasOverdueTasks() ? View.VISIBLE : View.GONE);

            binding.layoutCalendarDayCell.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDaySelected(model.getGregorianDate());
                }
            });
        }
    }

    private static final DiffUtil.ItemCallback<CalendarDayModel> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CalendarDayModel>() {
                @Override
                public boolean areItemsTheSame(@NonNull CalendarDayModel oldItem, @NonNull CalendarDayModel newItem) {
                    return oldItem.getGregorianDate().equals(newItem.getGregorianDate());
                }

                @Override
                public boolean areContentsTheSame(@NonNull CalendarDayModel oldItem, @NonNull CalendarDayModel newItem) {
                    return oldItem.equals(newItem);
                }
            };
}

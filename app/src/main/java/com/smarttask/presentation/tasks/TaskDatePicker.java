package com.smarttask.presentation.tasks;

import android.app.DatePickerDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.NumberPicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.smarttask.R;
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.SettingsPreferences;
import java.time.LocalDate;
import java.util.function.Consumer;

/** The selected date is returned as a Gregorian LocalDate for storage. */
final class TaskDatePicker {
    private TaskDatePicker() {}

    static void show(Context context, LocalDate base, SettingsPreferences prefs,
                     Consumer<LocalDate> onSelected) {
        if (!prefs.shouldUseJalaliCalendar()) {
            new DatePickerDialog(context, (view, year, month, day) ->
                    onSelected.accept(LocalDate.of(year, month + 1, day)),
                    base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
            return;
        }
        JalaliCalendarUtils.JalaliDate initial = JalaliCalendarUtils.gregorianToJalali(base);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_jalali_date_picker, null);
        NumberPicker year = view.findViewById(R.id.jalali_year);
        NumberPicker month = view.findViewById(R.id.jalali_month);
        NumberPicker day = view.findViewById(R.id.jalali_day);
        year.setMinValue(1);
        year.setMaxValue(Math.max(3000, initial.getYear()));
        year.setWrapSelectorWheel(false);
        year.setValue(initial.getYear());
        month.setMinValue(1);
        month.setMaxValue(12);
        month.setWrapSelectorWheel(false);
        String[] months = new String[12];
        for (int i = 0; i < 12; i++) {
            months[i] = JalaliCalendarUtils.getMonthName(i + 1, prefs.isPersianLanguage());
        }
        month.setDisplayedValues(months);
        month.setValue(initial.getMonth());
        day.setMinValue(1);
        day.setMaxValue(JalaliCalendarUtils.getDaysInMonth(initial.getYear(), initial.getMonth()));
        day.setWrapSelectorWheel(false);
        day.setValue(initial.getDay());
        if (prefs.isPersianLanguage()) {
            year.setFormatter(value -> JalaliCalendarUtils.formatDigits(String.valueOf(value), true));
            day.setFormatter(value -> JalaliCalendarUtils.formatDigits(String.valueOf(value), true));
        }
        NumberPicker.OnValueChangeListener updateDay = (picker, oldValue, newValue) ->
                updateDayRange(year, month, day);
        year.setOnValueChangedListener(updateDay);
        month.setOnValueChangedListener(updateDay);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.editor_pick_date)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    year.clearFocus();
                    month.clearFocus();
                    day.clearFocus();
                    int maxDay = JalaliCalendarUtils.getDaysInMonth(year.getValue(), month.getValue());
                    int chosenDay = Math.min(day.getValue(), maxDay);
                    onSelected.accept(JalaliCalendarUtils.jalaliToGregorian(
                            new JalaliCalendarUtils.JalaliDate(year.getValue(), month.getValue(), chosenDay)));
                })
                .show();
    }

    static void updateDayRange(NumberPicker year, NumberPicker month, NumberPicker day) {
        int maxDay = JalaliCalendarUtils.getDaysInMonth(year.getValue(), month.getValue());
        int oldDay = day.getValue();
        day.setMaxValue(maxDay);
        day.setValue(Math.min(oldDay, maxDay));
    }
}

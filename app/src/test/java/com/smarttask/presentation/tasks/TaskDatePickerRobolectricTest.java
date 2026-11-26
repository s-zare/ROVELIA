package com.smarttask.presentation.tasks;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Looper;
import android.widget.NumberPicker;
import androidx.appcompat.app.AlertDialog;
import androidx.test.core.app.ApplicationProvider;
import com.smarttask.R;
import com.smarttask.presentation.main.MainActivity;
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.SettingsPreferences;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class TaskDatePickerRobolectricTest {
    private SettingsPreferences prefs;
    private ActivityController<MainActivity> controller;
    private MainActivity activity;
    @Before public void setUp() {
        prefs = new SettingsPreferences(ApplicationProvider.getApplicationContext());
        prefs.resetToDefaults();
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        activity = controller.get();
    }
    @After public void tearDown() {
        if (controller != null) controller.pause().stop().destroy();
        prefs.resetToDefaults();
    }
    private Dialog openEditorPicker(LocalDate initial) {
        long millis = initial.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        TaskEditorDialogFragment fragment = TaskEditorDialogFragment.newInstance(-1, millis);
        fragment.showNow(activity.getSupportFragmentManager(), "editor");
        fragment.requireDialog().findViewById(R.id.btn_pick_date).performClick();
        return ShadowDialog.getLatestDialog();
    }
    private String deadlineDisplay() {
        TaskEditorDialogFragment fragment = (TaskEditorDialogFragment)
                activity.getSupportFragmentManager().findFragmentByTag("editor");
        return ((android.widget.TextView) fragment.requireDialog()
                .findViewById(R.id.tv_selected_deadline)).getText().toString();
    }
    @Test public void editorGregorianPickerDisplaysAndSelectsGregorianLeapDate() {
        prefs.setCalendarType(SettingsPreferences.CALENDAR_GREGORIAN);
        Dialog dialog = openEditorPicker(LocalDate.of(2024, 2, 28));
        assertTrue(dialog instanceof DatePickerDialog);
        DatePickerDialog picker = (DatePickerDialog) dialog;
        assertEquals(2024, picker.getDatePicker().getYear());
        assertEquals(1, picker.getDatePicker().getMonth());
        picker.updateDate(2024, 1, 29);
        picker.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(deadlineDisplay(), deadlineDisplay().contains("29"));
        assertTrue(deadlineDisplay(), deadlineDisplay().contains("2024"));
    }
    @Test public void editorJalaliPickerDisplaysAndSelectsSolarHijriDate() {
        prefs.setCalendarType(SettingsPreferences.CALENDAR_JALALI);
        Dialog dialog = openEditorPicker(LocalDate.of(2025, 3, 20));
        assertTrue(dialog instanceof AlertDialog);
        NumberPicker year = dialog.findViewById(R.id.jalali_year);
        NumberPicker month = dialog.findViewById(R.id.jalali_month);
        NumberPicker day = dialog.findViewById(R.id.jalali_day);
        assertEquals(1403, year.getValue());
        assertEquals(12, month.getValue());
        assertEquals(30, day.getValue());
        assertEquals(30, day.getMaxValue());
        assertEquals("Esfand", month.getDisplayedValues()[11]);
        year.setValue(1404); month.setValue(1); day.setValue(1);
        ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(deadlineDisplay(), deadlineDisplay().contains("Farvardin"));
        assertTrue(deadlineDisplay(), deadlineDisplay().contains("1404"));
        assertEquals(LocalDate.of(2025, 3, 21), JalaliCalendarUtils.jalaliToGregorian(1404, 1, 1));
    }
    @Test public void jalaliPickerClampsDayWhenYearOrMonthChanges() {
        prefs.setCalendarType(SettingsPreferences.CALENDAR_JALALI);
        prefs.setLanguageCode(SettingsPreferences.LANG_PERSIAN);
        Dialog dialog = openEditorPicker(LocalDate.of(2025, 3, 20));
        NumberPicker year = dialog.findViewById(R.id.jalali_year);
        NumberPicker month = dialog.findViewById(R.id.jalali_month);
        NumberPicker day = dialog.findViewById(R.id.jalali_day);
        assertEquals("اسفند", month.getDisplayedValues()[11]);
        assertEquals(30, day.getValue());
        year.setValue(1404);
        TaskDatePicker.updateDayRange(year, month, day);
        assertEquals(29, day.getMaxValue());
        assertEquals(29, day.getValue());
        month.setValue(6);
        TaskDatePicker.updateDayRange(year, month, day);
        assertEquals(31, day.getMaxValue());
        day.setValue(31);
        month.setValue(7);
        TaskDatePicker.updateDayRange(year, month, day);
        assertEquals(30, day.getMaxValue());
        assertEquals(30, day.getValue());
        dialog.dismiss();
    }

    @Test public void switchingCalendarKeepsTheSelectedDay() {
        prefs.setCalendarType(SettingsPreferences.CALENDAR_JALALI);
        Dialog dialog = openEditorPicker(LocalDate.of(2025, 3, 20));
        ((NumberPicker) dialog.findViewById(R.id.jalali_year)).setValue(1404);
        ((NumberPicker) dialog.findViewById(R.id.jalali_month)).setValue(1);
        ((NumberPicker) dialog.findViewById(R.id.jalali_day)).setValue(1);
        ((AlertDialog) dialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        prefs.setCalendarType(SettingsPreferences.CALENDAR_GREGORIAN);
        TaskEditorDialogFragment fragment = (TaskEditorDialogFragment)
                activity.getSupportFragmentManager().findFragmentByTag("editor");
        fragment.requireDialog().findViewById(R.id.btn_pick_date).performClick();
        DatePickerDialog gregorian = (DatePickerDialog) ShadowDialog.getLatestDialog();
        assertEquals(2025, gregorian.getDatePicker().getYear());
        assertEquals(2, gregorian.getDatePicker().getMonth());
        assertEquals(21, gregorian.getDatePicker().getDayOfMonth());
        gregorian.dismiss();
    }

    @Test public void persianLanguageCanExplicitlySelectGregorianCalendar() {
        prefs.setLanguageCode(SettingsPreferences.LANG_PERSIAN);
        prefs.setCalendarType(SettingsPreferences.CALENDAR_GREGORIAN);
        assertTrue(openEditorPicker(LocalDate.of(2024, 2, 29)) instanceof DatePickerDialog);
    }

    @Test public void leapAndMonthBoundariesRoundTrip() {
        assertTrue(JalaliCalendarUtils.isJalaliLeapYear(1403));
        assertFalse(JalaliCalendarUtils.isJalaliLeapYear(1404));
        assertEquals(29, JalaliCalendarUtils.getDaysInMonth(1404, 12));
        assertEquals(LocalDate.of(2025, 3, 20), JalaliCalendarUtils.jalaliToGregorian(1403, 12, 30));
        assertEquals(LocalDate.of(2025, 3, 21), JalaliCalendarUtils.jalaliToGregorian(1404, 1, 1));
        LocalDate date = LocalDate.of(2024, 2, 29);
        assertEquals(date, JalaliCalendarUtils.jalaliToGregorian(JalaliCalendarUtils.gregorianToJalali(date)));
    }
    @Test public void editingPreservesExactInstantAcrossPreferenceChangesAndDstOverlap() {
        ZoneId zone = ZoneId.of("America/New_York");
        long original = Instant.parse("2024-11-03T06:30:00Z").toEpochMilli();
        ZonedDateTime local = Instant.ofEpochMilli(original).atZone(zone);
        for (String mode : new String[]{SettingsPreferences.CALENDAR_JALALI, SettingsPreferences.CALENDAR_GREGORIAN}) {
            prefs.setCalendarType(mode);
            assertEquals(Long.valueOf(original), TaskEditorDialogFragment.resolveDueMillis(
                    local.toLocalDate(), local.toLocalTime(), false, original, false, zone));
        }
        assertNotEquals(Long.valueOf(original), TaskEditorDialogFragment.resolveDueMillis(
                local.toLocalDate().plusDays(1), local.toLocalTime(), false, original, false, zone));
        assertNull(TaskEditorDialogFragment.resolveDueMillis(null, LocalTime.NOON, false, original, false, zone));
        assertEquals(Long.valueOf(original), TaskEditorDialogFragment.resolveDueMillis(
                local.toLocalDate(), local.toLocalTime(), true, original, true, zone));
    }
}

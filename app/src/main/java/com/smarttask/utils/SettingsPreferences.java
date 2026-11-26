package com.smarttask.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import java.time.DayOfWeek;

/**
 * Stores non-sensitive user personalization settings in private application SharedPreferences.
 */
public class SettingsPreferences {

    private static final String PREFS_NAME = "smarttask_preferences";

    private static final String KEY_NIGHT_MODE = "night_mode";
    private static final String KEY_LANGUAGE_CODE = "language_code";
    private static final String KEY_CALENDAR_TYPE = "calendar_type";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";
    private static final String KEY_DEFAULT_PRIORITY = "default_priority";
    private static final String KEY_DEFAULT_REMINDER_MINUTES = "default_reminder_minutes";
    private static final String KEY_FIRST_DAY_OF_WEEK = "first_day_of_week";
    private static final String KEY_USE_24_HOUR_TIME = "use_24_hour_time";

    public static final String LANG_ENGLISH = "en";
    public static final String LANG_PERSIAN = "fa";
    public static final String LANG_CHINESE = "zh-CN";
    private static final String KEY_DYNAMIC_COLOR = "dynamic_color";

    public static final String CALENDAR_AUTO = "AUTO";
    public static final String CALENDAR_GREGORIAN = "GREGORIAN";
    public static final String CALENDAR_JALALI = "JALALI";

    private final SharedPreferences sharedPreferences;

    public SettingsPreferences(Context context) {
        this.sharedPreferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean getShowReminderTitles() {
        return sharedPreferences.getBoolean("show_titles", false);
    }

    public void setShowReminderTitles(boolean enabled) {
        sharedPreferences.edit().putBoolean("show_titles", enabled).apply();
    }

    public boolean getReduceMotion() {
        return sharedPreferences.getBoolean("reduce_motion", false);
    }

    public void setReduceMotion(boolean enabled) {
        sharedPreferences.edit().putBoolean("reduce_motion", enabled).apply();
    }

    public int getNightMode() {
        return sharedPreferences.getInt(KEY_NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public void setNightMode(int nightMode) {
        sharedPreferences.edit().putInt(KEY_NIGHT_MODE, nightMode).apply();
    }

    public String getLanguageCode() {
        return sharedPreferences.getString(KEY_LANGUAGE_CODE, LANG_ENGLISH);
    }

    public void setLanguageCode(String languageCode) {
        sharedPreferences.edit().putString(KEY_LANGUAGE_CODE, normalizeLanguage(languageCode)).apply();
    }

    public static String normalizeLanguage(String languageCode) {
        if (LANG_PERSIAN.equalsIgnoreCase(languageCode)) return LANG_PERSIAN;
        if (languageCode != null && languageCode.toLowerCase(java.util.Locale.ROOT).startsWith("zh")) {
            return LANG_CHINESE;
        }
        return LANG_ENGLISH;
    }

    public boolean isChineseLanguage() {
        return LANG_CHINESE.equalsIgnoreCase(getLanguageCode());
    }

    public boolean isDynamicColorEnabled() {
        return sharedPreferences.getBoolean(KEY_DYNAMIC_COLOR, false);
    }

    public void setDynamicColorEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply();
    }

    public boolean isPersianLanguage() {
        return LANG_PERSIAN.equalsIgnoreCase(getLanguageCode());
    }

    public String getCalendarType() {
        return sharedPreferences.getString(KEY_CALENDAR_TYPE, CALENDAR_AUTO);
    }

    public void setCalendarType(String calendarType) {
        if (!CALENDAR_GREGORIAN.equals(calendarType) && !CALENDAR_JALALI.equals(calendarType)) {
            calendarType = CALENDAR_AUTO;
        }
        sharedPreferences.edit().putString(KEY_CALENDAR_TYPE, calendarType).apply();
    }

    /**
     * Resolves whether Jalali dates should be displayed based on the calendar preference
     * and active language.
     */
    public boolean shouldUseJalaliCalendar() {
        String type = getCalendarType();
        if (CALENDAR_JALALI.equals(type)) {
            return true;
        }
        if (CALENDAR_GREGORIAN.equals(type)) {
            return false;
        }
        return isPersianLanguage();
    }

    public boolean isNotificationsEnabled() {
        return sharedPreferences.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
    }

    public int getDefaultPriorityLevel() {
        return sharedPreferences.getInt(KEY_DEFAULT_PRIORITY, 1); // 1 = MEDIUM
    }

    public void setDefaultPriorityLevel(int priorityLevel) {
        int clamped = Math.max(0, Math.min(3, priorityLevel));
        sharedPreferences.edit().putInt(KEY_DEFAULT_PRIORITY, clamped).apply();
    }

    public int getDefaultReminderOffsetMinutes() {
        return sharedPreferences.getInt(KEY_DEFAULT_REMINDER_MINUTES, 15);
    }

    public void setDefaultReminderOffsetMinutes(int minutes) {
        sharedPreferences.edit().putInt(KEY_DEFAULT_REMINDER_MINUTES, Math.max(0, minutes)).apply();
    }

    public DayOfWeek getFirstDayOfWeek() {
        int defaultVal = isPersianLanguage() ? DayOfWeek.SATURDAY.getValue() : DayOfWeek.MONDAY.getValue();
        int value = sharedPreferences.getInt(KEY_FIRST_DAY_OF_WEEK, defaultVal);
        if (value < 1 || value > 7) {
            return DayOfWeek.MONDAY;
        }
        return DayOfWeek.of(value);
    }

    public void setFirstDayOfWeek(DayOfWeek dayOfWeek) {
        if (dayOfWeek != null) {
            sharedPreferences.edit().putInt(KEY_FIRST_DAY_OF_WEEK, dayOfWeek.getValue()).apply();
        }
    }

    public boolean isUse24HourTime() {
        return sharedPreferences.getBoolean(KEY_USE_24_HOUR_TIME, true);
    }

    public void setUse24HourTime(boolean use24HourTime) {
        sharedPreferences.edit().putBoolean(KEY_USE_24_HOUR_TIME, use24HourTime).apply();
    }

    public void resetToDefaults() {
        sharedPreferences.edit().clear().apply();
    }
}

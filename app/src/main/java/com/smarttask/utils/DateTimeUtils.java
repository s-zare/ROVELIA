package com.smarttask.utils;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Timezone-safe date/time utilities supporting both Gregorian and Jalali (Solar Hijri)
 * display formats, 12h/24h time formatting, and Persian/English localization.
 */
public final class DateTimeUtils {

    private static final String[] PERSIAN_WEEKDAYS_FULL = {
            "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه", "شنبه", "یک‌شنبه"
    };

    private static final String[] PERSIAN_WEEKDAYS_SHORT = {
            "د", "س", "چ", "پ", "ج", "ش", "ی"
    };

    private DateTimeUtils() {
    }

    public static LocalDate epochMillisToLocalDate(long epochMillis, ZoneId zoneId) {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate();
    }

    public static LocalDateTime epochMillisToLocalDateTime(long epochMillis, ZoneId zoneId) {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDateTime();
    }

    public static long localDateTimeToEpochMillis(LocalDate date, LocalTime time, ZoneId zoneId) {
        return ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli();
    }

    public static long startOfDayMillis(LocalDate date, ZoneId zoneId) {
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli();
    }

    public static long endOfDayMillis(LocalDate date, ZoneId zoneId) {
        return date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1;
    }

    /**
     * Formats a date according to the user's selected calendar system (Jalali or Gregorian)
     * and language (Persian or English).
     */
    public static String formatDate(LocalDate date, boolean useJalali, boolean isPersianLanguage) {
        if (date == null) {
            return "";
        }
        String weekday = getWeekdayName(date.getDayOfWeek(), isPersianLanguage);
        if (useJalali) {
            JalaliCalendarUtils.JalaliDate jDate = JalaliCalendarUtils.gregorianToJalali(date);
            String monthName = JalaliCalendarUtils.getMonthName(jDate.getMonth(), isPersianLanguage);
            String raw = isPersianLanguage
                    ? weekday + "، " + jDate.getDay() + " " + monthName + " " + jDate.getYear()
                    : weekday + ", " + jDate.getDay() + " " + monthName + " " + jDate.getYear();
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        } else {
            DateTimeFormatter formatter = isChinese(isPersianLanguage)
                    ? DateTimeFormatter.ofPattern("yyyy年M月d日 EEE", Locale.SIMPLIFIED_CHINESE)
                    : DateTimeFormatter.ofPattern("EEE, MMM d, yyyy",
                            isPersianLanguage ? new Locale("fa") : Locale.ENGLISH);
            String raw = date.format(formatter);
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        }
    }

    /**
     * Short date representation for task cards.
     */
    public static String formatShortDate(LocalDate date, boolean useJalali, boolean isPersianLanguage) {
        if (date == null) {
            return "";
        }
        if (useJalali) {
            JalaliCalendarUtils.JalaliDate jDate = JalaliCalendarUtils.gregorianToJalali(date);
            String monthName = JalaliCalendarUtils.getMonthName(jDate.getMonth(), isPersianLanguage);
            String raw = jDate.getDay() + " " + monthName + " " + jDate.getYear();
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        } else {
            DateTimeFormatter formatter = isChinese(isPersianLanguage)
                    ? DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.SIMPLIFIED_CHINESE)
                    : DateTimeFormatter.ofPattern("MMM d, yyyy",
                            isPersianLanguage ? new Locale("fa") : Locale.ENGLISH);
            return JalaliCalendarUtils.formatDigits(date.format(formatter), isPersianLanguage);
        }
    }

    /**
     * Formats time in 24-hour or 12-hour format with localized digits.
     */
    public static String formatTime(LocalTime time, boolean use24Hour, boolean isPersianLanguage) {
        if (time == null) {
            return "";
        }
        if (use24Hour) {
            String raw = String.format(Locale.US, "%02d:%02d", time.getHour(), time.getMinute());
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        } else {
            int hour12 = time.getHour() % 12;
            if (hour12 == 0) hour12 = 12;
            boolean isPm = time.getHour() >= 12;
            String period = isPersianLanguage ? (isPm ? "ب.ظ" : "ق.ظ") : (isPm ? "PM" : "AM");
            String raw = String.format(Locale.US, "%d:%02d %s", hour12, time.getMinute(), period);
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        }
    }

    /**
     * Formats a task deadline timestamp (with optional all-day flag).
     */
    public static String formatDeadline(Long dueDateTimeMillis,
                                        boolean isAllDay,
                                        ZoneId zoneId,
                                        boolean useJalali,
                                        boolean use24Hour,
                                        boolean isPersianLanguage) {
        if (dueDateTimeMillis == null || dueDateTimeMillis <= 0L) {
            return "";
        }
        ZonedDateTime zdt = Instant.ofEpochMilli(dueDateTimeMillis).atZone(zoneId);
        String datePart = formatShortDate(zdt.toLocalDate(), useJalali, isPersianLanguage);
        if (isAllDay) {
            return datePart;
        }
        String timePart = formatTime(zdt.toLocalTime(), use24Hour, isPersianLanguage);
        return isPersianLanguage ? (datePart + " • " + timePart) : (datePart + " • " + timePart);
    }

    public static String formatMonthYearHeader(LocalDate referenceDate, boolean useJalali, boolean isPersianLanguage) {
        if (useJalali) {
            JalaliCalendarUtils.JalaliDate jDate = JalaliCalendarUtils.gregorianToJalali(referenceDate);
            String raw = JalaliCalendarUtils.getMonthName(jDate.getMonth(), isPersianLanguage) + " " + jDate.getYear();
            return JalaliCalendarUtils.formatDigits(raw, isPersianLanguage);
        } else {
            DateTimeFormatter formatter = isChinese(isPersianLanguage)
                    ? DateTimeFormatter.ofPattern("yyyy年M月", Locale.SIMPLIFIED_CHINESE)
                    : DateTimeFormatter.ofPattern("MMMM yyyy",
                            isPersianLanguage ? new Locale("fa") : Locale.ENGLISH);
            return JalaliCalendarUtils.formatDigits(referenceDate.format(formatter), isPersianLanguage);
        }
    }

    public static String getWeekdayName(DayOfWeek dayOfWeek, boolean isPersianLanguage) {
        if (isPersianLanguage) {
            return PERSIAN_WEEKDAYS_FULL[dayOfWeek.getValue() - 1];
        }
        if (isChinese(false)) {
            return dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE);
        }
        return dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH);
    }

    public static String getWeekdayShortLabel(DayOfWeek dayOfWeek, boolean isPersianLanguage) {
        if (isPersianLanguage) {
            return PERSIAN_WEEKDAYS_SHORT[dayOfWeek.getValue() - 1];
        }
        if (isChinese(false)) {
            return dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.SIMPLIFIED_CHINESE);
        }
        return dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).substring(0, 2);
    }

    /** Chinese is detected from the default locale, which LocaleHelper keeps in sync with the app language. */
    private static boolean isChinese(boolean isPersianLanguage) {
        return !isPersianLanguage && "zh".equals(Locale.getDefault().getLanguage());
    }
}

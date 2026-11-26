package com.smarttask.utils;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Accurate bidirectional converter between Gregorian (ISO-8601 LocalDate) and
 * Solar Hijri / Jalali (Persian) calendar dates using the standard Kazimierz M. Borkowski /
 * Julian Day Number algorithm.
 */
public final class JalaliCalendarUtils {

    private static final String[] PERSIAN_MONTHS_FA = {
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    };

    private static final String[] PERSIAN_MONTHS_EN = {
            "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
            "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
    };

    private JalaliCalendarUtils() {
    }

    public static final class JalaliDate {
        private final int year;
        private final int month; // 1..12
        private final int day;   // 1..31

        public JalaliDate(int year, int month, int day) {
            if (month < 1 || month > 12) {
                throw new IllegalArgumentException("Invalid Jalali month: " + month);
            }
            int maxDays = getDaysInMonth(year, month);
            if (day < 1 || day > maxDays) {
                throw new IllegalArgumentException("Invalid Jalali day: " + day + " for month " + month + " in year " + year);
            }
            this.year = year;
            this.month = month;
            this.day = day;
        }

        public int getYear() {
            return year;
        }

        public int getMonth() {
            return month;
        }

        public int getDay() {
            return day;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof JalaliDate)) return false;
            JalaliDate that = (JalaliDate) o;
            return year == that.year && month == that.month && day == that.day;
        }

        @Override
        public int hashCode() {
            return Objects.hash(year, month, day);
        }

        @Override
        public String toString() {
            return String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day);
        }
    }

    /**
     * Converts a Gregorian LocalDate to a JalaliDate.
     */
    public static JalaliDate gregorianToJalali(LocalDate gregorian) {
        Objects.requireNonNull(gregorian, "gregorian date cannot be null");
        return gregorianToJalali(gregorian.getYear(), gregorian.getMonthValue(), gregorian.getDayOfMonth());
    }

    /**
     * Converts Gregorian (gy, gm, gd) to JalaliDate.
     */
    public static JalaliDate gregorianToJalali(int gy, int gm, int gd) {
        int[] g_d_m = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};
        int gy2 = (gm > 2) ? (gy + 1) : gy;
        int days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100)
                + ((gy2 + 399) / 400) + gd + g_d_m[gm - 1];
        int jy = -1595 + (33 * (days / 12053));
        days %= 12053;
        jy += 4 * (days / 1461);
        days %= 1461;
        if (days > 365) {
            jy += (days - 1) / 365;
            days = (days - 1) % 365;
        }
        int jm;
        int jd;
        if (days < 186) {
            jm = 1 + (days / 31);
            jd = 1 + (days % 31);
        } else {
            jm = 7 + ((days - 186) / 30);
            jd = 1 + ((days - 186) % 30);
        }
        return new JalaliDate(jy, jm, jd);
    }

    /**
     * Converts a JalaliDate to a Gregorian LocalDate.
     */
    public static LocalDate jalaliToGregorian(JalaliDate jalali) {
        Objects.requireNonNull(jalali, "jalali date cannot be null");
        return jalaliToGregorian(jalali.getYear(), jalali.getMonth(), jalali.getDay());
    }

    /**
     * Converts Jalali (jy, jm, jd) to Gregorian LocalDate.
     */
    public static LocalDate jalaliToGregorian(int jy, int jm, int jd) {
        int jyAdjusted = jy + 1595;
        int days = -355668 + (365 * jyAdjusted) + ((jyAdjusted / 33) * 8)
                + (((jyAdjusted % 33) + 3) / 4) + jd
                + ((jm < 7) ? (jm - 1) * 31 : ((jm - 7) * 30) + 186);
        int gy = 400 * (days / 146097);
        days %= 146097;
        if (days > 36524) {
            gy += 100 * (--days / 36524);
            days %= 36524;
            if (days >= 365) {
                days++;
            }
        }
        gy += 4 * (days / 1461);
        days %= 1461;
        if (days > 365) {
            gy += (days - 1) / 365;
            days = (days - 1) % 365;
        }
        int gd = days + 1;
        boolean isGregorianLeap = ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0));
        int[] sal_a = {0, 31, isGregorianLeap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
        int gm = 0;
        while (gm < 13 && gd > sal_a[gm]) {
            gd -= sal_a[gm];
            gm++;
        }
        return LocalDate.of(gy, gm, gd);
    }

    /**
     * Returns true if the given Jalali year is a leap year.
     */
    public static boolean isJalaliLeapYear(int jy) {
        LocalDate firstOfEsfand = jalaliToGregorian(jy, 12, 1);
        LocalDate firstOfNextFarvardin = jalaliToGregorian(jy + 1, 1, 1);
        long daysInEsfand = java.time.temporal.ChronoUnit.DAYS.between(firstOfEsfand, firstOfNextFarvardin);
        return daysInEsfand == 30;
    }

    /**
     * Returns the number of days in the specified Jalali month (1..12) for the given Jalali year.
     */
    public static int getDaysInMonth(int jy, int jm) {
        if (jm >= 1 && jm <= 6) {
            return 31;
        } else if (jm >= 7 && jm <= 11) {
            return 30;
        } else if (jm == 12) {
            return isJalaliLeapYear(jy) ? 30 : 29;
        }
        throw new IllegalArgumentException("Invalid Jalali month: " + jm);
    }

    public static String getMonthName(int month, boolean persianLanguage) {
        if (month < 1 || month > 12) {
            return "";
        }
        return persianLanguage ? PERSIAN_MONTHS_FA[month - 1] : PERSIAN_MONTHS_EN[month - 1];
    }

    /**
     * Converts ASCII digits (0-9) inside a string to Persian digits (۰-۹) when usePersianDigits is true.
     */
    public static String formatDigits(String input, boolean usePersianDigits) {
        if (input == null || !usePersianDigits) {
            return input;
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append((char) ('\u06F0' + (c - '0')));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Normalizes Persian and Arabic-Indic digits in user input to standard ASCII digits (0-9).
     */
    public static String normalizeToAsciiDigits(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '\u06F0' && c <= '\u06F9') {
                sb.append((char) ('0' + (c - '\u06F0')));
            } else if (c >= '\u0660' && c <= '\u0669') {
                sb.append((char) ('0' + (c - '\u0660')));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}

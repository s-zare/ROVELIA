package com.smarttask.unit;

import com.smarttask.data.entity.TaskEntity;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.usecase.OverdueCalculator;
import com.smarttask.utils.JalaliCalendarUtils;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Pure JVM unit tests for Jalali/Gregorian conversions, leap years, Persian digits, and OverdueCalculator.
 */
public class JalaliCalendarAndOverdueUnitTest {

    @Test
    public void jalaliConversion_matchesKnownHistoricalAndFutureDates() {
        // Nowruz 1405: 2026-03-21 -> 1405-01-01
        LocalDate gNowruz = LocalDate.of(2026, 3, 21);
        JalaliCalendarUtils.JalaliDate jNowruz = JalaliCalendarUtils.gregorianToJalali(gNowruz);
        assertEquals(new JalaliCalendarUtils.JalaliDate(1405, 1, 1), jNowruz);
        assertEquals(gNowruz, JalaliCalendarUtils.jalaliToGregorian(jNowruz));

        // 2026-11-13 -> 1405-08-22 (22 Aban 1405)
        LocalDate gNov = LocalDate.of(2026, 11, 13);
        JalaliCalendarUtils.JalaliDate jNov = JalaliCalendarUtils.gregorianToJalali(gNov);
        assertEquals(new JalaliCalendarUtils.JalaliDate(1405, 8, 22), jNov);
        assertEquals(gNov, JalaliCalendarUtils.jalaliToGregorian(jNov));

        // Verify round-trip identity across 1,500 consecutive days including leap years
        LocalDate start = LocalDate.of(2023, 1, 1);
        for (int i = 0; i < 1500; i++) {
            LocalDate d = start.plusDays(i);
            JalaliCalendarUtils.JalaliDate jd = JalaliCalendarUtils.gregorianToJalali(d);
            LocalDate roundTrip = JalaliCalendarUtils.jalaliToGregorian(jd);
            assertEquals("Mismatch at " + d, d, roundTrip);
        }
    }

    @Test
    public void persianDigits_formatAndNormalizeCorrectly() {
        String formatted = JalaliCalendarUtils.formatDigits("1405/08/22 - 09:30", true);
        assertEquals("۱۴۰۵/۰۸/۲۲ - ۰۹:۳۰", formatted);
        assertEquals("1405/08/22 - 09:30", JalaliCalendarUtils.normalizeToAsciiDigits(formatted));
    }

    @Test
    public void overdueCalculator_evaluatesDeadlinesAndCompletionDeterministically() {
        ZoneId utc = ZoneId.of("UTC");
        long now = 1_700_000_000_000L;

        TaskEntity pastPending = new TaskEntity(
                1L, "Past task", "", null, 2, TaskStatus.PENDING.getCode(),
                now - 60_000L, false, now - 120_000L, now - 120_000L, null, false, 15
        );
        assertTrue(OverdueCalculator.isTaskOverdue(pastPending, now, utc));
        assertEquals(TaskStatus.OVERDUE, OverdueCalculator.resolveEffectiveStatus(pastPending, now, utc));

        // Completed task with past deadline is NOT overdue
        TaskEntity pastCompleted = new TaskEntity(
                2L, "Done task", "", null, 2, TaskStatus.COMPLETED.getCode(),
                now - 60_000L, false, now - 120_000L, now, now, false, 15
        );
        assertFalse(OverdueCalculator.isTaskOverdue(pastCompleted, now, utc));
        assertEquals(TaskStatus.COMPLETED, OverdueCalculator.resolveEffectiveStatus(pastCompleted, now, utc));
    }
}

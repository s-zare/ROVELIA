package com.smarttask.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** A finite set of independently editable planner entries, anchored to local wall time. */
public enum RepeatSchedule {
    ONCE(1, 0), DAILY_WEEK(7, 1), WEEKLY_MONTH(4, 7);

    public final int count;
    private final int spacingDays;

    RepeatSchedule(int count, int spacingDays) {
        this.count = count;
        this.spacingDays = spacingDays;
    }

    public long occurrence(long first, int index, ZoneId zone) {
        if (index < 0 || index >= count) throw new IllegalArgumentException("Occurrence outside series");
        return Instant.ofEpochMilli(first).atZone(zone).plusDays((long) index * spacingDays)
                .toInstant().toEpochMilli();
    }

    public static long moveToDate(long original, LocalDate target, ZoneId zone) {
        ZonedDateTime local = Instant.ofEpochMilli(original).atZone(zone);
        return ZonedDateTime.ofLocal(target.atTime(local.toLocalTime()), zone, local.getOffset())
                .toInstant().toEpochMilli();
    }
}

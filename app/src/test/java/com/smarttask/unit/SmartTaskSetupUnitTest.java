package com.smarttask.unit;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Pure JVM unit tests verifying Java 11 and java.time toolchain setup for SmartTask.
 */
public class SmartTaskSetupUnitTest {

    @Test
    public void javaTimeApi_isAvailableOnJvm() {
        Instant now = Instant.parse("2026-11-13T12:00:00Z");
        assertNotNull(now);
        assertEquals(2026, now.atZone(ZoneId.of("UTC")).getYear());
    }
}

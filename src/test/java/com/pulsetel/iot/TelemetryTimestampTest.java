package com.pulsetel.iot;

import com.pulsetel.iot.service.TelemetryService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryTimestampTest {
    @Test
    void parsesIsoEpochAndFallsBackToNow() {
        LocalDateTime expected = LocalDateTime.of(2026, 12, 23, 8, 30);
        assertEquals(expected, TelemetryService.parseTimestamp("2026-12-23T08:30:00"));
        assertEquals(expected, TelemetryService.parseTimestamp(
                String.valueOf(expected.toInstant(ZoneOffset.UTC).toEpochMilli())));
        assertNotNull(TelemetryService.parseTimestamp("not-a-timestamp"));
        assertNotNull(TelemetryService.parseTimestamp(null));
    }
}

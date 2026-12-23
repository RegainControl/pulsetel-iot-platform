package com.pulsetel.iot.domain.dto;

import com.pulsetel.iot.domain.enums.MetricQuality;
import lombok.Data;
import java.util.HashMap;
import java.util.Map;

/** JSON payload published by devices to iot/v1/{deviceId}/telemetry. */
@Data
public class TelemetryPayload {
    /** Optional; inferred from MQTT topic when absent. */
    private String deviceId;
    /** ISO-8601 string or epoch milliseconds; defaults to current time. */
    private String timestamp;
    private Map<String, Double> metrics = new HashMap<>();
    private Map<String, String> units = new HashMap<>();
    private MetricQuality quality = MetricQuality.GOOD;
    private Integer signalDbm;
    private Integer batteryPct;
    private String ipAddress;
}

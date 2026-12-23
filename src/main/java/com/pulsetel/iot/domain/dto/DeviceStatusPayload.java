package com.pulsetel.iot.domain.dto;

import lombok.Data;

/** Heartbeat payload published to iot/v1/{deviceId}/status. */
@Data
public class DeviceStatusPayload {
    private String status;
    private Integer signalDbm;
    private Integer batteryPct;
    private String ipAddress;
    private String firmwareVersion;
    private String timestamp;
}

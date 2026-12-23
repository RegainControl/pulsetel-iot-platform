package com.pulsetel.iot.domain.dto;

import com.pulsetel.iot.domain.enums.DeviceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DeviceCreateRequest {
    @NotBlank
    private String deviceId;
    @NotBlank
    private String name;
    @NotNull
    private DeviceType deviceType;
    private String model;
    private String firmwareVersion;
    private Long siteId;
    private Long simId;
    private String ipAddress;
    private String metadataJson;
}

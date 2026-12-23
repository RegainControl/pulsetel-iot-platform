package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.dto.DeviceCreateRequest;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.enums.DeviceStatus;
import com.pulsetel.iot.domain.enums.DeviceType;
import com.pulsetel.iot.service.DeviceService;
import com.pulsetel.iot.service.TelemetryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
@Tag(name = "Devices", description = "IoT / telecom device inventory and liveness")
public class DeviceController {
    private final DeviceService deviceService;
    private final TelemetryService telemetryService;

    @GetMapping
    @Operation(summary = "List devices, optionally filtered by status and type")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) DeviceStatus status,
            @RequestParam(required = false) DeviceType type) {
        List<Map<String, Object>> rows = deviceService.list(status, type).stream()
                .map(d -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", d.getId());
                    m.put("deviceId", d.getDeviceId());
                    m.put("name", d.getName());
                    m.put("deviceType", d.getDeviceType());
                    m.put("model", d.getModel());
                    m.put("firmwareVersion", d.getFirmwareVersion());
                    m.put("siteId", d.getSiteId());
                    m.put("simId", d.getSimId());
                    m.put("ipAddress", d.getIpAddress());
                    m.put("status", d.getStatus());
                    m.put("redisOnline", deviceService.isOnline(d.getDeviceId()));
                    m.put("lastSeen", d.getLastSeen());
                    m.put("signalDbm", d.getSignalDbm());
                    m.put("batteryPct", d.getBatteryPct());
                    return m;
                }).toList();
        return ApiResponse.ok(rows, rows.size());
    }

    @GetMapping("/{deviceId}")
    @Operation(summary = "Get a single device with its latest cached telemetry")
    public ApiResponse<Map<String, Object>> get(@PathVariable String deviceId) {
        Device device = deviceService.getByDeviceId(deviceId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("device", device);
        result.put("latestTelemetry", telemetryService.latest(deviceId));
        result.put("redisOnline", deviceService.isOnline(deviceId));
        return ApiResponse.ok(result);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Register a new device")
    public ApiResponse<Device> create(@Valid @RequestBody DeviceCreateRequest request) {
        return ApiResponse.ok(deviceService.create(request));
    }

    @DeleteMapping("/{deviceId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Remove a device and its Redis state")
    public ApiResponse<Void> delete(@PathVariable String deviceId) {
        deviceService.delete(deviceId);
        return ApiResponse.ok(null);
    }
}

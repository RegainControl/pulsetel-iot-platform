package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.dto.TelemetryPayload;
import com.pulsetel.iot.domain.entity.TelemetryRecord;
import com.pulsetel.iot.repository.TelemetryRecordRepository;
import com.pulsetel.iot.service.TelemetryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/telemetry")
@RequiredArgsConstructor
@Tag(name = "Telemetry", description = "Time-series ingestion, Redis latest-value cache and aggregations")
public class TelemetryController {
    private final TelemetryService telemetryService;
    private final TelemetryRecordRepository repository;

    @GetMapping("/{deviceId}/latest")
    @Operation(summary = "Latest metric values for a device (Redis hash, DB fallback)")
    public ApiResponse<Map<String, Object>> latest(@PathVariable String deviceId) {
        return ApiResponse.ok(telemetryService.latest(deviceId));
    }

    @GetMapping("/{deviceId}/history")
    @Operation(summary = "Query persisted telemetry history within a time window")
    public ApiResponse<List<TelemetryRecord>> history(
            @PathVariable String deviceId,
            @RequestParam(required = false) String metric,
            @RequestParam(defaultValue = "24") int hours,
            @RequestParam(defaultValue = "500") int limit) {
        LocalDateTime to = LocalDateTime.now();
        return ApiResponse.ok(telemetryService.history(deviceId, metric, to.minusHours(hours), to, limit));
    }

    @GetMapping("/aggregate")
    @Operation(summary = "Average / min / max / sample count per metric over the last N hours")
    public ApiResponse<List<TelemetryRecordRepository.MetricAggregate>> aggregate(
            @RequestParam(defaultValue = "24") int hours) {
        return ApiResponse.ok(telemetryService.aggregate(hours));
    }

    @PostMapping("/{deviceId}/ingest")
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Ingest telemetry directly over REST (same pipeline as MQTT ingestion)")
    public ApiResponse<List<TelemetryRecord>> ingest(@PathVariable String deviceId,
                                                     @RequestBody TelemetryPayload payload) {
        return ApiResponse.ok(telemetryService.ingest(deviceId, payload));
    }
}

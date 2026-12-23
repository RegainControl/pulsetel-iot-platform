package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.entity.AlarmEvent;
import com.pulsetel.iot.domain.entity.SimCard;
import com.pulsetel.iot.domain.enums.AlarmSeverity;
import com.pulsetel.iot.domain.enums.AlarmStatus;
import com.pulsetel.iot.domain.enums.DeviceStatus;
import com.pulsetel.iot.domain.enums.SimStatus;
import com.pulsetel.iot.mqtt.MqttGateway;
import com.pulsetel.iot.repository.DeviceRepository;
import com.pulsetel.iot.repository.SimCardRepository;
import com.pulsetel.iot.service.AlarmService;
import com.pulsetel.iot.service.TelemetryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Aggregated KPIs for the live demo console")
public class DashboardController {
    private final DeviceRepository deviceRepository;
    private final SimCardRepository simCardRepository;
    private final AlarmService alarmService;
    private final TelemetryService telemetryService;
    private final MqttGateway mqtt;

    @GetMapping("/overview")
    @Operation(summary = "Fleet, telecom SIM, alarm and telemetry KPIs")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalDevices", deviceRepository.count());
        data.put("onlineDevices", deviceRepository.countByStatus(DeviceStatus.ONLINE));
        data.put("offlineDevices", deviceRepository.countByStatus(DeviceStatus.OFFLINE));
        data.put("maintenanceDevices", deviceRepository.countByStatus(DeviceStatus.MAINTENANCE));
        data.put("activeAlarms", alarmService.listEvents(AlarmStatus.ACTIVE).size());
        data.put("criticalAlarms", alarmService.listEvents(null).stream()
                .filter(a -> a.getSeverity() == AlarmSeverity.CRITICAL && a.getStatus() == AlarmStatus.ACTIVE)
                .count());
        data.put("mqttConnected", mqtt.isConnected());

        List<SimCard> sims = simCardRepository.findAll();
        data.put("totalSims", sims.size());
        data.put("activeSims", sims.stream().filter(s -> s.getStatus() == SimStatus.ACTIVE).count());
        data.put("exhaustedSims", sims.stream().filter(s -> s.getStatus() == SimStatus.EXHAUSTED).count());
        data.put("totalDataUsedMb", sims.stream().mapToLong(s -> s.getDataUsedMb() == null ? 0 : s.getDataUsedMb()).sum());
        data.put("totalDataLimitMb", sims.stream().mapToLong(s -> s.getDataLimitMb() == null ? 0 : s.getDataLimitMb()).sum());

        List<AlarmEvent> recent = alarmService.listEvents(null).stream().limit(10).toList();
        data.put("recentAlarms", recent);
        data.put("metrics24h", telemetryService.aggregate(24));
        return ApiResponse.ok(data);
    }
}

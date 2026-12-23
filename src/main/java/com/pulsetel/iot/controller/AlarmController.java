package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.dto.AlarmRuleRequest;
import com.pulsetel.iot.domain.entity.AlarmEvent;
import com.pulsetel.iot.domain.entity.AlarmRule;
import com.pulsetel.iot.domain.enums.AlarmStatus;
import com.pulsetel.iot.service.AlarmService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/alarms")
@RequiredArgsConstructor
@Tag(name = "Alarms", description = "Threshold rules, alarm lifecycle and MQTT alarm publishing")
public class AlarmController {
    private final AlarmService alarmService;

    @GetMapping
    @Operation(summary = "List alarm events, optionally filtered by status")
    public ApiResponse<List<AlarmEvent>> events(@RequestParam(required = false) AlarmStatus status) {
        List<AlarmEvent> events = alarmService.listEvents(status);
        return ApiResponse.ok(events, events.size());
    }

    @PostMapping("/{id}/ack")
    @Operation(summary = "Acknowledge an active alarm")
    public ApiResponse<AlarmEvent> acknowledge(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.ok(alarmService.acknowledge(id,
                authentication == null ? "demo" : authentication.getName()));
    }

    @PostMapping("/{id}/resolve")
    @Operation(summary = "Resolve an alarm")
    public ApiResponse<AlarmEvent> resolve(@PathVariable Long id) {
        return ApiResponse.ok(alarmService.resolve(id));
    }

    @GetMapping("/rules")
    @Operation(summary = "List alarm rules")
    public ApiResponse<List<AlarmRule>> rules() {
        return ApiResponse.ok(alarmService.listRules());
    }

    @PostMapping("/rules")
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Create a threshold alarm rule")
    public ApiResponse<AlarmRule> createRule(@Valid @RequestBody AlarmRuleRequest request) {
        return ApiResponse.ok(alarmService.createRule(request));
    }

    @PatchMapping("/rules/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Enable or disable an alarm rule")
    public ApiResponse<AlarmRule> toggleRule(@PathVariable Long id, @RequestParam boolean enabled) {
        return ApiResponse.ok(alarmService.toggleRule(id, enabled));
    }

    @DeleteMapping("/rules/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete an alarm rule")
    public ApiResponse<Void> deleteRule(@PathVariable Long id) {
        alarmService.deleteRule(id);
        return ApiResponse.ok(null);
    }
}

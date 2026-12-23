package com.pulsetel.iot.controller;

import com.pulsetel.iot.common.ApiResponse;
import com.pulsetel.iot.domain.dto.CommandRequest;
import com.pulsetel.iot.domain.entity.DeviceCommand;
import com.pulsetel.iot.service.CommandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/commands")
@RequiredArgsConstructor
@Tag(name = "Downlink Commands", description = "Send MQTT commands to devices and track ACKs")
public class CommandController {
    private final CommandService commandService;

    @GetMapping
    @Operation(summary = "List issued commands, optionally filtered by deviceId")
    public ApiResponse<List<DeviceCommand>> list(@RequestParam(required = false) String deviceId) {
        List<DeviceCommand> rows = commandService.list(deviceId);
        return ApiResponse.ok(rows, rows.size());
    }

    @GetMapping("/{commandId}")
    @Operation(summary = "Get command status and device response")
    public ApiResponse<DeviceCommand> get(@PathVariable String commandId) {
        return ApiResponse.ok(commandService.get(commandId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasRole('OPERATOR')")
    @Operation(summary = "Issue a command to a device over MQTT")
    public ApiResponse<DeviceCommand> send(@Valid @RequestBody CommandRequest request,
                                           Authentication authentication) {
        return ApiResponse.ok(commandService.send(request,
                authentication == null ? "demo" : authentication.getName()));
    }
}

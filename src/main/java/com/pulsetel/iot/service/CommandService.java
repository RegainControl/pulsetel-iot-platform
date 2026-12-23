package com.pulsetel.iot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsetel.iot.common.BusinessException;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.CommandAckPayload;
import com.pulsetel.iot.domain.dto.CommandRequest;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.entity.DeviceCommand;
import com.pulsetel.iot.domain.enums.CommandStatus;
import com.pulsetel.iot.mqtt.MqttGateway;
import com.pulsetel.iot.mqtt.TopicNames;
import com.pulsetel.iot.repository.DeviceCommandRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommandService {
    private final DeviceCommandRepository commandRepository;
    private final DeviceService deviceService;
    private final MqttGateway mqtt;
    private final RealtimeEventService events;
    private final ObjectMapper mapper;
    private final IotProperties properties;

    @Transactional
    public DeviceCommand send(CommandRequest request, String issuedBy) {
        Device device = deviceService.getByDeviceId(request.getDeviceId());
        if (device.getStatus() != com.pulsetel.iot.domain.enums.DeviceStatus.ONLINE) {
            throw new BusinessException(409, "Device is not ONLINE: " + request.getDeviceId());
        }
        String commandId = "CMD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String payloadJson = toJson(request.getPayload() == null ? Map.of() : request.getPayload());
        DeviceCommand command = DeviceCommand.builder()
                .commandId(commandId)
                .deviceId(request.getDeviceId())
                .commandType(request.getCommandType())
                .payloadJson(payloadJson)
                .status(CommandStatus.PENDING)
                .issuedBy(issuedBy)
                .issuedAt(LocalDateTime.now())
                .build();
        commandRepository.save(command);

        Map<String, Object> message = new LinkedHashMap<>();
        message.put("commandId", commandId);
        message.put("commandType", request.getCommandType().name());
        message.put("payload", request.getPayload() == null ? Map.of() : request.getPayload());
        message.put("issuedAt", command.getIssuedAt().toString());
        try {
            mqtt.publish(TopicNames.command(properties.getTopicPrefix(), request.getDeviceId()),
                    mapper.writeValueAsString(message));
            command.setStatus(CommandStatus.SENT);
            commandRepository.save(command);
        } catch (Exception ex) {
            command.setStatus(CommandStatus.FAILED);
            command.setResultJson("{\"error\":\"" + ex.getMessage() + "\"}");
            commandRepository.save(command);
            throw new BusinessException(502, "Failed to deliver command to MQTT broker: " + ex.getMessage());
        }
        events.publish("command", command);
        return command;
    }

    @Transactional
    public DeviceCommand acknowledge(CommandAckPayload ack) {
        if (ack.getCommandId() == null || ack.getCommandId().isBlank()) {
            log.warn("Received command ACK without commandId");
            return null;
        }
        DeviceCommand command = commandRepository.findByCommandId(ack.getCommandId()).orElse(null);
        if (command == null) {
            log.warn("Unknown commandId in ACK: {}", ack.getCommandId());
            return null;
        }
        command.setStatus(ack.getStatus() == null ? CommandStatus.ACKED : ack.getStatus());
        command.setResultJson(toJson(ack.getResult() == null ? Map.of() : ack.getResult()));
        command.setAcknowledgedAt(LocalDateTime.now());
        DeviceCommand saved = commandRepository.save(command);
        events.publish("command", saved);
        return saved;
    }

    public DeviceCommand get(String commandId) {
        return commandRepository.findByCommandId(commandId)
                .orElseThrow(() -> new BusinessException(404, "Command not found: " + commandId));
    }

    public List<DeviceCommand> list(String deviceId) {
        return deviceId == null || deviceId.isBlank()
                ? commandRepository.findTop100ByOrderByIssuedAtDesc()
                : commandRepository.findByDeviceIdOrderByIssuedAtDesc(deviceId);
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void timeoutSentCommands() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(5);
        for (DeviceCommand cmd : commandRepository.findTop100ByOrderByIssuedAtDesc()) {
            if (cmd.getStatus() == CommandStatus.SENT && cmd.getIssuedAt().isBefore(cutoff)) {
                cmd.setStatus(CommandStatus.TIMEOUT);
                commandRepository.save(cmd);
                events.publish("command", cmd);
            }
        }
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}

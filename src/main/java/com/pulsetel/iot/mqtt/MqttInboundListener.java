package com.pulsetel.iot.mqtt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.CommandAckPayload;
import com.pulsetel.iot.domain.dto.DeviceStatusPayload;
import com.pulsetel.iot.domain.dto.TelemetryPayload;
import com.pulsetel.iot.service.CommandService;
import com.pulsetel.iot.service.DeviceService;
import com.pulsetel.iot.service.TelemetryService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttMessageListener;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Bridges inbound MQTT messages into the domain services. */
@Slf4j
@Component
@DependsOn("mqttGateway")
@RequiredArgsConstructor
public class MqttInboundListener {
    private final MqttGateway mqtt;
    private final ObjectMapper mapper;
    private final IotProperties properties;
    private final TelemetryService telemetryService;
    private final DeviceService deviceService;
    private final CommandService commandService;
    private volatile boolean shuttingDown = false;

    @PreDestroy
    public void stop() {
        shuttingDown = true;
    }

    @PostConstruct
    public void subscribe() {
        String prefix = properties.getTopicPrefix();
        mqtt.subscribe(prefix + "/+/telemetry", onMessage((topic, body) -> {
            TelemetryPayload payload = mapper.readValue(body, TelemetryPayload.class);
            String deviceId = payload.getDeviceId() != null
                    ? payload.getDeviceId() : TopicNames.deviceIdFromTopic(prefix, topic);
            if ("events".equals(deviceId) || deviceId == null) {
                log.debug("Ignoring non-device telemetry topic {}", topic);
                return;
            }
            telemetryService.ingest(deviceId, payload);
        }));
        mqtt.subscribe(prefix + "/+/status", onMessage((topic, body) -> {
            String deviceId = TopicNames.deviceIdFromTopic(prefix, topic);
            deviceService.applyHeartbeat(deviceId, mapper.readValue(body, DeviceStatusPayload.class));
        }));
        mqtt.subscribe(prefix + "/+/command/ack", onMessage((topic, body) -> {
            commandService.acknowledge(mapper.readValue(body, CommandAckPayload.class));
        }));
    }

    private IMqttMessageListener onMessage(TopicHandler handler) {
        return (topic, message) -> {
            if (shuttingDown) return;
            try {
                String body = new String(message.getPayload(), StandardCharsets.UTF_8);
                handler.handle(topic, body);
            } catch (Exception ex) {
                if (shuttingDown) return;
                log.error("Failed to process MQTT message on {}: {}", topic, ex.getMessage());
            }
        };
    }

    @FunctionalInterface
    private interface TopicHandler {
        void handle(String topic, String body) throws Exception;
    }
}

package com.pulsetel.iot.simulator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.CommandAckPayload;
import com.pulsetel.iot.domain.dto.TelemetryPayload;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.enums.DeviceStatus;
import com.pulsetel.iot.mqtt.MqttGateway;
import com.pulsetel.iot.mqtt.TopicNames;
import com.pulsetel.iot.repository.DeviceRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Synthetic MQTT device fleet for portfolio demos. Publishes through the exact same MQTT topics
 * as real hardware, so ingestion, Redis caching, alarm rules and downlink commands are all exercised.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "iot.simulator", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class DeviceSimulator {
    private final DeviceRepository deviceRepository;
    private final MqttGateway mqtt;
    private final ObjectMapper mapper;
    private final IotProperties properties;
    private final AtomicLong ticks = new AtomicLong();
    private volatile boolean shuttingDown = false;

    @PreDestroy
    public void stop() {
        shuttingDown = true;
    }

    @PostConstruct
    public void subscribeToCommands() {
        if (!properties.getSimulator().isAutoAckCommands()) return;
        String prefix = properties.getTopicPrefix();
        mqtt.subscribe(prefix + "/+/command", (topic, message) -> {
            try {
                String body = new String(message.getPayload(), StandardCharsets.UTF_8);
                Map<?, ?> cmd = mapper.readValue(body, Map.class);
                String commandId = cmd.get("commandId") == null ? null : cmd.get("commandId").toString();
                if (commandId == null) return;
                Thread.sleep(250); // simulate device round-trip
                CommandAckPayload ack = new CommandAckPayload();
                ack.setCommandId(commandId);
                ack.setStatus(com.pulsetel.iot.domain.enums.CommandStatus.ACKED);
                ack.setResult(Map.of("executed", true, "simulated", true,
                        "deviceTime", LocalDateTime.now().toString()));
                String deviceId = TopicNames.deviceIdFromTopic(prefix, topic);
                mqtt.publish(TopicNames.commandAck(prefix, deviceId), mapper.writeValueAsString(ack));
                log.info("Simulator ACKed command {} for {}", commandId, deviceId);
            } catch (Exception ex) {
                log.warn("Simulator failed to ACK command on {}: {}", topic, ex.getMessage());
            }
        });
    }

    @Scheduled(fixedDelayString = "${iot.simulator.interval-ms:5000}")
    public void publishTelemetry() {
        if (shuttingDown) return;
        long tick = ticks.incrementAndGet();
        // Simulate every operational device (including ones that were OFFLINE at startup),
        // so ingestion + presence TTL bring the fleet back online automatically.
        List<Device> devices = deviceRepository.findAll().stream()
                .filter(d -> d.getStatus() != DeviceStatus.MAINTENANCE
                        && d.getStatus() != DeviceStatus.FAULT).toList();
        if (devices.isEmpty()) return;
        if (tick == 1) log.info("Simulator started with {} operational devices", devices.size());

        for (int i = 0; i < devices.size(); i++) {
            Device device = devices.get(i);
            try {
                TelemetryPayload payload = buildPayload(device, tick, i);
                mqtt.publish(TopicNames.telemetry(properties.getTopicPrefix(), device.getDeviceId()),
                        mapper.writeValueAsString(payload));
                if (tick % 3 == 0) {
                    Map<String, Object> heartbeat = new LinkedHashMap<>();
                    heartbeat.put("status", "ONLINE");
                    heartbeat.put("signalDbm", payload.getSignalDbm());
                    heartbeat.put("batteryPct", payload.getBatteryPct());
                    heartbeat.put("timestamp", LocalDateTime.now().toString());
                    mqtt.publish(TopicNames.status(properties.getTopicPrefix(), device.getDeviceId()),
                            mapper.writeValueAsString(heartbeat));
                }
            } catch (Exception ex) {
                log.debug("Simulator tick {} failed for {}: {}", tick, device.getDeviceId(), ex.getMessage());
            }
        }
    }

    private TelemetryPayload buildPayload(Device device, long tick, int index) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Map<String, Double> metrics = new LinkedHashMap<>();
        Map<String, String> units = new LinkedHashMap<>();

        // Periodically inject threshold breaches so the alarm engine produces live demo events
        boolean overheatSpike = (tick % 12 == 0 && index == 0);
        boolean weakSignalSpike = (tick % 17 == 0 && device.getDeviceType().name().equals("CPE"));

        double temp = overheatSpike ? 72.4 : 28 + rnd.nextDouble(22);
        metrics.put("temperature", round(temp));
        units.put("temperature", "C");
        metrics.put("humidity", round(35 + rnd.nextDouble(30)));
        units.put("humidity", "%");
        metrics.put("voltage", round((device.getDeviceType().name().equals("METER") ? 225 : 12)
                + rnd.nextDouble(10)));
        units.put("voltage", "V");
        metrics.put("latency_ms", round(8 + rnd.nextDouble(45)));
        units.put("latency_ms", "ms");
        metrics.put("packet_loss", round(overheatSpike ? 6.8 : rnd.nextDouble(1.5)));
        units.put("packet_loss", "%");
        metrics.put("throughput_mbps", round(10 + rnd.nextDouble(90)));
        units.put("throughput_mbps", "Mbps");

        int signal = weakSignalSpike ? -106 : -68 - rnd.nextInt(28);
        Integer battery = device.getDeviceType().name().equals("SENSOR")
                ? 30 + rnd.nextInt(65) : null;
        if (battery != null) metrics.put("battery_pct", battery.doubleValue());

        TelemetryPayload payload = new TelemetryPayload();
        payload.setDeviceId(device.getDeviceId());
        payload.setTimestamp(LocalDateTime.now().toString());
        payload.setMetrics(metrics);
        payload.setUnits(units);
        payload.setSignalDbm(signal);
        payload.setBatteryPct(battery);
        payload.setIpAddress(device.getIpAddress());
        return payload;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}

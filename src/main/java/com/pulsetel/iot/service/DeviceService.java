package com.pulsetel.iot.service;

import com.pulsetel.iot.common.BusinessException;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.DeviceCreateRequest;
import com.pulsetel.iot.domain.dto.DeviceStatusPayload;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.enums.DeviceStatus;
import com.pulsetel.iot.domain.enums.DeviceType;
import com.pulsetel.iot.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {
    private final DeviceRepository deviceRepository;
    private final StringRedisTemplate redis;
    private final IotProperties properties;
    private final RealtimeEventService events;

    public Device getByDeviceId(String deviceId) {
        return deviceRepository.findByDeviceId(deviceId)
                .orElseThrow(() -> new BusinessException(404, "Device not found: " + deviceId));
    }

    public List<Device> list(DeviceStatus status, DeviceType type) {
        return deviceRepository.findAll().stream()
                .filter(d -> status == null || d.getStatus() == status)
                .filter(d -> type == null || d.getDeviceType() == type)
                .toList();
    }

    @Transactional
    public Device create(DeviceCreateRequest request) {
        if (deviceRepository.existsByDeviceId(request.getDeviceId())) {
            throw new BusinessException(409, "Device already exists: " + request.getDeviceId());
        }
        Device device = Device.builder()
                .deviceId(request.getDeviceId())
                .name(request.getName())
                .deviceType(request.getDeviceType())
                .model(request.getModel())
                .firmwareVersion(request.getFirmwareVersion())
                .siteId(request.getSiteId())
                .simId(request.getSimId())
                .ipAddress(request.getIpAddress())
                .metadataJson(request.getMetadataJson())
                .status(DeviceStatus.OFFLINE)
                .build();
        Device saved = deviceRepository.save(device);
        events.publish("device", Map.of("action", "created", "deviceId", saved.getDeviceId()));
        return saved;
    }

    @Transactional
    public void delete(String deviceId) {
        Device device = getByDeviceId(deviceId);
        deviceRepository.delete(device);
        redis.delete(List.of(RedisKeys.presence(deviceId), RedisKeys.latest(deviceId),
                RedisKeys.history(deviceId)));
        events.publish("device", Map.of("action", "deleted", "deviceId", deviceId));
    }

    /** Called on MQTT heartbeat or telemetry; Redis presence acts as a fast TTL-based liveness store. */
    @Transactional
    public void touchPresence(String deviceId, Integer signalDbm, Integer batteryPct, String ipAddress) {
        Device device = getByDeviceId(deviceId);
        boolean wasOffline = device.getStatus() != DeviceStatus.ONLINE;
        LocalDateTime now = LocalDateTime.now();
        device.setStatus(DeviceStatus.ONLINE);
        device.setLastSeen(now);
        if (signalDbm != null) device.setSignalDbm(signalDbm);
        if (batteryPct != null) device.setBatteryPct(batteryPct);
        if (ipAddress != null && !ipAddress.isBlank()) device.setIpAddress(ipAddress);
        deviceRepository.save(device);

        redis.opsForValue().set(RedisKeys.presence(deviceId), "1",
                Duration.ofSeconds(properties.getDeviceTimeoutSeconds()));
        if (wasOffline) {
            events.publish("device", Map.of("action", "online", "deviceId", deviceId,
                    "timestamp", now.toString()));
        }
    }

    @Transactional
    public void applyHeartbeat(String deviceId, DeviceStatusPayload payload) {
        Device device = getByDeviceId(deviceId);
        if (payload.getStatus() != null) {
            try {
                DeviceStatus desired = DeviceStatus.valueOf(payload.getStatus().toUpperCase());
                device.setStatus(desired);
            } catch (IllegalArgumentException ignored) {
                log.warn("Ignoring unknown device status {} from {}", payload.getStatus(), deviceId);
            }
        }
        if (device.getStatus() == DeviceStatus.ONLINE) {
            touchPresence(deviceId, payload.getSignalDbm(), payload.getBatteryPct(), payload.getIpAddress());
        } else {
            device.setLastSeen(LocalDateTime.now());
            if (payload.getSignalDbm() != null) device.setSignalDbm(payload.getSignalDbm());
            if (payload.getBatteryPct() != null) device.setBatteryPct(payload.getBatteryPct());
            deviceRepository.save(device);
        }
        if (payload.getFirmwareVersion() != null) {
            device.setFirmwareVersion(payload.getFirmwareVersion());
            deviceRepository.save(device);
        }
        events.publish("device", Map.of("action", "heartbeat", "deviceId", deviceId,
                "status", device.getStatus().name()));
    }

    public boolean isOnline(String deviceId) {
        return Boolean.TRUE.equals(redis.hasKey(RedisKeys.presence(deviceId)));
    }

    /** Marks devices OFFLINE when their Redis presence TTL has expired. */
    @Scheduled(initialDelay = 120000, fixedDelay = 60000)
    @Transactional
    public void detectStaleDevices() {
        for (Device device : deviceRepository.findByStatus(DeviceStatus.ONLINE)) {
            if (!isOnline(device.getDeviceId())) {
                device.setStatus(DeviceStatus.OFFLINE);
                deviceRepository.save(device);
                events.publish("device", Map.of("action", "offline", "deviceId", device.getDeviceId()));
                log.info("Device {} marked OFFLINE (presence TTL expired)", device.getDeviceId());
            }
        }
    }
}

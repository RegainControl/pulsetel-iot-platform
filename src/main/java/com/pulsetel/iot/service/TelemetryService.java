package com.pulsetel.iot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.TelemetryPayload;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.entity.TelemetryRecord;
import com.pulsetel.iot.domain.enums.MetricQuality;
import com.pulsetel.iot.mqtt.MqttGateway;
import com.pulsetel.iot.mqtt.TopicNames;
import com.pulsetel.iot.repository.DeviceRepository;
import com.pulsetel.iot.repository.TelemetryRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelemetryService {
    private final TelemetryRecordRepository telemetryRepository;
    private final DeviceRepository deviceRepository;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final DeviceService deviceService;
    private final AlarmService alarmService;
    private final SimCardService simCardService;
    private final MqttGateway mqtt;
    private final RealtimeEventService events;
    private final IotProperties properties;

    /** Main ingestion path for MQTT telemetry (and REST simulation endpoint). */
    @Transactional
    public List<TelemetryRecord> ingest(String deviceId, TelemetryPayload payload) {
        Device device = deviceService.getByDeviceId(deviceId);
        LocalDateTime recordedAt = parseTimestamp(payload.getTimestamp());
        LocalDateTime receivedAt = LocalDateTime.now();
        MetricQuality quality = payload.getQuality() == null ? MetricQuality.GOOD : payload.getQuality();

        List<TelemetryRecord> records = new ArrayList<>();
        for (Map.Entry<String, Double> entry : payload.getMetrics().entrySet()) {
            if (entry.getValue() == null || entry.getValue().isNaN()) continue;
            records.add(TelemetryRecord.builder()
                    .deviceId(deviceId)
                    .metric(entry.getKey())
                    .metricValue(entry.getValue())
                    .unit(payload.getUnits() == null ? null : payload.getUnits().get(entry.getKey()))
                    .recordedAt(recordedAt)
                    .receivedAt(receivedAt)
                    .quality(quality)
                    .build());
        }
        if (records.isEmpty()) return records;

        telemetryRepository.saveAll(records);
        updateRedisCache(deviceId, payload, records, recordedAt);
        deviceService.touchPresence(deviceId, payload.getSignalDbm(), payload.getBatteryPct(),
                payload.getIpAddress());

        // Telecom flavor: attribute traffic to the SIM bound to this device
        simCardService.consumeDataByDeviceId(deviceId, 0.02);

        alarmService.evaluate(device, payload.getMetrics(), recordedAt);
        publishDownstream(deviceId, payload, records, recordedAt);
        return records;
    }

    public Map<String, Object> latest(String deviceId) {
        Map<Object, Object> raw = redis.opsForHash().entries(RedisKeys.latest(deviceId));
        Map<String, Object> result = new LinkedHashMap<>();
        if (!raw.isEmpty()) {
            raw.forEach((k, v) -> {
                try {
                    result.put(k.toString(), mapper.readValue(v.toString(), new TypeReference<Map<String, Object>>() {}));
                } catch (Exception ignored) {
                    // skip malformed cache entry
                }
            });
            return result;
        }
        // Fallback to the latest persisted value per metric
        for (TelemetryRecord rec : telemetryRepository.findTop100ByOrderByRecordedAtDesc()) {
            if (rec.getDeviceId().equals(deviceId) && !result.containsKey(rec.getMetric())) {
                result.put(rec.getMetric(), Map.of("value", rec.getMetricValue(),
                        "unit", rec.getUnit() == null ? "" : rec.getUnit(),
                        "ts", rec.getRecordedAt().toString()));
            }
        }
        return result;
    }

    public List<TelemetryRecord> history(String deviceId, String metric,
                                         LocalDateTime from, LocalDateTime to, int limit) {
        List<TelemetryRecord> rows = metric == null || metric.isBlank()
                ? telemetryRepository.findByDeviceIdAndRecordedAtBetweenOrderByRecordedAtAsc(deviceId, from, to)
                : telemetryRepository.findByDeviceIdAndMetricAndRecordedAtBetweenOrderByRecordedAtAsc(
                        deviceId, metric, from, to);
        return rows.size() > limit ? rows.subList(rows.size() - limit, rows.size()) : rows;
    }

    public List<TelemetryRecordRepository.MetricAggregate> aggregate(int hours) {
        return telemetryRepository.aggregateSince(LocalDateTime.now().minusHours(hours));
    }

    private void updateRedisCache(String deviceId, TelemetryPayload payload,
                                  List<TelemetryRecord> records, LocalDateTime recordedAt) {
        String latestKey = RedisKeys.latest(deviceId);
        Map<String, String> fields = new HashMap<>();
        for (TelemetryRecord rec : records) {
            try {
                fields.put(rec.getMetric(), mapper.writeValueAsString(Map.of(
                        "value", rec.getMetricValue(),
                        "unit", rec.getUnit() == null ? "" : rec.getUnit(),
                        "ts", recordedAt.toString())));
            } catch (Exception ignored) {
                // skip
            }
        }
        redis.opsForHash().putAll(latestKey, fields);
        redis.expire(latestKey, Duration.ofHours(24));

        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("deviceId", deviceId);
            snapshot.put("timestamp", recordedAt.toString());
            snapshot.put("metrics", payload.getMetrics());
            String key = RedisKeys.history(deviceId);
            redis.opsForList().rightPush(key, mapper.writeValueAsString(snapshot));
            redis.opsForList().trim(key, -properties.getRedisHistoryLimit(), -1);
            redis.expire(key, Duration.ofHours(24));
        } catch (Exception ex) {
            log.debug("Redis history update skipped: {}", ex.getMessage());
        }
    }

    private void publishDownstream(String deviceId, TelemetryPayload payload,
                                   List<TelemetryRecord> records, LocalDateTime recordedAt) {
        try {
            Map<String, Object> normalized = new LinkedHashMap<>();
            normalized.put("deviceId", deviceId);
            normalized.put("timestamp", recordedAt.toString());
            normalized.put("metrics", payload.getMetrics());
            normalized.put("quality", payload.getQuality());
            String json = mapper.writeValueAsString(normalized);
            mqtt.publish(TopicNames.normalized(properties.getTopicPrefix()), json);
            events.publish("telemetry", normalized);
        } catch (Exception ex) {
            log.warn("Failed to broadcast telemetry for {}: {}", deviceId, ex.getMessage());
        }
    }

    public static LocalDateTime parseTimestamp(String raw) {
        if (raw == null || raw.isBlank()) return LocalDateTime.now();
        try {
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(raw)), ZoneOffset.UTC);
        } catch (NumberFormatException ignored) {
            // try ISO formats
        }
        try {
            return LocalDateTime.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // try offset datetime
        }
        try {
            return LocalDateTime.ofInstant(Instant.parse(raw), ZoneOffset.UTC);
        } catch (DateTimeParseException ex) {
            log.warn("Unparseable telemetry timestamp '{}', using server time", raw);
            return LocalDateTime.now();
        }
    }
}

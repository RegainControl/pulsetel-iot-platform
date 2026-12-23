package com.pulsetel.iot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsetel.iot.common.BusinessException;
import com.pulsetel.iot.config.IotProperties;
import com.pulsetel.iot.domain.dto.AlarmRuleRequest;
import com.pulsetel.iot.domain.entity.AlarmEvent;
import com.pulsetel.iot.domain.entity.AlarmRule;
import com.pulsetel.iot.domain.entity.Device;
import com.pulsetel.iot.domain.enums.AlarmStatus;
import com.pulsetel.iot.mqtt.MqttGateway;
import com.pulsetel.iot.mqtt.TopicNames;
import com.pulsetel.iot.repository.AlarmEventRepository;
import com.pulsetel.iot.repository.AlarmRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {
    private final AlarmRuleRepository ruleRepository;
    private final AlarmEventRepository eventRepository;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final MqttGateway mqtt;
    private final RealtimeEventService events;
    private final IotProperties properties;

    public List<AlarmRule> listRules() {
        return ruleRepository.findAll();
    }

    @Transactional
    public AlarmRule createRule(AlarmRuleRequest request) {
        AlarmRule rule = AlarmRule.builder()
                .name(request.getName())
                .deviceType(request.getDeviceType())
                .metric(request.getMetric())
                .operator(request.getOperator())
                .threshold(request.getThreshold())
                .severity(request.getSeverity())
                .cooldownSeconds(request.getCooldownSeconds() == null ? 300 : request.getCooldownSeconds())
                .enabled(request.getEnabled() == null ? true : request.getEnabled())
                .description(request.getDescription())
                .build();
        AlarmRule saved = ruleRepository.save(rule);
        invalidateRuleCache();
        return saved;
    }

    @Transactional
    public void deleteRule(Long id) {
        ruleRepository.deleteById(id);
        invalidateRuleCache();
    }

    @Transactional
    public AlarmRule toggleRule(Long id, boolean enabled) {
        AlarmRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Alarm rule not found: " + id));
        rule.setEnabled(enabled);
        invalidateRuleCache();
        return rule;
    }

    public List<AlarmEvent> listEvents(AlarmStatus status) {
        return status == null ? eventRepository.findTop100ByOrderByTriggeredAtDesc()
                : eventRepository.findByStatusOrderByTriggeredAtDesc(status);
    }

    @Transactional
    public AlarmEvent acknowledge(Long id, String username) {
        AlarmEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Alarm not found: " + id));
        if (event.getStatus() != AlarmStatus.ACTIVE) {
            throw new BusinessException(409, "Alarm is already " + event.getStatus());
        }
        event.setStatus(AlarmStatus.ACKNOWLEDGED);
        event.setAcknowledgedBy(username);
        event.setAcknowledgedAt(LocalDateTime.now());
        AlarmEvent saved = eventRepository.save(event);
        events.publish("alarm", Map.of("action", "acknowledged", "id", id));
        return saved;
    }

    @Transactional
    public AlarmEvent resolve(Long id) {
        AlarmEvent event = eventRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "Alarm not found: " + id));
        if (event.getStatus() == AlarmStatus.RESOLVED) {
            throw new BusinessException(409, "Alarm is already resolved");
        }
        event.setStatus(AlarmStatus.RESOLVED);
        event.setResolvedAt(LocalDateTime.now());
        AlarmEvent saved = eventRepository.save(event);
        events.publish("alarm", Map.of("action", "resolved", "id", id));
        return saved;
    }

    /** Evaluates all enabled rules against one telemetry sample, respecting per-rule cooldowns in Redis. */
    @Transactional
    public void evaluate(Device device, Map<String, Double> metrics, LocalDateTime occurredAt) {
        for (AlarmRuleEvaluator.Match match : AlarmRuleEvaluator.evaluate(cachedRules(),
                device.getDeviceType(), metrics)) {
            AlarmRule rule = match.rule();
            String cooldownKey = RedisKeys.alarmCooldown(device.getDeviceId(), rule.getId(), rule.getMetric());
            Boolean acquired = redis.opsForValue().setIfAbsent(cooldownKey, "1",
                    Duration.ofSeconds(Math.max(1, rule.getCooldownSeconds())));
            if (!Boolean.TRUE.equals(acquired)) continue;

            AlarmEvent alarm = AlarmEvent.builder()
                    .ruleId(rule.getId())
                    .ruleName(rule.getName())
                    .deviceId(device.getDeviceId())
                    .metric(rule.getMetric())
                    .observedValue(match.observedValue())
                    .threshold(rule.getThreshold())
                    .severity(rule.getSeverity())
                    .status(AlarmStatus.ACTIVE)
                    .message(String.format("%s on %s: %s=%.2f %s %.2f [%s]",
                            rule.getName(), device.getDeviceId(), rule.getMetric(),
                            match.observedValue(), rule.getOperator(), rule.getThreshold(),
                            rule.getSeverity()))
                    .triggeredAt(occurredAt)
                    .build();
            AlarmEvent saved = eventRepository.save(alarm);
            try {
                mqtt.publish(TopicNames.alarms(properties.getTopicPrefix()), mapper.writeValueAsString(saved));
            } catch (Exception ex) {
                log.warn("Failed to publish alarm {} to MQTT: {}", saved.getId(), ex.getMessage());
            }
            events.publish("alarm", saved);
            log.info("Alarm {} [{}] triggered for {} metric={} value={}",
                    saved.getId(), saved.getSeverity(), saved.getDeviceId(),
                    saved.getMetric(), saved.getObservedValue());
        }
    }

    private List<AlarmRule> cachedRules() {
        try {
            String cached = redis.opsForValue().get(RedisKeys.ALARM_RULES_CACHE);
            if (cached != null) {
                return mapper.readValue(cached, new TypeReference<List<AlarmRule>>() {});
            }
            List<AlarmRule> rules = ruleRepository.findAllByEnabledTrue();
            redis.opsForValue().set(RedisKeys.ALARM_RULES_CACHE, mapper.writeValueAsString(rules),
                    Duration.ofSeconds(60));
            return rules;
        } catch (Exception ex) {
            log.warn("Rule cache unavailable, reading database directly: {}", ex.getMessage());
            return ruleRepository.findAllByEnabledTrue();
        }
    }

    private void invalidateRuleCache() {
        redis.delete(RedisKeys.ALARM_RULES_CACHE);
    }
}

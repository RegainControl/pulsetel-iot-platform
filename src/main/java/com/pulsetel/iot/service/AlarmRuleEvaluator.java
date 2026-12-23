package com.pulsetel.iot.service;

import com.pulsetel.iot.domain.entity.AlarmRule;
import com.pulsetel.iot.domain.enums.DeviceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pure threshold evaluation logic, kept framework-free for unit testing. */
public final class AlarmRuleEvaluator {

    private AlarmRuleEvaluator() {}

    public record Match(AlarmRule rule, double observedValue) {}

    public static List<Match> evaluate(List<AlarmRule> rules, DeviceType deviceType,
                                       Map<String, Double> metrics) {
        List<Match> matches = new ArrayList<>();
        for (AlarmRule rule : rules) {
            if (!Boolean.TRUE.equals(rule.getEnabled())) continue;
            if (rule.getDeviceType() != null && !"ALL".equalsIgnoreCase(rule.getDeviceType())
                    && !rule.getDeviceType().equals(deviceType.name())) continue;
            Double observed = metrics.get(rule.getMetric());
            if (observed == null || observed.isNaN()) continue;
            if (rule.getOperator().evaluate(observed, rule.getThreshold())) {
                matches.add(new Match(rule, observed));
            }
        }
        return matches;
    }
}

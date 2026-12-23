package com.pulsetel.iot;

import com.pulsetel.iot.domain.entity.AlarmRule;
import com.pulsetel.iot.domain.enums.AlarmSeverity;
import com.pulsetel.iot.domain.enums.DeviceType;
import com.pulsetel.iot.domain.enums.RuleOperator;
import com.pulsetel.iot.service.AlarmRuleEvaluator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AlarmRuleEvaluatorTest {

    private AlarmRule rule(String deviceType, String metric, RuleOperator op,
                           double threshold, boolean enabled) {
        return AlarmRule.builder()
                .name("test-rule").deviceType(deviceType).metric(metric)
                .operator(op).threshold(threshold).severity(AlarmSeverity.CRITICAL)
                .enabled(enabled).cooldownSeconds(60).build();
    }

    @Test
    void matchesThresholdBreachAndRespectsDeviceType() {
        var rules = List.of(
                rule(null, "temperature", RuleOperator.GT, 65.0, true),
                rule("METER", "voltage", RuleOperator.GT, 245.0, true),
                rule(null, "signal_dbm", RuleOperator.LT, -100.0, true));
        var matches = AlarmRuleEvaluator.evaluate(rules, DeviceType.GATEWAY,
                Map.of("temperature", 72.5, "voltage", 250.0, "signal_dbm", -85.0));
        assertEquals(1, matches.size());
        assertEquals("temperature", matches.get(0).rule().getMetric());
        assertEquals(72.5, matches.get(0).observedValue());
    }

    @Test
    void skipsDisabledRulesAndMissingMetrics() {
        var rules = List.of(
                rule(null, "temperature", RuleOperator.GT, 65.0, false),
                rule(null, "packet_loss", RuleOperator.GTE, 5.0, true));
        assertTrue(AlarmRuleEvaluator.evaluate(rules, DeviceType.CPE, Map.of("temperature", 99.0)).isEmpty());
        assertEquals(1, AlarmRuleEvaluator.evaluate(rules, DeviceType.CPE,
                Map.of("packet_loss", 5.0)).size());
    }

    @Test
    void allOperatorsBehaveCorrectly() {
        assertTrue(RuleOperator.GT.evaluate(6.0, 5.0));
        assertFalse(RuleOperator.GT.evaluate(5.0, 5.0));
        assertTrue(RuleOperator.GTE.evaluate(5.0, 5.0));
        assertTrue(RuleOperator.LT.evaluate(-101.0, -100.0));
        assertTrue(RuleOperator.LTE.evaluate(5.0, 5.0));
        assertTrue(RuleOperator.EQ.evaluate(5.0, 5.0));
    }
}

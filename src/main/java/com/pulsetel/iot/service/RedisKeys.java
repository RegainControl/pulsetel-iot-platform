package com.pulsetel.iot.service;

/** Central registry of Redis key patterns used across the platform. */
public final class RedisKeys {
    public static final String EVENTS_CHANNEL = "iot:events";
    public static final String ALARM_RULES_CACHE = "iot:alarm:rules";

    private RedisKeys() {}

    public static String presence(String deviceId) {
        return "iot:device:presence:" + deviceId;
    }

    public static String latest(String deviceId) {
        return "iot:telemetry:latest:" + deviceId;
    }

    public static String history(String deviceId) {
        return "iot:telemetry:history:" + deviceId;
    }

    public static String alarmCooldown(String deviceId, long ruleId, String metric) {
        return "iot:alarm:cooldown:" + deviceId + ":" + ruleId + ":" + metric;
    }

    public static String commandDedup(String deviceId, String commandType, String payloadHash) {
        return "iot:command:dedup:" + deviceId + ":" + commandType + ":" + payloadHash;
    }
}

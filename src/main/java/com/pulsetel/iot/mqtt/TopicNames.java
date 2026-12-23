package com.pulsetel.iot.mqtt;

/** MQTT topic contract shared by devices, backend and downstream consumers. */
public final class TopicNames {
    public static final String TELEMETRY = "telemetry";
    public static final String STATUS = "status";
    public static final String COMMAND = "command";
    public static final String COMMAND_ACK = "command/ack";
    public static final String ALARMS = "alarms";
    // Must NOT end with "/telemetry" (or match prefix/+/telemetry), otherwise the backend
    // receives its own normalized broadcasts as inbound device telemetry.
    public static final String NORMALIZED = "events/normalized";

    private TopicNames() {}

    public static String telemetry(String prefix, String deviceId) {
        return prefix + "/" + deviceId + "/" + TELEMETRY;
    }

    public static String status(String prefix, String deviceId) {
        return prefix + "/" + deviceId + "/" + STATUS;
    }

    public static String command(String prefix, String deviceId) {
        return prefix + "/" + deviceId + "/" + COMMAND;
    }

    public static String commandAck(String prefix, String deviceId) {
        return prefix + "/" + deviceId + "/" + COMMAND_ACK;
    }

    public static String alarms(String prefix) {
        return prefix + "/" + ALARMS;
    }

    public static String normalized(String prefix) {
        return prefix + "/" + NORMALIZED;
    }

    public static String deviceIdFromTopic(String prefix, String topic) {
        String base = prefix + "/";
        if (!topic.startsWith(base)) return null;
        String rest = topic.substring(base.length());
        int idx = rest.indexOf('/');
        return idx > 0 ? rest.substring(0, idx) : null;
    }
}

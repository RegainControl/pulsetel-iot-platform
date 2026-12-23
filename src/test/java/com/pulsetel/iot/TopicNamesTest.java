package com.pulsetel.iot;

import com.pulsetel.iot.mqtt.TopicNames;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TopicNamesTest {
    @Test
    void buildsAndParsesDeviceTopics() {
        String prefix = "iot/v1";
        assertEquals("iot/v1/GW-SH-001/telemetry", TopicNames.telemetry(prefix, "GW-SH-001"));
        assertEquals("iot/v1/GW-SH-001/command/ack", TopicNames.commandAck(prefix, "GW-SH-001"));
        assertEquals("GW-SH-001", TopicNames.deviceIdFromTopic(prefix,
                "iot/v1/GW-SH-001/telemetry"));
        assertEquals("GW-SH-001", TopicNames.deviceIdFromTopic(prefix,
                "iot/v1/GW-SH-001/command/ack"));
        assertNull(TopicNames.deviceIdFromTopic(prefix, "other/prefix/telemetry"));
    }

    @Test
    void normalizedTopicDoesNotMatchInboundDeviceSubscription() {
        String normalized = TopicNames.normalized("iot/v1");
        assertEquals("iot/v1/events/normalized", normalized);
        assertFalse(normalized.matches("iot/v1/[^/]+/telemetry"),
                "Normalized output must not loop back into device telemetry ingestion");
    }
}

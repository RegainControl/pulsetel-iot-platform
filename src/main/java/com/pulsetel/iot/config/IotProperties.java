package com.pulsetel.iot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iot")
public class IotProperties {
    private String topicPrefix = "iot/v1";
    private int deviceTimeoutSeconds = 120;
    private int redisHistoryLimit = 100;
    private EmbeddedMqtt embeddedMqtt = new EmbeddedMqtt();
    private Mqtt mqtt = new Mqtt();
    private Simulator simulator = new Simulator();
    private Security security = new Security();

    @Data
    public static class EmbeddedMqtt {
        private boolean enabled = false;
        private int port = 1883;
    }

    @Data
    public static class Mqtt {
        private String brokerUrl = "tcp://localhost:1883";
        private String clientId = "pulsetel-backend";
        private String username = "";
        private String password = "";
        private int qos = 1;
        private boolean cleanSession = true;
        private int connectionTimeoutSeconds = 10;
        private int keepAliveSeconds = 30;
    }

    @Data
    public static class Simulator {
        private boolean enabled = false;
        private long intervalMs = 5000;
        private boolean autoAckCommands = true;
    }

    @Data
    public static class Security {
        private boolean apiAuthEnabled = true;
        private String demoUsername = "admin";
        private String demoPassword = "";
    }
}

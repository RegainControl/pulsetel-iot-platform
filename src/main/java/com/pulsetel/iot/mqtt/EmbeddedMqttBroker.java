package com.pulsetel.iot.mqtt;

import com.pulsetel.iot.config.IotProperties;
import io.moquette.broker.Server;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Optional in-process MQTT 3.1.1 broker so the local demo needs no external installation. */
@Slf4j
@Component("embeddedMqttBroker")
@DependsOn("redisConnectionFactory")
@ConditionalOnProperty(prefix = "iot.embedded-mqtt", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class EmbeddedMqttBroker {
    private final IotProperties properties;
    private Server server;

    @PostConstruct
    public void start() {
        int port = properties.getEmbeddedMqtt().getPort();
        if (isPortInUse(port)) {
            log.warn("Port {} already in use; skipping embedded MQTT broker and reusing the existing broker at {}. " +
                            "To run an independent embedded broker, change iot.embedded-mqtt.port and iot.mqtt.broker-url.",
                    port, properties.getMqtt().getBrokerUrl());
            return;
        }
        try {
            server = new Server().withConfig()
                    .host("0.0.0.0")
                    .port(port)
                    .allowAnonymous()
                    .disablePersistence()
                    .disableTelemetry()
                    .startServer();
            log.info("Embedded MQTT broker (Moquette) listening on 0.0.0.0:{}", port);
        } catch (Exception ex) {
            log.warn("Failed to start embedded MQTT broker on port {}: {}. " +
                            "Continuing with external broker at {}",
                    port, ex.getMessage(), properties.getMqtt().getBrokerUrl());
        }
    }

    private boolean isPortInUse(int port) {
        try (Socket probe = new Socket()) {
            probe.connect(new InetSocketAddress("127.0.0.1", port), 300);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.stopServer();
            log.info("Embedded MQTT broker stopped");
        }
    }
}

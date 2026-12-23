package com.pulsetel.iot.mqtt;

import com.pulsetel.iot.config.IotProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.*;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Slf4j
@Component
@DependsOn({"embeddedMqttBroker", "redisConnectionFactory"})
@RequiredArgsConstructor
public class MqttGateway {
    private final IotProperties properties;
    private MqttAsyncClient client;

    @PostConstruct
    public void connect() {
        IotProperties.Mqtt cfg = properties.getMqtt();
        String clientId = cfg.getClientId() + "-" + UUID.randomUUID().toString().substring(0, 6);
        try {
            client = new MqttAsyncClient(cfg.getBrokerUrl(), clientId, new MemoryPersistence());
            MqttConnectOptions options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            options.setCleanSession(cfg.isCleanSession());
            options.setConnectionTimeout(cfg.getConnectionTimeoutSeconds());
            options.setKeepAliveInterval(cfg.getKeepAliveSeconds());
            options.setMaxInflight(100);
            if (!cfg.getUsername().isBlank()) {
                options.setUserName(cfg.getUsername());
                options.setPassword(cfg.getPassword().toCharArray());
            }
            client.connect(options);
            log.info("MQTT backend client connected to {}", cfg.getBrokerUrl());
        } catch (MqttException ex) {
            log.warn("MQTT broker {} unavailable at startup ({}); will retry on operations",
                    cfg.getBrokerUrl(), ex.getMessage());
        }
    }

    @PreDestroy
    public void disconnect() {
        if (client != null) {
            try {
                client.disconnect();
                client.close();
            } catch (MqttException ignored) {
                // shutdown best effort
            }
        }
    }

    public void subscribe(String topicFilter, IMqttMessageListener listener) {
        ensureConnected();
        try {
            client.subscribe(topicFilter, properties.getMqtt().getQos(), listener);
            log.info("Subscribed to MQTT topic {}", topicFilter);
        } catch (MqttException ex) {
            throw new IllegalStateException("MQTT subscribe failed for " + topicFilter, ex);
        }
    }

    public void publish(String topic, String payload) {
        publish(topic, payload, properties.getMqtt().getQos(), false);
    }

    public void publish(String topic, String payload, int qos, boolean retained) {
        ensureConnected();
        try {
            MqttMessage message = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
            message.setQos(qos);
            message.setRetained(retained);
            // MqttAsyncClient.publish returns a delivery token without blocking Paho callback
            // threads on QoS 1 completion (which otherwise causes "Too many publishes in progress").
            client.publish(topic, message);
        } catch (MqttException ex) {
            throw new IllegalStateException("MQTT publish failed for " + topic + ": " + ex.getMessage(), ex);
        }
    }

    public boolean isConnected() {
        return client != null && client.isConnected();
    }

    private synchronized void ensureConnected() {
        if (client == null) {
            connect();
            return;
        }
        if (!client.isConnected()) {
            try {
                client.reconnect();
                log.info("MQTT client reconnected");
            } catch (MqttException ex) {
                log.warn("MQTT reconnect failed: {}", ex.getMessage());
            }
        }
    }
}

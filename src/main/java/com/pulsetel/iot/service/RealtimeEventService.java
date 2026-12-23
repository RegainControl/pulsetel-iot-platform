package com.pulsetel.iot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Redis pub/sub fan-out backed SSE stream, safe across multiple application instances. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimeEventService {
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final RedisMessageListenerContainer listenerContainer;
    private final CopyOnWriteArrayList<SseEmitter> subscribers = new CopyOnWriteArrayList<>();

    @PostConstruct
    public void init() {
        listenerContainer.addMessageListener((message, pattern) -> {
            String json = new String(message.getBody(), StandardCharsets.UTF_8);
            broadcast(json);
        }, new ChannelTopic(RedisKeys.EVENTS_CHANNEL));
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        subscribers.add(emitter);
        emitter.onCompletion(() -> subscribers.remove(emitter));
        emitter.onTimeout(() -> subscribers.remove(emitter));
        emitter.onError(e -> subscribers.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected")
                    .data(Map.of("message", "PulseTel realtime stream connected",
                            "timestamp", LocalDateTime.now().toString())));
        } catch (IOException ex) {
            subscribers.remove(emitter);
        }
        return emitter;
    }

    public void publish(String type, Object payload) {
        try {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("type", type);
            envelope.put("timestamp", LocalDateTime.now().toString());
            envelope.put("payload", payload);
            redis.convertAndSend(RedisKeys.EVENTS_CHANNEL, mapper.writeValueAsString(envelope));
        } catch (Exception ex) {
            log.warn("Failed to publish realtime event {}: {}", type, ex.getMessage());
        }
    }

    @Scheduled(fixedRate = 25000)
    public void keepAlive() {
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().comment("keepalive"));
            } catch (Exception ex) {
                subscribers.remove(emitter);
            }
        }
    }

    private void broadcast(String json) {
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("message").data(json));
            } catch (Exception ex) {
                subscribers.remove(emitter);
            }
        }
    }
}

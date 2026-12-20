package com.moa.backend.domain.meeting.service;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class MeetingEvents {

    private static final String PREFIX = "moa:chat:events:";
    private final Map<UUID, Set<SseEmitter>> rooms = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    @Bean
    RedisMessageListenerContainer meetingEventListener(RedisConnectionFactory connection) {
        RedisMessageListenerContainer listener = new RedisMessageListenerContainer();
        listener.setConnectionFactory(connection);

        listener.addMessageListener((message, pattern) -> {
            String channel = redis.getStringSerializer().deserialize(message.getChannel());
            UUID meeting = UUID.fromString(channel.substring(PREFIX.length()));
            JsonNode event = json.readTree(message.getBody());

            for (SseEmitter emitter : rooms.getOrDefault(meeting, Set.of())) {
                try {
                    emitter.send(SseEmitter.event().name(event.path("type").asString()).data(event.path("data")));
                } catch (IOException | IllegalStateException disconnected) {
                    remove(meeting, emitter);
                }
            }
        }, new PatternTopic(PREFIX + "*"));
        return listener;
    }

    public SseEmitter subscribe(UUID meeting) throws IOException {
        SseEmitter emitter = new SseEmitter(300_000L);

        rooms.compute(meeting, (id, current) -> {
            Set<SseEmitter> room = current == null ? ConcurrentHashMap.newKeySet() : current;
            room.add(emitter);
            return room;
        });

        emitter.onCompletion(() -> remove(meeting, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> remove(meeting, emitter));

        try {
            emitter.send(SseEmitter.event().name("READY").data(Map.of("meetingId", meeting)));
        } catch (IOException | IllegalStateException failure) {
            remove(meeting, emitter);
            throw failure;
        }

        return emitter;
    }

    private void remove(UUID meeting, SseEmitter emitter) {
        rooms.computeIfPresent(meeting, (id, room) -> {
            room.remove(emitter);
            return room.isEmpty() ? null : room;
        });
    }

    public void publish(UUID meeting, String type, Object data) {
        redis.convertAndSend(PREFIX + meeting, json.writeValueAsString(Map.of("type", type, "data", data)));
    }
}

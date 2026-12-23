package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class MeetingEvents {

    private static final String PREFIX = "moa:chat:events:";
    private static final long SUBSCRIPTION_TIMEOUT_MILLIS = Duration.ofMinutes(30).toMillis();
    private static final long HEARTBEAT_INTERVAL_MILLIS = 15_000L;
    private final ParticipantRepository participantRepository;
    private final Map<UUID, Map<SseEmitter, Long>> rooms = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    @Bean
    RedisMessageListenerContainer meetingEventListener(RedisConnectionFactory connection) {
        RedisMessageListenerContainer listener = new RedisMessageListenerContainer();
        listener.setConnectionFactory(connection);

        listener.addMessageListener((message, pattern) -> {
            String channel = redis.getStringSerializer().deserialize(message.getChannel());
            UUID meeting = UUID.fromString(channel.substring(PREFIX.length()));
            deliverEvent(meeting, json.readTree(message.getBody()));
        }, new PatternTopic(PREFIX + "*"));
        return listener;
    }

    private void deliverEvent(UUID meetingId, JsonNode event) {
        Map<SseEmitter, Long> subscribers = rooms.get(meetingId);
        if (subscribers == null) {
            return;
        }

        // 구독 중 프로젝트에서 제외된 사용자에게 이후 회의 내용이 전달되지 않도록 한다.
        Map<SseEmitter, Long> recipients = Map.copyOf(subscribers);
        Set<Long> activeUserIds = participantRepository.findActiveUserIds(meetingId);
        for (Map.Entry<SseEmitter, Long> recipient : recipients.entrySet()) {
            SseEmitter emitter = recipient.getKey();
            if (!activeUserIds.contains(recipient.getValue())) {
                remove(meetingId, emitter);
                emitter.complete();
                continue;
            }

            try {
                emitter.send(SseEmitter.event().name(event.path("type").asString()).data(event.path("data")));
            } catch (IOException | IllegalStateException disconnected) {
                remove(meetingId, emitter);
            }
        }
    }

    public SseEmitter subscribe(UUID meeting, Long userId) throws IOException {
        SseEmitter emitter = new SseEmitter(SUBSCRIPTION_TIMEOUT_MILLIS);

        rooms.compute(meeting, (meetingId, current) -> {
            Map<SseEmitter, Long> room = current == null ? new ConcurrentHashMap<>() : current;
            room.put(emitter, userId);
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

    /**
     * 프록시(Vite, ngrok 등)를 거치면 서버가 구독을 끝내도 클라이언트가 모를 수 있다.
     * 주기적으로 주석을 보내, 이것이 끊기면 클라이언트가 다시 연결하게 한다. 보내지 못한 구독은 정리한다.
     */
    @Scheduled(fixedDelay = HEARTBEAT_INTERVAL_MILLIS)
    public void sendHeartbeats() {
        rooms.forEach((meetingId, room) -> room.keySet().forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException disconnected) {
                remove(meetingId, emitter);
            }
        }));
    }

    int subscriberCount(UUID meeting) {
        Map<SseEmitter, Long> room = rooms.get(meeting);
        return room == null ? 0 : room.size();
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

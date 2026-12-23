package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class MeetingEventsHeartbeatTest {

    private final MeetingEvents events = new MeetingEvents(
            mock(ParticipantRepository.class), mock(StringRedisTemplate.class), JsonMapper.builder().build());

    @Test
    void heartbeatKeepsOpenSubscriptionsAndDropsClosedOnes() throws Exception {
        UUID meetingId = UUID.randomUUID();
        events.subscribe(meetingId, 1L);
        SseEmitter closed = events.subscribe(meetingId, 2L);
        assertEquals(2, events.subscriberCount(meetingId));

        // 연결이 끝난 구독은 heartbeat 를 보내지 못하므로 정리된다
        closed.complete();
        events.sendHeartbeats();
        assertEquals(1, events.subscriberCount(meetingId));

        events.sendHeartbeats();
        assertEquals(1, events.subscriberCount(meetingId));
    }
}

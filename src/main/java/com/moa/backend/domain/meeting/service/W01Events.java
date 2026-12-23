package com.moa.backend.domain.meeting.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * W01 공통 봉투({type, meetingId, eventSequence, occurredAt, payload})로 회의 SSE 이벤트를 보낸다.
 * 바뀐 내용이 저장된 뒤 보내도록 트랜잭션 커밋 뒤에 보낸다.
 */
@Component
@RequiredArgsConstructor
public class W01Events {

    private final MeetingEvents meetingEvents;

    public void publish(UUID meetingId, String type, Map<String, Object> payload) {
        Instant now = Instant.now();
        // eventSequence 는 W01 공통 필드다. 아직 회의별 순번이 없어 발생 시각(마이크로초)을 쓴다.
        long micros = now.getEpochSecond() * 1_000_000L + now.getNano() / 1_000;
        Map<String, Object> event = Map.of(
                "type", type,
                "meetingId", meetingId.toString(),
                "eventSequence", Long.toString(micros),
                "occurredAt", now.toString(),
                "payload", payload);
        afterCommit(() -> meetingEvents.publish(meetingId, type, event));
    }

    public static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}

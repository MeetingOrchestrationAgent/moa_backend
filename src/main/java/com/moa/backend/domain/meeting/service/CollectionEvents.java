package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 수집 상태가 바뀌면 W01 COLLECTION_STATUS_CHANGED 이벤트를 회의 SSE 로 보낸다.
 * 바뀐 내용이 저장된 뒤 보내도록 트랜잭션 커밋 뒤에 보낸다.
 */
@Component
@RequiredArgsConstructor
public class CollectionEvents {

    static final String TYPE = "COLLECTION_STATUS_CHANGED";
    private final MeetingEvents meetingEvents;

    public void changed(UUID meetingId, VoiceCollectionStatus status, boolean consentSatisfied, String reasonCode) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("collectionStatus", status);
        payload.put("consentSatisfied", consentSatisfied);
        if (reasonCode != null) {
            payload.put("reasonCode", reasonCode);
        }
        Instant now = Instant.now();
        // eventSequence 는 W01 공통 필드다. 아직 회의별 순번이 없어 발생 시각(마이크로초)을 쓴다.
        long micros = now.getEpochSecond() * 1_000_000L + now.getNano() / 1_000;
        Map<String, Object> event = Map.of(
                "type", TYPE,
                "meetingId", meetingId.toString(),
                "eventSequence", Long.toString(micros),
                "occurredAt", now.toString(),
                "payload", payload);
        afterCommit(() -> meetingEvents.publish(meetingId, TYPE, event));
    }

    private void afterCommit(Runnable send) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send.run();
            }
        });
    }
}

package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 수집 상태가 바뀌면 W01 COLLECTION_STATUS_CHANGED 이벤트를 회의 SSE 로 보낸다. */
@Component
@RequiredArgsConstructor
public class CollectionEvents {

    static final String TYPE = "COLLECTION_STATUS_CHANGED";
    private final W01Events events;

    public void changed(UUID meetingId, VoiceCollectionStatus status, boolean consentSatisfied, String reasonCode) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("collectionStatus", status);
        payload.put("consentSatisfied", consentSatisfied);
        if (reasonCode != null) {
            payload.put("reasonCode", reasonCode);
        }
        events.publish(meetingId, TYPE, payload);
    }
}

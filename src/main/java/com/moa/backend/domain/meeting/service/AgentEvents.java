package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** W01 AGENT_STATUS_CHANGED, MEETING_STATUS_CHANGED 이벤트 */
@Component
@RequiredArgsConstructor
public class AgentEvents {

    private final W01Events events;

    public void statusChanged(UUID meetingId, AgentStatus status, String reasonCode) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("agentStatus", status);
        payload.put("reasonCode", reasonCode);
        events.publish(meetingId, "AGENT_STATUS_CHANGED", payload);
    }

    public void meetingStatusChanged(Meeting meeting) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("meetingStatus", meeting.getMeetingStatus());
        payload.put("startedAt", meeting.getStartedAt());
        payload.put("endedAt", meeting.getEndedAt());
        payload.put("rawTranscriptDeleteAt", meeting.getRawTranscriptDeleteAt());
        events.publish(meeting.getMeetingId(), "MEETING_STATUS_CHANGED", payload);
    }
}

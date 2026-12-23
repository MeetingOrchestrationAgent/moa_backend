package com.moa.backend.domain.meeting.dto;

import tools.jackson.databind.JsonNode;

/** M02. 봇 → 백엔드 보고. type: AGENT_STATUS_CHANGED, WEBEX_MEETING_ENDED, TRANSCRIPT_SEGMENT */
public record AgentEventRequest(String eventId, String agentConnectionId, String type, String occurredAt, JsonNode payload) {
}

package com.moa.backend.domain.meeting.dto;

/** M02. disposition: APPLIED(반영), DUPLICATE(이미 받은 eventId), IGNORED(지난 연결의 보고 등 반영하지 않음) */
public record AgentEventResponse(String eventId, String disposition) {
}

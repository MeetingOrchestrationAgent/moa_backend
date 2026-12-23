package com.moa.backend.domain.meeting.dto;

import tools.jackson.databind.JsonNode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * M02. 봇이 회의에서 발생한 일을 백엔드에 보고한다.
 *
 * AGENT_STATUS_CHANGED: 봇의 연결 상태를 저장하고 SSE로 알린다.
 * WEBEX_MEETING_ENDED: Webex 회의 종료를 반영하고 SSE로 알린다.
 * TRANSCRIPT_SEGMENT: 전사 구간을 저장하고 TRANSCRIPT_FINAL SSE로 알린다.
 *
 * 전사는 현재 봇 연결의 진행 중인 회의에서 수집 상태가 COLLECTING일 때 저장한다.
 */
@Getter
@RequiredArgsConstructor
public final class AgentEventRequest {

    private final String eventId;
    private final String agentConnectionId;
    private final String type;
    private final Long processingEpoch;
    private final String occurredAt;
    private final JsonNode payload;
}

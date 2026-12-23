package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.meeting.enums.AgentStatus;

import java.util.UUID;

/** A04. 입장 명령을 새로 보냈으면 CONNECTING, 이미 입장 중이거나 연결돼 있으면 그 상태 */
public record AgentJoinResponse(UUID meetingId, AgentStatus agentStatus) {
}

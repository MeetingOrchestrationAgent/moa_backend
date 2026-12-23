package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.AgentEventRequest;
import com.moa.backend.domain.meeting.dto.AgentEventResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

@Tag(name = "에이전트 내부 연동 (Agent Internal)")
public interface AgentEventApi {

    @Operation(
            summary = "회의 봇 보고 수신 (M02)",
            description = """
                    회의 봇만 호출합니다. `Authorization: Bearer {moa.agent.service-token}` 으로 인증합니다.
                    - 같은 `eventId` 는 한 번만 반영합니다 (`DUPLICATE`).
                    - 지금 봇 연결(A04 가 만든 `agentConnectionId`)이 아닌 보고는 반영하지 않습니다 (`IGNORED`).
                    - `AGENT_STATUS_CHANGED`: AI 상태를 저장하고 SSE 로 알립니다. `DISCONNECTED`·`FAILED` 면 수집을 멈춥니다.
                    - `WEBEX_MEETING_ENDED`: 회의를 종료하고 SSE `MEETING_STATUS_CHANGED` 로 알립니다.
                    - `TRANSCRIPT_SEGMENT`: 아직 반영하지 않습니다 (`IGNORED`).
                    """
    )
    @ApiResponse(responseCode = "200", description = "처리 결과 disposition: APPLIED, DUPLICATE, IGNORED", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "eventId·type 누락, 알 수 없는 type, 잘못된 agentStatus")
    @ApiResponse(responseCode = "401", description = "내부 서비스 토큰 오류")
    @ApiResponse(responseCode = "404", description = "회의 없음")
    AgentEventResponse receiveEvent(UUID meetingId, @Parameter(hidden = true) String authorization, AgentEventRequest event);
}

package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.AgentJoinResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 (Meeting)")
public interface MeetingAgentApi {

    @Operation(
            summary = "AI 입장 (A04)",
            description = """
                    회의 관리자(`HOST`, `ADMIN`)만 호출합니다. 봇에 입장 명령(M01 `JOIN`)을 보내고 `202` 와 `CONNECTING` 을 돌려줍니다.
                    이미 입장 중이거나 연결돼 있으면(`CONNECTING`, `LOBBY`, `CONNECTED`, `RECONNECTING`) 명령 없이 `200` 과 지금 상태를 돌려줍니다.
                    봇이 들어갈 회의 주소는 등록 때 받은 `webexJoinUrl` 을 쓰고, 없으면 요청자의 Webex 토큰으로 조회해 저장합니다.
                    이후 상태는 회의 SSE 의 `AGENT_STATUS_CHANGED` 이벤트로 알립니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "이미 입장 중이거나 연결됨", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "202", description = "입장 명령 전송")
    @ApiResponse(responseCode = "403", description = "회의 관리자가 아님")
    @ApiResponse(responseCode = "409", description = "MEETING_ALREADY_ENDED, WEBEX_REAUTH_REQUIRED(다시 로그인), WEBEX_JOIN_URL_UNAVAILABLE(회의 주소를 읽을 수 없음), AGENT_JOIN_REJECTED")
    @ApiResponse(responseCode = "503", description = "BOT_UNAVAILABLE: 봇 서비스에 연결할 수 없음")
    ResponseEntity<AgentJoinResponse> joinAgent(UUID meetingId, @Parameter(hidden = true) Long userId);
}

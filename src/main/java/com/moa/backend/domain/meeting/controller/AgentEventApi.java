package com.moa.backend.domain.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "에이전트 내부 연동 (Agent Internal)")
public interface AgentEventApi {

    @Operation(
            summary = "회의 에이전트 이벤트 수신",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> receiveEvent(UUID meetingId);
}

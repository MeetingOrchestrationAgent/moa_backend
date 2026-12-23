package com.moa.backend.domain.summary.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.moa.backend.domain.summary.dto.MeetingSummaryResponse;
import io.swagger.v3.oas.annotations.Parameter;

import java.util.UUID;

@Tag(name = "회의 요약 (Meeting Summary)")
public interface MeetingSummaryApi {

    @Operation(
            summary = "회의 요약 조회",
            description = "회의 참가자에게 종료 후 생성된 요약과 생성 상태를 반환합니다."
    )

    @ApiResponse(responseCode = "200", description = "요약 및 생성 상태")
    @ApiResponse(responseCode = "403", description = "회의 참가자가 아님")
    MeetingSummaryResponse getSummary(UUID meetingId, @Parameter(hidden = true) Long userId);
}

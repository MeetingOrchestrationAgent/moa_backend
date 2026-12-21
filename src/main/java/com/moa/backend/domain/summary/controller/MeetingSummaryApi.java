package com.moa.backend.domain.summary.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 요약 (Meeting Summary)")
public interface MeetingSummaryApi {

    @Operation(
            summary = "회의 요약 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> getSummary(UUID meetingId);
}

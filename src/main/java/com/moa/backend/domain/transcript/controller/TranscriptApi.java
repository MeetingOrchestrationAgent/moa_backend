package com.moa.backend.domain.transcript.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 전사 (Transcript)")
public interface TranscriptApi {

    @Operation(
            summary = "회의 발언 기록 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> listSegments(UUID meetingId,
                                      @Parameter(description = "이 번호 다음 발언부터 조회합니다.") int afterSeq, int size);
}

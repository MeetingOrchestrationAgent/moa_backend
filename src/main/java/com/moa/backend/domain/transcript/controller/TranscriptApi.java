package com.moa.backend.domain.transcript.controller;

import com.moa.backend.domain.transcript.dto.TranscriptSegmentListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

@Tag(name = "회의 전사 (Transcript)")
public interface TranscriptApi {

    @Operation(
            summary = "회의 발언 기록 조회",
            description = "발화 시작 시각순으로 조회하고 nextCursor로 다음 페이지를 읽습니다. 재연결 복구는 afterSeq와 nextAfterSeq를 사용합니다."
    )
    @ApiResponse(responseCode = "200", description = "전사 목록 조회 성공", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "잘못된 커서 또는 페이지 크기")
    @ApiResponse(responseCode = "403", description = "회의 전사 열람 권한 없음")
    TranscriptSegmentListResponse listSegments(UUID meetingId, @Parameter(hidden = true) Long userId,
            @Parameter(description = "발화 시각순 다음 페이지 커서") String cursor,
            @Parameter(description = "재연결 시 마지막으로 읽은 저장 순번") Integer afterSeq,
            @Parameter(description = "페이지 크기. 기본값은 20이며 최대 200입니다.") int size);
}

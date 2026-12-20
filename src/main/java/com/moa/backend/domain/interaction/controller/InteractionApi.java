package com.moa.backend.domain.interaction.controller;

import com.moa.backend.domain.interaction.dto.QuestionRequest;
import com.moa.backend.domain.interaction.dto.InteractionResponse;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.service.InteractionQueryService;
import com.moa.backend.global.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;

@Tag(name = "회의 대화 (Interaction)")
public interface InteractionApi {

    @Operation(
            summary = "AI 질문 접수",
            description = """
                회의 참가자의 질문을 저장한 뒤 AI 답변을 비동기로 생성합니다.

                - 접수 응답: `202 Accepted`, 초기 상태 `PROCESSING`
                - 답변 수신: `GET /api/v1/meetings/{meetingId}/events`
                """
    )
    @ApiResponse(responseCode = "202", description = "질문 접수", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "질문 형식이 올바르지 않습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))
    )
    @ApiResponse(
            responseCode = "403",
            description = "회의에 참여한 회원만 질문할 수 있습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))
    )
    @ApiResponse(
            responseCode = "409",
            description = "이 회의에서 다른 답변을 생성하고 있습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))
    )
    @ApiResponse(
            responseCode = "503",
            description = "AI 연결 설정이 필요합니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class))
    )
    ResponseEntity<InteractionResponse> askQuestion(UUID meetingId,
                                                    @Parameter(hidden = true) Long userId, QuestionRequest request);

    @Operation(
            summary = "답변 생성 중단",
            description = """
                - 질문자 또는 회의 호스트가 답변 생성을 중단합니다.
                - 진행 중이면 `CANCELLED`로 변경하고 저장된 답변은 유지합니다.
                """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    InteractionResponse cancelInteraction(UUID meetingId, Long interactionId,
                                          @Parameter(hidden = true) Long userId);

    @Operation(
            summary = "회의 대화 목록 조회",
            description = """
                - 회의 참가자의 대화를 최신순으로 반환합니다.
                - 다음 페이지는 `nextCursor`를 `cursor`에 전달합니다.
                - 마지막 페이지의 `nextCursor`는 `null`입니다.
                """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    InteractionQueryService.History listInteractions(UUID meetingId,
            @Parameter(hidden = true) Long userId,
            @Parameter(description = "다음 페이지의 시작 위치") Long cursor, @Parameter(description = "페이지당 대화 수입니다. 1~100을 허용합니다.") int size,
            @Parameter(description = "이 API는 `CHAT`만 지원합니다.") InteractionChannel channel);

    @Operation(
            summary = "질문과 답변 출처 조회",
            description = """
                - 회의 참가자에게 저장된 답변과 출처를 반환합니다.
                - 출처가 없으면 `evidence`는 빈 배열입니다.
                """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    InteractionQueryService.Detail getInteraction(UUID meetingId, Long interactionId,
            @Parameter(hidden = true) Long userId);
}

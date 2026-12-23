package com.moa.backend.domain.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

@Tag(name = "회의 이벤트 (Event)")
public interface MeetingEventApi {

    @Operation(
            summary = "회의 실시간 이벤트 구독",
            description = """
                    회의 참가자는 연결 직후 `READY`를 수신합니다.

                    - `INTERACTION_CREATED`: 질문 등록
                    - `AI_CHUNK`: 답변 조각
                    - `AI_DONE`: 답변 완료 및 출처
                    - `INTERACTION_FAILED`: 답변 생성 실패
                    - `INTERACTION_CANCELED`: 답변 생성 중단
                    - `TRANSCRIPT_FINAL`: 저장된 확정 전사. W01 공통 이벤트의 payload에 utteranceId와 segment를 전달합니다.

                    15초마다 주석 `:ping` 을 보냅니다. 프록시를 거치면 서버가 구독을 끝내도(30분) 알 수 없으므로,
                    클라이언트는 한동안 아무것도 받지 못하면 다시 연결하고 놓친 내용을 다시 읽어야 합니다.

                    ```text
                    event: AI_CHUNK
                    data: {"interactionId":101,"offset":0,"delta":"이번 회의에서 "}
                    ```
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "요청 성공",
            content = @Content(mediaType = "text/event-stream", schema = @Schema(type = "string"))
    )
    SseEmitter subscribe(@Parameter(hidden = true) Long userId, UUID meetingId,
                         HttpServletResponse response) throws IOException;
}

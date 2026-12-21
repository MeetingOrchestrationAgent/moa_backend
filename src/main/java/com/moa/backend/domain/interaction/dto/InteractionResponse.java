package com.moa.backend.domain.interaction.dto;

import com.moa.backend.domain.interaction.entity.Interaction;
import com.moa.backend.domain.interaction.enums.InteractionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
@AllArgsConstructor
public class InteractionResponse {

    @Schema(description = "질문과 답변을 식별하는 대화 ID")
    private final Long interactionId;

    @Schema(description = "질문을 작성한 회의 참가자 ID")
    private final Long askerParticipantId;

    @Schema(description = "사용자가 보낸 질문")
    private final String questionText;

    @Schema(
            description = """
                    현재까지 저장된 답변

                    - 접수: 빈 문자열
                    - 실패 또는 중단: 마지막으로 저장된 답변
                    """
    )
    private final String answerText;

    @Schema(
            description = """
                    답변 상태

                    - `COLLECTING`: 질문 수집 중
                    - `PROCESSING`: 답변 생성 중
                    - `COMPLETED`: 완료
                    - `CANCELLED`: 중단됨
                    - `FAILED`: 실패
                    """
    )
    private final InteractionStatus status;

    @Schema(description = "질문을 시작한 시각")
    private final Instant questionStartedAt;

    public static InteractionResponse from(Interaction message) {
        return InteractionResponse.builder()
                .interactionId(message.getId())
                .askerParticipantId(message.getAskedByParticipantId())
                .questionText(message.getQuestionText())
                .answerText(message.getAnswerText())
                .status(message.getStatus())
                .questionStartedAt(message.getQuestionStartedAt())
                .build();
    }
}

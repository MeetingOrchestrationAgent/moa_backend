package com.moa.backend.domain.interaction.dto;

import com.moa.backend.domain.interaction.enums.InteractionChannel;
import io.swagger.v3.oas.annotations.media.Schema;

public record QuestionRequest(
        @Schema(
                description = "AI에게 보낼 질문",
                maxLength = 4000,
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String questionText,
        @Schema(
                description = """
                        이 API는 `CHAT`만 지원합니다

                        - 생략하면 `CHAT`을 사용합니다.
                        """
        )
        InteractionChannel channel) {
}

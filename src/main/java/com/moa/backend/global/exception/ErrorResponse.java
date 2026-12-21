package com.moa.backend.global.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

@Getter
@RequiredArgsConstructor
public final class ErrorResponse {

    @Schema(description = "오류를 구분하는 코드")
    private final String code;
    @Schema(description = "오류 사유")
    private final String message;
    @Schema(description = "오류가 발생한 요청의 추적 ID")
    private final String requestId;

    public static ErrorResponse from(ErrorCode errorCode) {
        return new ErrorResponse(errorCode.getCode(), errorCode.getMessage(), UUID.randomUUID().toString());
    }
}

package com.moa.backend.global.exception;

import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class ErrorResponse {

    private final String code;
    private final String message;
    private final String requestId;

    public static ErrorResponse from(ErrorCode errorCode) {
        return new ErrorResponse(errorCode.getCode(), errorCode.getMessage(), UUID.randomUUID().toString());
    }
}

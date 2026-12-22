package com.moa.backend.global.exception;

import com.moa.backend.domain.meeting.service.MeetingAlreadyExistsException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class CustomExceptionHandler {

    @ExceptionHandler(MeetingAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleMeetingAlreadyExists(MeetingAlreadyExistsException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        ErrorResponse error = ErrorResponse.from(errorCode);
        return ResponseEntity.status(errorCode.getHttpStatus())
                .cacheControl(CacheControl.noStore())
                .body(Map.of("code", error.getCode(), "message", error.getMessage(),
                        "requestId", error.getRequestId(), "meetingId", exception.getMeetingId()));
    }

    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ErrorResponse> handleCustomException(CustomException exception) {
        return respond(exception.getErrorCode());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleInvalidRequest() {
        return respond(ErrorCode.INVALID_REQUEST);
    }

    static ResponseEntity<ErrorResponse> respond(ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getHttpStatus())
                .cacheControl(CacheControl.noStore())
                .body(ErrorResponse.from(errorCode));
    }
}

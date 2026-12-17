package com.moa.backend.global.exception;

import com.moa.backend.domain.auth.controller.AuthController;
import com.moa.backend.domain.user.controller.UserController;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {AuthController.class, UserController.class})
public class AuthStoreExceptionHandler {

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleStoreError() {
        return CustomExceptionHandler.respond(ErrorCode.AUTH_STORE_UNAVAILABLE);
    }
}

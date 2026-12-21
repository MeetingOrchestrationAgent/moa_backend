package com.moa.backend.domain.auth.controller;

import com.moa.backend.domain.auth.dto.request.LoginRequest;
import com.moa.backend.domain.auth.dto.request.SignupRequest;
import com.moa.backend.domain.auth.dto.response.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;

@Tag(name = "인증 (Auth)")
public interface AuthApi {

    @Operation(
            summary = "Webex 로그인 시작",
            description = "브라우저에서 열면 Webex 로그인 화면으로 이동합니다."
    )
    @ApiResponse(responseCode = "302", description = "다음 화면으로 이동")
    ResponseEntity<Void> startWebexLogin(String inviteCode);

    @Operation(
            summary = "Webex 로그인 결과 수신",
            description = """
                    - Webex가 로그인 결과를 보내는 주소입니다.
                    - 인증이 끝나면 브라우저가 서비스 화면으로 이동합니다.
                    """
    )
    @ApiResponse(responseCode = "302", description = "다음 화면으로 이동")
    void handleWebexCallback(String code, String state);

    @Operation(
            summary = "약관 동의 후 가입 완료",
            description = "Webex 인증에 사용한 세션에서 가입용 `ticket`과 약관 동의를 확인한 뒤 액세스 토큰을 반환합니다."
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    ResponseEntity<TokenResponse> signup(HttpServletRequest request, SignupRequest signupRequest);

    @Operation(
            summary = "로그인 토큰 발급",
            description = "Webex 인증에 사용한 세션에서 일회용 `ticket`을 액세스 토큰으로 교환합니다."
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    ResponseEntity<TokenResponse> login(HttpServletRequest request, LoginRequest loginRequest);
}

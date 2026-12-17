package com.moa.backend.domain.auth.controller;

import com.moa.backend.domain.auth.dto.response.TokenResponse;
import com.moa.backend.domain.auth.service.AuthFacade;
import com.moa.backend.domain.auth.dto.request.LoginRequest;
import com.moa.backend.domain.auth.dto.request.SignupRequest;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthFacade authFacade;

    @GetMapping("/webex/start")
    public ResponseEntity<Void> startWebexLogin(@RequestParam(required = false) String inviteCode) {
        UriComponentsBuilder location = UriComponentsBuilder.fromPath("/oauth2/authorization/webex");

        // TODO
        // 초대 링크로 접속한 사용자는 로그인 후 해당 프로젝트의 멤버인지 확인한다.
        // 기존 멤버는 바로 회의에 참여하고, 멤버가 아니면 프로젝트 멤버로 초대한 뒤 회의에 참여할 수 있도록 한다.

        return ResponseEntity.status(HttpStatus.FOUND)
                .cacheControl(CacheControl.noCache())
                .location(location.build().encode().toUri())
                .build();
    }

    @GetMapping("/webex/callback")
    @Operation(description = "Spring Security OIDC 필터가 코드 교환과 ID 토큰 검증 후 프론트엔드로 이동합니다.")
    public void handleWebexCallback(@RequestParam String code, @RequestParam String state) {
        // 정상 콜백은 Controller 앞의 OAuth2LoginAuthenticationFilter에서 처리된다.
        throw new CustomException(ErrorCode.INVALID_OAUTH_CALLBACK);
    }

    @PostMapping("/signup")
    public ResponseEntity<TokenResponse> signup(HttpServletRequest request, @RequestBody SignupRequest signupRequest) {
        HttpSession session = request.getSession(false);
        TokenResponse response = authFacade.signup(signupRequest, session == null ? null : session.getId());

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(HttpServletRequest request, @RequestBody LoginRequest loginRequest) {
        HttpSession session = request.getSession(false);
        TokenResponse response = authFacade.login(loginRequest, session == null ? null : session.getId());

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(response);
    }
}

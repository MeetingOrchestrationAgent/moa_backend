package com.moa.backend.domain.auth.controller;

import com.moa.backend.domain.auth.dto.request.LoginRequest;
import com.moa.backend.domain.auth.dto.request.SignupRequest;
import com.moa.backend.domain.auth.dto.response.TokenResponse;
import com.moa.backend.domain.auth.service.AuthFacade;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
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
public class AuthController implements AuthApi {

    private final AuthFacade authFacade;

    @GetMapping("/webex/start")
    @Override
    public ResponseEntity<Void> startWebexLogin(@RequestParam(required = false) String inviteCode) {
        UriComponentsBuilder location = UriComponentsBuilder.fromPath("/oauth2/authorization/webex");

        if (inviteCode != null) {
            location.queryParam("inviteCode", "{inviteCode}");
        }

        return ResponseEntity.status(HttpStatus.FOUND)
                .cacheControl(CacheControl.noCache())
                .location(inviteCode == null ? location.build().toUri() : location.encode().buildAndExpand(inviteCode).toUri())
                .build();
    }

    @GetMapping("/webex/callback")
    @Override
    public void handleWebexCallback(@RequestParam String code, @RequestParam String state) {
        // 정상 콜백은 Controller 앞의 OAuth2LoginAuthenticationFilter에서 처리된다.
        throw new CustomException(ErrorCode.INVALID_OAUTH_CALLBACK);
    }

    @PostMapping("/signup")
    @Override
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
    @Override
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

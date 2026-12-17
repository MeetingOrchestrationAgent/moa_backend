package com.moa.backend.domain.auth.service;

import com.moa.backend.domain.auth.dto.WebexUserInfo;
import com.moa.backend.domain.auth.dto.response.TokenResponse;
import com.moa.backend.domain.user.dto.UserResponse;
import com.moa.backend.domain.user.service.UserService;
import com.moa.backend.global.config.AuthProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthTicketStore ticketStore;
    private final UserService userService;
    private final JwtProvider jwtProvider;
    private final AuthProperties authProperties;

    public String issueTicket(Long userId, String returnTo, String sessionId) {
        return ticketStore.issueLoginTicket(userId, returnTo, sessionId);
    }

    public String issueSignupTicket(WebexUserInfo identity, String sessionId) {
        return ticketStore.issueSignupTicket(identity, sessionId);
    }

    public TokenResponse issueAccessToken(Long userId, String returnTo) {
        UserResponse user = userService.getUser(userId);

        if (user.getTermsAgreedAt() == null) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        Duration lifetime = authProperties.getAccessTokenTtl();
        String accessToken = jwtProvider.issueAccessToken(userId, lifetime);

        return new TokenResponse(accessToken, "Bearer", lifetime.toSeconds(), user, returnTo);
    }
}

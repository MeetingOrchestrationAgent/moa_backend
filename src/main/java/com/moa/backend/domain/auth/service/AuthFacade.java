package com.moa.backend.domain.auth.service;

import com.moa.backend.domain.auth.dto.LoginTicket;
import com.moa.backend.domain.auth.dto.request.LoginRequest;
import com.moa.backend.domain.auth.dto.request.SignupRequest;
import com.moa.backend.domain.auth.dto.response.TokenResponse;
import com.moa.backend.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthFacade {

    private final UserService userService;
    private final AuthTicketStore ticketStore;
    private final AuthService authService;

    public TokenResponse signup(SignupRequest request, String sessionId) {
        userService.validateAgreements(request);

        return ticketStore.consumeSignupTicket(request.getTicket(), sessionId, identity -> {
            Long userId = userService.registerWithAgreements(identity.getIssuer(), identity.getSubject(),
                    identity.getEmail(), identity.getName(), identity.getWebexUserId(), request.getMarketing());
            return authService.issueAccessToken(userId, identity.getReturnTo());
        });
    }

    public TokenResponse login(LoginRequest request, String sessionId) {
        LoginTicket login = ticketStore.consumeLoginTicket(request.getTicket(), sessionId);
        return authService.issueAccessToken(login.getUserId(), login.getReturnTo());
    }
}

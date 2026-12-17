package com.moa.backend.global.security.oauth;

import com.moa.backend.global.config.AuthProperties;
import com.moa.backend.domain.auth.dto.WebexUserInfo;
import com.moa.backend.domain.auth.service.AuthService;
import com.moa.backend.domain.user.service.UserService;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.SecurityErrorWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.enums.UserStatus;

@Component
@RequiredArgsConstructor
public class WebexLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;
    private final AuthService authService;
    private final AuthProperties authProperties;
    private final OAuth2AuthorizedClientService authClientService;
    private final SecurityErrorWriter errors;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException {
        OidcUser user = (OidcUser) authentication.getPrincipal();

        // 사용자 확인을 마친 Webex 토큰은 MOA 토큰과 별개로 보관하지 않는다.
        authClientService.removeAuthorizedClient("webex", authentication.getName());
        final String ticket;
        final String status;

        try {
            String issuer = user.getIdToken().getIssuer().toString();
            String subject = user.getSubject();
            String returnTo = (String) request.getAttribute(WebexAuthorizationRequestRepository.RETURN_TO);
            String sessionId = request.getSession().getId();
            User member = userService.prepareWebexUser(issuer, subject, user.getEmail(), user.getFullName());

            if (member.getStatus() == UserStatus.ACTIVE) {
                status = "LOGIN";
                ticket = authService.issueTicket(member.getId(), returnTo, sessionId);
            } else {
                status = "SIGNUP";
                ticket = authService.issueSignupTicket(
                        new WebexUserInfo(issuer, subject, user.getEmail(), user.getFullName(), returnTo), sessionId);
            }
        } catch (DataAccessException exception) {
            errors.write(response, ErrorCode.AUTH_STORE_UNAVAILABLE);
            return;
        }

        String location = UriComponentsBuilder.fromUri(authProperties.getFrontendRedirectUri())
                .fragment("status={status}&ticket={ticket}").buildAndExpand(status, ticket).toUriString();
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.sendRedirect(location);
    }
}

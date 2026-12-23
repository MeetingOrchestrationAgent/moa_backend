package com.moa.backend.global.security.oauth;

import com.moa.backend.domain.auth.dto.WebexUserInfo;
import com.moa.backend.domain.auth.service.AuthService;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.enums.UserStatus;
import com.moa.backend.domain.user.service.UserService;
import com.moa.backend.global.config.AuthProperties;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.SecurityErrorWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class WebexLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;
    private final AuthService authService;
    private final AuthProperties authProperties;
    private final OAuth2AuthorizedClientService authClientService;
    private final WebexPeopleClient webexPeopleClient;
    private final WebexTokenStore webexTokenStore;
    private final SecurityErrorWriter errors;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException {
        OidcUser user = (OidcUser) authentication.getPrincipal();

        final String ticket;
        final String status;

        try {
            OAuth2AuthorizedClient client = authClientService.loadAuthorizedClient("webex", authentication.getName());
            if (client == null) {
                throw new RestClientException("Webex 액세스 토큰을 찾을 수 없습니다.");
            }
            String webexUserId = webexPeopleClient.getMyUserId(client.getAccessToken().getTokenValue());
            String issuer = user.getIdToken().getIssuer().toString();
            String subject = user.getSubject();
            String returnTo = (String) request.getAttribute(WebexAuthorizationRequestRepository.RETURN_TO);
            String sessionId = request.getSession().getId();
            User member = userService.prepareWebexUser(issuer, subject, user.getEmail(), user.getFullName(), webexUserId);
            // AI 입장(A04)에서 회의 주소를 읽도록 Webex 토큰을 만료 시각까지 Redis 에 둔다.
            webexTokenStore.save(member.getId(), client.getAccessToken().getTokenValue(), client.getAccessToken().getExpiresAt());

            if (member.getStatus() == UserStatus.ACTIVE) {
                status = "LOGIN";
                ticket = authService.issueTicket(member.getId(), returnTo, sessionId);
            } else {
                status = "SIGNUP";
                ticket = authService.issueSignupTicket(
                        new WebexUserInfo(issuer, subject, webexUserId, user.getEmail(), user.getFullName(), returnTo), sessionId);
            }
        } catch (RestClientException exception) {
            errors.write(response, ErrorCode.WEBEX_LOGIN_FAILED);
            return;
        } catch (DataAccessException exception) {
            errors.write(response, ErrorCode.AUTH_STORE_UNAVAILABLE);
            return;
        } finally {
            // OAuth 세션의 토큰은 지운다. A04 용 액세스 토큰만 위에서 WebexTokenStore 에 따로 둔다.
            authClientService.removeAuthorizedClient("webex", authentication.getName());
        }

        String location = UriComponentsBuilder.fromUri(authProperties.getFrontendRedirectUri())
                .fragment("status={status}&ticket={ticket}").buildAndExpand(status, ticket).toUriString();
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.sendRedirect(location);
    }
}

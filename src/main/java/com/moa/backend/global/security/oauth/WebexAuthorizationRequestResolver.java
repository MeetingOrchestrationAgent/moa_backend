package com.moa.backend.global.security.oauth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.util.UriComponentsBuilder;

public class WebexAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public WebexAuthorizationRequestResolver(ClientRegistrationRepository registrations) {
        delegate = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
        delegate.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return attachInvite(delegate.resolve(request), request);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
        return attachInvite(delegate.resolve(request, registrationId), request);
    }

    private OAuth2AuthorizationRequest attachInvite(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request) {
        if (authorizationRequest == null) {
            return null;
        }
        String inviteCode = request.getParameter("inviteCode");
        if (inviteCode == null) {
            return authorizationRequest;
        }
        if (inviteCode.isBlank() || inviteCode.length() > 256 || inviteCode.chars().anyMatch(Character::isISOControl)) {
            throw new OAuth2AuthenticationException("invalid_request");
        }

        String returnTo = UriComponentsBuilder.fromPath("/join")
                .pathSegment(inviteCode).build().encode().toUriString();

        return OAuth2AuthorizationRequest.from(authorizationRequest)
                .attributes(attributes -> attributes.put(WebexAuthorizationRequestRepository.RETURN_TO, returnTo))
                .build();
    }
}

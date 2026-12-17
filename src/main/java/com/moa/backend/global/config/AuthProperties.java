package com.moa.backend.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@Getter
@ConfigurationProperties("moa.auth")
public class AuthProperties {

    private final String clientId;
    private final String clientSecret;
    private final URI redirectUri;
    private final URI frontendRedirectUri;
    private final Duration ticketTtl;
    private final Duration accessTokenTtl;

    public AuthProperties(String clientId, String clientSecret, URI redirectUri, URI frontendRedirectUri, Duration ticketTtl, Duration accessTokenTtl) {
        validateUri(redirectUri);
        validateUri(frontendRedirectUri);

        if (frontendRedirectUri.getFragment() != null) {
            throw new IllegalArgumentException("moa.auth.frontend-redirect-uri에는 프래그먼트(#)를 포함할 수 없습니다.");
        }

        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.frontendRedirectUri = frontendRedirectUri;
        this.ticketTtl = ticketTtl;
        this.accessTokenTtl = accessTokenTtl;
    }

    private void validateUri(URI uri) {
        if (uri == null || uri.getHost() == null || uri.getUserInfo() != null
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("Authentication URLs must be absolute HTTP(S) URLs");
        }
    }
}

package com.moa.backend.global.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.oidc.authentication.OidcIdTokenDecoderFactory;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;

import java.util.Set;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class WebexOAuthConfig {

    // Cisco CI cluster issuer URLs: https://help.webex.com/article/no4dlj3
    private static final Set<String> WEBEX_ISSUERS = Set.of(
            "https://idbroker.webex.com/idb",
            "https://idbroker-eu.webex.com/idb",
            "https://idbroker-b-us.webex.com/idb",
            "https://idbroker-ca.webex.com/idb",
            "https://idbroker-sg.webex.com/idb",
            "https://idbroker-in.webex.com/idb",
            "https://idbroker-ae.webex.com/idb",
            "https://idbroker-au.webex.com/idb");

    @Bean
    JwtDecoderFactory<ClientRegistration> idTokenDecoderFactory() {
        OidcIdTokenDecoderFactory oidc = new OidcIdTokenDecoderFactory();
        return registration -> {
            JwtDecoder decoder = oidc.createDecoder(registration);

            if (!"webex".equals(registration.getRegistrationId())) {
                return decoder;
            }

            return token -> decodeWebexIdToken(decoder, token);
        };
    }

    private Jwt decodeWebexIdToken(JwtDecoder decoder, String token) {
        Jwt jwt = decoder.decode(token);
        if (!WEBEX_ISSUERS.contains(jwt.getClaimAsString("iss"))) {
            throw new BadJwtException("Unrecognized Webex ID token issuer");
        }

        return jwt;
    }

    @Bean
    ClientRegistrationRepository clientRegistrationRepository(AuthProperties properties) {
        if (properties.getClientId() == null || properties.getClientId().isBlank() || properties.getClientSecret() == null || properties.getClientSecret().isBlank()) {
            throw new IllegalStateException("moa.auth.client-id와 moa.auth.client-secret을 설정해주세요.");
        }

        ClientRegistration webex = ClientRegistration.withRegistrationId("webex")
                .clientName("Webex")
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(properties.getRedirectUri().toString())
                // meeting:schedules_read 는 AI 입장(A04)에서 봇이 들어갈 회의 주소를 읽는 데 쓴다.
                .scope("openid", "email", "profile", "spark:people_read", "meeting:schedules_read")
                .authorizationUri("https://webexapis.com/v1/authorize")
                .tokenUri("https://webexapis.com/v1/access_token")
                .userInfoUri("https://webexapis.com/v1/userinfo")
                .userNameAttributeName("sub")
                .jwkSetUri("https://webexapis.com/v1/verification")
                .build();

        return new InMemoryClientRegistrationRepository(webex);
    }
}

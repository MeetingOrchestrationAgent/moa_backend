package com.moa.backend.global.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthPropertiesTest {

    private static final URI VALID = URI.create("http://localhost:8080/api/v1/auth/webex/callback");

    private static AuthProperties create(URI redirectUri, URI frontendRedirectUri) {
        return new AuthProperties("client-id", "client-secret", redirectUri, frontendRedirectUri,
                Duration.ofSeconds(60), Duration.ofHours(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://localhost:3000/auth/complete",
            "https://moa.example.com/auth/complete",
            "HTTPS://moa.example.com/auth/complete"})
    void HTTP와_HTTPS_주소를_허용한다(String uri) {
        assertThatCode(() -> create(URI.create(uri), URI.create(uri))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ftp://moa.example.com/auth/complete",
            "/auth/complete",
            "https://user:pass@moa.example.com/auth/complete"})
    void HTTP_HTTPS가_아니거나_호스트가_없거나_사용자정보가_있으면_거부한다(String uri) {
        assertThatThrownBy(() -> create(VALID, URI.create(uri))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> create(URI.create(uri), VALID)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)"})
    void 스킴만_있는_주소를_거부한다(String uri) {
        assertThatThrownBy(() -> create(VALID, URI.create(uri))).isInstanceOf(IllegalArgumentException.class);
    }

    @org.junit.jupiter.api.Test
    void 주소가_없으면_거부한다() {
        assertThatThrownBy(() -> create(VALID, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @org.junit.jupiter.api.Test
    void 프론트_복귀_주소에_프래그먼트가_있으면_거부한다() {
        assertThatThrownBy(() -> create(VALID, URI.create("https://moa.example.com/auth/complete#x")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

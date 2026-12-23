package com.moa.backend.global.security.oauth;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * 로그인한 사용자의 Webex 액세스 토큰. AI 입장(A04)에서 회의 입장 주소(webLink)를 읽는 데만 쓴다.
 * DB 에 남기지 않고 Redis 에 토큰 만료 시각까지만 둔다. 리프레시 토큰은 보관하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class WebexTokenStore {

    private static final String PREFIX = "moa:webex:token:";
    private static final Duration MAX_TTL = Duration.ofDays(14);

    private final StringRedisTemplate redis;

    public void save(Long userId, String accessToken, Instant expiresAt) {
        if (userId == null || accessToken == null || accessToken.isBlank()) {
            return;
        }
        Duration ttl = expiresAt == null ? MAX_TTL : Duration.between(Instant.now(), expiresAt);
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redis.opsForValue().set(PREFIX + userId, accessToken, ttl.compareTo(MAX_TTL) > 0 ? MAX_TTL : ttl);
    }

    public Optional<String> find(Long userId) {
        return Optional.ofNullable(redis.opsForValue().get(PREFIX + userId));
    }

    public void delete(Long userId) {
        redis.delete(PREFIX + userId);
    }
}

package com.moa.backend.domain.auth.service;

import com.moa.backend.domain.auth.dto.LoginTicket;
import com.moa.backend.domain.auth.dto.WebexUserInfo;
import com.moa.backend.global.config.AuthProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthTicketStore {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final StringRedisTemplate redisTemplate;
    private final AuthProperties authProperties;
    private final ObjectMapper objectMapper;

    private static final DefaultRedisScript<Long> RELEASE_LOCK = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
    private static final DefaultRedisScript<Long> CONSUME_SIGNUP_TICKET = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[2]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);

    protected String issueSignupTicket(WebexUserInfo identity, String sessionId) {
        String ticket = randomToken();
        redisTemplate.opsForValue().set(signupTicketKey(ticket, sessionId),
                objectMapper.writeValueAsString(identity), authProperties.getTicketTtl());
        return ticket;
    }

    protected String issueLoginTicket(Long userId, String returnTo, String sessionId) {
        String ticket = randomToken();
        String key = loginTicketKey(ticket, sessionId);
        String redirectPath = returnTo == null ? "" : returnTo;
        String value = userId + "\n" + redirectPath;

        log.info("issue sessionId={}, ticket={}", sessionId, ticket);

        redisTemplate.opsForValue().set(key, value, authProperties.getTicketTtl());
        return ticket;
    }

    protected <T> T consumeSignupTicket(String ticket, String sessionId, Function<WebexUserInfo, T> completeSignup) {
        validateTicket(ticket, sessionId);
        String key = signupTicketKey(ticket, sessionId);
        String lockKey = key + ":lock";
        String lockValue = randomToken();

        if (!Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, Duration.ofMinutes(2)))) {
            throw new CustomException(ErrorCode.INVALID_LOGIN_TICKET);
        }

        try {
            String value = redisTemplate.opsForValue().get(key);

            if (value == null) {
                throw new CustomException(ErrorCode.INVALID_LOGIN_TICKET);
            }

            WebexUserInfo identity = objectMapper.readValue(value, WebexUserInfo.class);

            // 회원 저장이나 JWT 발급에 실패하면 유효 기간 안에 같은 티켓으로 재시도할 수 있다.
            T result = completeSignup.apply(identity);
            Long consumed = redisTemplate.execute(CONSUME_SIGNUP_TICKET, List.of(key, lockKey), lockValue);

            if (!Long.valueOf(1).equals(consumed)) {
                throw new CustomException(ErrorCode.INVALID_LOGIN_TICKET);
            }

            return result;
        } finally {
            redisTemplate.execute(RELEASE_LOCK, List.of(lockKey), lockValue);
        }
    }

    protected LoginTicket consumeLoginTicket(String ticket, String sessionId) {
        log.info("consume sessionId={}, ticket={}", sessionId, ticket);

        validateTicket(ticket, sessionId);

        // GETDEL => 동시 교환 요청 중 하나만 성공하도록 티켓을 원자적으로 소비
        String value = redisTemplate.opsForValue().getAndDelete(loginTicketKey(ticket, sessionId));

        if (value == null) {
            throw new CustomException(ErrorCode.INVALID_LOGIN_TICKET);
        }

        String[] parts = value.split("\n", 2);
        Long userId = Long.valueOf(parts[0]);
        String returnTo = parts[1].isEmpty() ? null : parts[1];
        return new LoginTicket(userId, returnTo);
    }

    private String loginTicketKey(String ticket, String sessionId) {
        // 티켓은 로그인한 브라우저 세션에 묶고 Redis에는 원문 대신 해시를 보관한다.
        return "moa:auth:login:" + digest(sessionId + ":" + ticket);
    }

    private String signupTicketKey(String ticket, String sessionId) {
        return "moa:auth:signup:" + digest(sessionId + ":" + ticket);
    }

    private void validateTicket(String ticket, String sessionId) {
        if (sessionId == null || ticket == null || !ticket.matches("[A-Za-z0-9_-]{43}")) {
            throw new CustomException(ErrorCode.INVALID_LOGIN_TICKET);
        }
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}

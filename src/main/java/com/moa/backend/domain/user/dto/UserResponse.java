package com.moa.backend.domain.user.dto;

import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.enums.AuthProvider;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public final class UserResponse {

    private final Long userId;

    private final String name;

    private final String nickname;

    private final String email;

    private final AuthProvider authProvider;

    private final Instant createdAt;

    private final Instant termsAgreedAt;

    public static UserResponse from(User user) {
        return UserResponse.builder()
                .userId(user.getId())
                .name(user.getName())
                .nickname(user.getNickname())
                .email(user.getEmail())
                .authProvider(user.getAuthProvider())
                .createdAt(user.getCreatedAt())
                .termsAgreedAt(user.getTermsAgreedAt())
                .build();
    }
}

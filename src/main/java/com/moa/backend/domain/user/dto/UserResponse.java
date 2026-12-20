package com.moa.backend.domain.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.enums.AuthProvider;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public final class UserResponse {

    @Schema(description = "서비스 회원 ID")
    private final Long userId;

    @Schema(description = "회원 이름")
    private final String name;

    @Schema(
            description = """
                회원 닉네임입니다

                - 설정 전에는 `null`입니다.
                """
    )
    private final String nickname;

    @Schema(description = "회원 이메일 주소")
    private final String email;

    @Schema(
            description = """
                로그인 제공자입니다.

                - `WEBEX`: Webex 계정
                """
    )
    private final AuthProvider authProvider;

    @Schema(description = "회원 정보가 생성된 시각")
    private final Instant createdAt;

    @Schema(
            description = """
                필수 약관에 동의한 시각입니다

                - 동의 전에는 `null`입니다.
                """
    )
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

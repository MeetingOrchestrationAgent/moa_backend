package com.moa.backend.domain.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.moa.backend.domain.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class TokenResponse {

    @Schema(description = "서비스 API 호출에 사용하는 토큰")
    private final String accessToken;

    @Schema(
            description = "API 인증 방식",
            allowableValues = "Bearer"
    )
    private final String tokenType;

    @Schema(description = "액세스 토큰의 유효 시간(초)")
    private final long expiresIn;

    @Schema(description = "로그인한 회원 정보")
    private final UserResponse user;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(
            description = """
                    인증 후 돌아갈 경로입니다

                    - 값이 없으면 응답에서 생략합니다.
                    """
    )
    private final String returnTo;
}

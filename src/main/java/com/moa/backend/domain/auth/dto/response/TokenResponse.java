package com.moa.backend.domain.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.moa.backend.domain.user.dto.UserResponse;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class TokenResponse {

    private final String accessToken;

    private final String tokenType;

    private final long expiresIn;

    private final UserResponse user;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String returnTo;
}

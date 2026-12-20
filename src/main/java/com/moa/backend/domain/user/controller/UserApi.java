package com.moa.backend.domain.user.controller;

import com.moa.backend.domain.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "회원 (User)")
public interface UserApi {

    @Operation(
            summary = "내 회원 정보 조회",
            description = "로그인한 회원의 프로필과 약관 동의 시각을 확인합니다."
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    UserResponse getUser(@Parameter(hidden = true) Long userId);
}

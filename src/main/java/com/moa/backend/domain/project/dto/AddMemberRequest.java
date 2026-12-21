package com.moa.backend.domain.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record AddMemberRequest(
        @Schema(description = "가입을 완료한 사용자의 이메일 목록", example = "[\"first@example.com\", \"second@example.com\"]")
        List<String> emails) {
}

package com.moa.backend.domain.project.dto;

import com.moa.backend.domain.project.enums.ProjectRole;
import io.swagger.v3.oas.annotations.media.Schema;

public record ChangeRoleRequest(
        @Schema(description = "변경할 프로젝트 역할", allowableValues = {"ADMIN", "MEMBER"})
        ProjectRole role) {
}

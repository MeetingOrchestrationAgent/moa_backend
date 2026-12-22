package com.moa.backend.domain.project.dto;

import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;

public record ProjectJoinDecisionRequest(ProjectJoinRequestStatus status) {
}

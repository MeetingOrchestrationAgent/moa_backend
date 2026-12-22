package com.moa.backend.domain.project.dto;

import com.moa.backend.domain.project.entity.ProjectJoinRequest;
import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;
import lombok.Getter;

import java.time.Instant;

@Getter
public final class ProjectJoinRequestResponse {

    private final String requestId;

    private final String userId;

    private final String name;

    private final String email;

    private final ProjectJoinRequestStatus status;

    private final Instant requestedAt;

    public ProjectJoinRequestResponse(ProjectJoinRequest request, String name, String email) {
        requestId = request.getId().toString();
        userId = request.getUserId().toString();
        this.name = name;
        this.email = email;
        status = request.getStatus();
        requestedAt = request.getRequestedAt();
    }
}

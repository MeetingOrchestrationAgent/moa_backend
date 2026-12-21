package com.moa.backend.domain.project.dto;

import com.moa.backend.domain.project.entity.Project;
import com.moa.backend.domain.project.enums.ProjectRole;
import lombok.Getter;

import java.time.Instant;

@Getter
public final class ProjectResponse {

    private final String projectId;

    private final String name;

    private final Instant createdAt;

    private final Instant endedAt;

    private final ProjectRole myRole;

    public ProjectResponse(Project project, ProjectRole myRole) {
        this.projectId = project.getId().toString();
        this.name = project.getName();
        this.createdAt = project.getCreatedAt();
        this.endedAt = project.getEndedAt();
        this.myRole = myRole;
    }
}

package com.moa.backend.domain.project.dto;

import com.moa.backend.domain.project.entity.ProjectMember;
import com.moa.backend.domain.project.enums.ProjectRole;
import lombok.Getter;

@Getter
public final class MemberResponse {

    private final String projectId;

    private final String userId;

    private final String name;

    private final ProjectRole role;

    public MemberResponse(ProjectMember member, String name) {
        this.projectId = member.getId().getProjectId().toString();
        this.userId = member.getId().getUserId().toString();
        this.name = name;
        this.role = member.getRole();
    }
}

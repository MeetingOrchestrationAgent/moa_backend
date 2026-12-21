package com.moa.backend.domain.project.entity;

import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@Table(name = "project_member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectMember {

    @EmbeddedId
    private ProjectMemberId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 30)
    private ProjectRole role;

    @Column(name = "removed_at")
    private Instant removedAt;

    public ProjectMember(Long projectId, Long userId, ProjectRole role) {
        this.id = new ProjectMemberId(projectId, userId);
        this.role = role;
    }

    public void restore() {
        if (removedAt == null) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_EXISTS);
        }

        // 재가입 시 이전 관리 권한이 자동으로 복구되지 않도록 한다.
        removedAt = null;
        role = ProjectRole.MEMBER;
    }

    public void changeRole(ProjectRole newRole) {
        if (role == ProjectRole.OWNER || newRole != ProjectRole.MEMBER) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        role = newRole;
    }

    public void remove() {
        if (role == ProjectRole.OWNER) {
            throw new CustomException(ErrorCode.CANNOT_REMOVE_OWNER);
        }

        removedAt = Instant.now();
    }
}

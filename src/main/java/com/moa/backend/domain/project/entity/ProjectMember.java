package com.moa.backend.domain.project.entity;

import com.moa.backend.domain.project.enums.ProjectRole;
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
}

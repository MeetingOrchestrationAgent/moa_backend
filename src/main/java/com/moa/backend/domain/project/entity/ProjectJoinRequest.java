package com.moa.backend.domain.project.entity;

import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@Table(name = "project_join_request", indexes = @Index(columnList = "project_id, user_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectJoinRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // project.id 참조
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // users.id 참조
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProjectJoinRequestStatus status;

    @Column(nullable = false)
    private Instant requestedAt;

    public ProjectJoinRequest(Long projectId, Long userId) {
        this.projectId = projectId;
        this.userId = userId;
        this.status = ProjectJoinRequestStatus.PENDING;
        this.requestedAt = Instant.now();
    }

    public void decide(ProjectJoinRequestStatus status) {
        this.status = status;
    }
}

package com.moa.backend.domain.project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Getter
@Embeddable
@EqualsAndHashCode
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectMemberId implements Serializable {

    // project.id 참조
    @Column(name = "project_id")
    private Long projectId;

    // users.id 참조
    @Column(name = "user_id")
    private Long userId;
}

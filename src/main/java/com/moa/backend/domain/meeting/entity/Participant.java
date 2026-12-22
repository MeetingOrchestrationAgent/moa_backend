package com.moa.backend.domain.meeting.entity;

import com.moa.backend.domain.meeting.enums.ParticipantRole;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Table(name = "participant", uniqueConstraints = @UniqueConstraint(columnNames = {"meeting_id", "user_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Participant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // meeting.meeting_id 참조
    @Column(name = "meeting_id", nullable = false)
    private UUID meetingId;

    // projectId와 userId는 함께 project_member의 복합키를 참조한다.
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 30)
    private ParticipantRole role;

    @Column(name = "first_joined_at", nullable = false, updatable = false)
    private Instant firstJoinedAt;

    @Column(name = "last_left_at")
    private Instant lastLeftAt;

    public Participant(Meeting meeting, Long userId, ParticipantRole role) {
        this.meetingId = meeting.getMeetingId();
        this.projectId = meeting.getProjectId();
        this.userId = userId;
        this.role = role;
        this.firstJoinedAt = Instant.now();
    }

    public void changeRole(ParticipantRole role) {
        this.role = role;
    }
}

package com.moa.backend.domain.meeting.entity;

import com.moa.backend.domain.meeting.enums.ParticipantRole;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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
}

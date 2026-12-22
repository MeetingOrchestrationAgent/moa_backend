package com.moa.backend.domain.meeting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Table(name = "meeting_invite")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingInvite {

    @Id
    @Column(name = "code_hash", length = 64)
    private String codeHash;

    // meeting.meeting_id 참조
    @Column(nullable = false)
    private UUID meetingId;

    @Column(nullable = false)
    private Instant expiresAt;

    public MeetingInvite(String codeHash, UUID meetingId, Instant expiresAt) {
        this.codeHash = codeHash;
        this.meetingId = meetingId;
        this.expiresAt = expiresAt;
    }
}

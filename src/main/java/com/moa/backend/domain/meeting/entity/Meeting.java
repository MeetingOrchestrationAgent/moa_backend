package com.moa.backend.domain.meeting.entity;

import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "meeting", uniqueConstraints = @UniqueConstraint(columnNames = {"webex_meeting_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "meeting_id")
    private UUID meetingId;

    // project.id 참조
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "webex_meeting_id")
    private String webexMeetingId;

    @Column(name = "title", length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_status", length = 30)
    private MeetingStatus meetingStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_status", length = 30)
    private AgentStatus agentStatus;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "raw_transcript_delete_at")
    private Instant rawTranscriptDeleteAt;
}

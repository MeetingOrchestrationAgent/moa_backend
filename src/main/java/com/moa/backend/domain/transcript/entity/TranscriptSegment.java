package com.moa.backend.domain.transcript.entity;

import com.moa.backend.domain.transcript.enums.SpeakerStatus;
import com.moa.backend.domain.transcript.enums.TranscriptStatus;
import com.moa.backend.domain.transcript.enums.TranscriptType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Table(name = "transcript_segment", uniqueConstraints = @UniqueConstraint(columnNames = {"meeting_id", "seq"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TranscriptSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // meeting.meeting_id 참조
    @Column(name = "meeting_id", nullable = false)
    private UUID meetingId;

    // participant.id 참조
    @Column(name = "speaker_participant_id")
    private Long speakerParticipantId;

    @Column(name = "seq")
    private Integer seq;

    @Enumerated(EnumType.STRING)
    @Column(name = "speaker_status", length = 30)
    private SpeakerStatus speakerStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "transcript_type", length = 30)
    private TranscriptType transcriptType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transcript_status", length = 30)
    private TranscriptStatus transcriptStatus;

    @Column(name = "text", columnDefinition = "text")
    private String text;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;
}

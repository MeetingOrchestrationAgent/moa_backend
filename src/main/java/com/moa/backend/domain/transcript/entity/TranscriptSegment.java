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
@Table(name = "transcript_segment", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"meeting_id", "seq"}),
        @UniqueConstraint(name = "uk_transcript_meeting_event", columnNames = {"meeting_id", "event_id"}),
        @UniqueConstraint(name = "uk_transcript_meeting_utterance", columnNames = {"meeting_id", "utterance_id"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TranscriptSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // meeting.meeting_id 참조
    @Column(name = "meeting_id", nullable = false)
    private UUID meetingId;

    @Column(name = "event_id")
    private String eventId;

    @Column(name = "utterance_id")
    private String utteranceId;

    // participant.id 참조
    @Column(name = "speaker_participant_id")
    private Long speakerParticipantId;

    @Column(name = "speaker_display_name", length = 255)
    private String speakerDisplayName;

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

    public TranscriptSegment(UUID meetingId, String eventId, String utteranceId, int seq) {
        this.meetingId = meetingId;
        this.eventId = eventId;
        this.utteranceId = utteranceId;
        this.seq = seq;
    }

    public void recordSpeech(String text, Instant startedAt, Instant endedAt) {
        this.text = text;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        transcriptType = TranscriptType.MEETING_SPEECH;
        transcriptStatus = TranscriptStatus.ACTIVE;
    }

    public void recordSpeaker(Long estimatedSpeakerId, String displayName) {
        speakerParticipantId = estimatedSpeakerId;
        speakerDisplayName = displayName;
        speakerStatus = estimatedSpeakerId == null ? SpeakerStatus.UNKNOWN : SpeakerStatus.ESTIMATED;
    }
}

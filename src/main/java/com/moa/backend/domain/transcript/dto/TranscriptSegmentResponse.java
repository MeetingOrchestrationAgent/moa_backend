package com.moa.backend.domain.transcript.dto;

import com.moa.backend.domain.transcript.entity.TranscriptSegment;
import com.moa.backend.domain.transcript.enums.SpeakerStatus;
import com.moa.backend.domain.transcript.enums.TranscriptStatus;
import com.moa.backend.domain.transcript.enums.TranscriptType;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public final class TranscriptSegmentResponse {

    private final String segmentId;
    private final UUID meetingId;
    private final Integer seq;
    private final String speakerParticipantId;
    private final String speakerDisplayName;
    private final String speakerStatus;
    private final String transcriptType;
    private final String transcriptStatus;
    private final String text;
    private final Instant startedAt;
    private final Instant endedAt;

    public TranscriptSegmentResponse(TranscriptSegment segment) {
        this(segment, null);
    }

    public TranscriptSegmentResponse(TranscriptSegment segment, String speakerDisplayName) {
        segmentId = segment.getId().toString();
        meetingId = segment.getMeetingId();
        seq = segment.getSeq();
        TranscriptStatus status = segment.getTranscriptStatus();
        boolean isGap = status == TranscriptStatus.PAUSED || status == TranscriptStatus.AUDIO_GAP;
        SpeakerStatus storedSpeakerStatus = segment.getSpeakerStatus();
        Long participantId = !isGap && (storedSpeakerStatus == SpeakerStatus.MATCHED || storedSpeakerStatus == SpeakerStatus.ESTIMATED)
                ? segment.getSpeakerParticipantId() : null;
        speakerParticipantId = participantId == null ? null : participantId.toString();
        this.speakerDisplayName = isGap ? null : speakerDisplayName;
        speakerStatus = publicSpeakerStatus(isGap, participantId, storedSpeakerStatus);
        transcriptType = publicTranscriptType(isGap, segment.getTranscriptType());
        transcriptStatus = isGap ? status.name() : "FINAL";
        text = isGap ? null : segment.getText();
        startedAt = segment.getStartedAt();
        endedAt = segment.getEndedAt();
    }

    private String publicSpeakerStatus(boolean isGap, Long participantId, SpeakerStatus storedStatus) {
        if (isGap) {
            return "NOT_APPLICABLE";
        }
        if (participantId == null) {
            return "UNKNOWN";
        }
        return storedStatus == SpeakerStatus.ESTIMATED ? "ESTIMATED" : "IDENTIFIED";
    }

    private String publicTranscriptType(boolean isGap, TranscriptType type) {
        if (isGap) {
            return "GAP";
        }
        return type == TranscriptType.VOICE_QUERY || type == TranscriptType.BUTTON_QUERY ? "QUESTION" : "SPEECH";
    }
}

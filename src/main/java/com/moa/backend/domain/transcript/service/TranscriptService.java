package com.moa.backend.domain.transcript.service;

import com.moa.backend.domain.meeting.dto.AgentEventRequest;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.domain.meeting.service.W01Events;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.transcript.dto.TranscriptSegmentListResponse;
import com.moa.backend.domain.transcript.dto.TranscriptSegmentResponse;
import com.moa.backend.domain.transcript.entity.TranscriptSegment;
import com.moa.backend.domain.transcript.repository.TranscriptSegmentRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TranscriptService {

    private static final int MAX_ID_LENGTH = 255;
    private static final int MAX_SPEAKER_DISPLAY_NAME_LENGTH = 255;
    private static final int MAX_PAGE_SIZE = 200;
    private static final String FINAL_EVENT = "TRANSCRIPT_FINAL";

    private final TranscriptSegmentRepository segments;
    private final W01Events events;
    private final ParticipantService participantService;
    private final ParticipantRepository participants;

    @Transactional(readOnly = true)
    public TranscriptSegmentListResponse listSegments(UUID meetingId, Long userId, String cursor, Integer afterSeq, int size) {
        if (size < 1 || size > MAX_PAGE_SIZE || (afterSeq != null && (afterSeq < 0 || cursor != null))) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        participantService.requireParticipant(meetingId, userId);

        PageRequest page = PageRequest.of(0, size + 1);
        List<TranscriptSegment> rows = afterSeq == null
                ? findChronologically(meetingId, cursor, page)
                : segments.findByMeetingIdAndSeqGreaterThanOrderBySeqAsc(meetingId, afterSeq, page);
        List<TranscriptSegmentResponse> items = rows.stream().limit(size).map(TranscriptSegmentResponse::new).toList();
        if (rows.size() <= size) {
            return new TranscriptSegmentListResponse(items, null, null);
        }

        TranscriptSegment last = rows.get(size - 1);
        return afterSeq == null
                ? new TranscriptSegmentListResponse(items, encodeCursor(last), null)
                : new TranscriptSegmentListResponse(items, null, last.getSeq());
    }

    private List<TranscriptSegment> findChronologically(UUID meetingId, String cursor, PageRequest page) {
        if (cursor == null) {
            return segments.findChronologically(meetingId, null, 0, false, page);
        }

        // 날짜가 없는 기존 행도 마지막 페이지까지 이어서 읽을 수 있도록 별도 표식을 쓴다.
        String[] parts = cursor.split("/", -1);
        if (parts.length != 2 || cursor.length() > MAX_ID_LENGTH) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        long segmentId;
        Instant startedAt;
        try {
            segmentId = Long.parseLong(parts[1]);
            startedAt = "-".equals(parts[0]) ? null : Instant.parse(parts[0]);
        } catch (IllegalArgumentException | DateTimeParseException invalid) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        if (segmentId <= 0) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return segments.findChronologically(meetingId, startedAt, segmentId, startedAt != null, page);
    }

    private String encodeCursor(TranscriptSegment segment) {
        Instant startedAt = segment.getStartedAt();
        return (startedAt == null ? "-" : startedAt.toString()) + "/" + segment.getId();
    }

    // M02에서 회의 행을 잠근 트랜잭션 안에서 중복 확인과 순번 할당을 함께 수행한다.
    public String receive(Meeting meeting, AgentEventRequest event) {
        String connectionId = event.getAgentConnectionId();
        if (connectionId == null || connectionId.isBlank() || !connectionId.equals(meeting.getAgentConnectionId())
                || meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS
                || meeting.getCollectionStatus() != VoiceCollectionStatus.COLLECTING
                || meeting.getProcessingEpoch() == null
                || !meeting.getProcessingEpoch().equals(event.getProcessingEpoch())) {
            return "IGNORED";
        }

        UUID meetingId = meeting.getMeetingId();
        String utteranceId = requiredText(event.getPayload(), "utteranceId");
        if (event.getEventId().length() > MAX_ID_LENGTH || utteranceId.length() > MAX_ID_LENGTH) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        if (segments.existsReport(meetingId, event.getEventId(), utteranceId)) {
            return "DUPLICATE";
        }

        TranscriptSegment segment = saveSpeech(meetingId, event, utteranceId);
        String speakerDisplayName = readSpeakerDisplayName(event.getPayload());
        events.publish(meetingId, FINAL_EVENT, Map.of(
                "utteranceId", utteranceId,
                "segment", new TranscriptSegmentResponse(segment, speakerDisplayName)));
        return "APPLIED";
    }

    private TranscriptSegment saveSpeech(UUID meetingId, AgentEventRequest event, String utteranceId) {
        JsonNode payload = event.getPayload();
        String text = requiredText(payload, "text");
        Instant startedAt = timestamp(payload, "startedAt");
        Instant endedAt = timestamp(payload, "endedAt");
        if (!startedAt.isBefore(endedAt)) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        int seq = segments.nextSequence(meetingId);
        TranscriptSegment segment = new TranscriptSegment(meetingId, event.getEventId(), utteranceId, seq);
        segment.recordSpeech(text, startedAt, endedAt, findSpeaker(meetingId, payload));
        return segments.save(segment);
    }

    private Long findSpeaker(UUID meetingId, JsonNode payload) {
        JsonNode speaker = payload.get("speakerWebexUserId");
        if (speaker == null || !speaker.isString() || speaker.asString().isBlank()
                || speaker.asString().length() > MAX_ID_LENGTH || speaker.asString().contains("\0")) {
            return null;
        }
        List<Long> candidates = participants.findSpeakerParticipantIds(meetingId, speaker.asString());
        return candidates.size() == 1 ? candidates.getFirst() : null;
    }

    private String readSpeakerDisplayName(JsonNode payload) {
        JsonNode name = payload.get("speakerDisplayName");
        if (name == null || !name.isString()) {
            return null;
        }
        String displayName = name.asString().strip();
        if (displayName.isEmpty() || displayName.length() > MAX_SPEAKER_DISPLAY_NAME_LENGTH || displayName.contains("\0")) {
            return null;
        }
        return displayName;
    }

    private Instant timestamp(JsonNode payload, String field) {
        try {
            return Instant.parse(requiredText(payload, field)).truncatedTo(ChronoUnit.MICROS);
        } catch (DateTimeParseException invalid) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private String requiredText(JsonNode payload, String field) {
        JsonNode value = payload == null ? null : payload.get(field);
        if (value == null || !value.isString() || value.asString().isBlank() || value.asString().contains("\0")) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return value.asString();
    }
}

package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.AgentEventRequest;
import com.moa.backend.domain.meeting.dto.AgentEventResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.summary.service.MeetingSummaryService;
import com.moa.backend.domain.transcript.service.TranscriptService;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * M02 봇 → 백엔드 보고. 같은 eventId 는 한 번만 반영하고(DUPLICATE), 지금 연결이 아닌 보고는 버린다(IGNORED).
 * 봇은 실패하면 같은 eventId 로 다시 보내므로, 반영이 커밋된 뒤에만 eventId 를 기록한다.
 */
@Service
@RequiredArgsConstructor
public class AgentEventService {

    private static final String SEEN_PREFIX = "moa:agent:event:";
    private static final Duration SEEN_TTL = Duration.ofDays(1);
    private static final Set<AgentStatus> GONE = Set.of(AgentStatus.DISCONNECTED, AgentStatus.FAILED);

    private final MeetingRepository meetingRepository;
    private final MeetingSummaryService summaries;
    private final ParticipantRepository participantRepository;
    private final AgentEvents agentEvents;
    private final CollectionEvents collectionEvents;
    private final StringRedisTemplate redis;
    private final TranscriptService transcriptService;

    @Transactional
    public AgentEventResponse receive(UUID meetingId, AgentEventRequest event) {
        if (event == null || isBlank(event.getEventId()) || isBlank(event.getType())) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        if ("TRANSCRIPT_SEGMENT".equals(event.getType())) {
            Meeting meeting = lockMeeting(meetingId);
            return new AgentEventResponse(event.getEventId(), transcriptService.receive(meeting, event));
        }
        String seenKey = SEEN_PREFIX + event.getEventId();
        if (Boolean.TRUE.equals(redis.hasKey(seenKey))) {
            return new AgentEventResponse(event.getEventId(), "DUPLICATE");
        }

        Meeting meeting = lockMeeting(meetingId);
        String disposition = Objects.equals(event.getAgentConnectionId(), meeting.getAgentConnectionId())
                ? apply(meeting, event)
                : "IGNORED";

        W01Events.afterCommit(() -> redis.opsForValue().set(seenKey, disposition, SEEN_TTL));
        return new AgentEventResponse(event.getEventId(), disposition);
    }

    private Meeting lockMeeting(UUID meetingId) {
        return meetingRepository.findLockedByMeetingId(meetingId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
    }

    private String apply(Meeting meeting, AgentEventRequest event) {
        return switch (event.getType()) {
            case "AGENT_STATUS_CHANGED" -> {
                AgentStatus status = agentStatus(event.getPayload());
                meeting.changeAgentStatus(status);
                agentEvents.statusChanged(meeting.getMeetingId(), status, text(event.getPayload(), "reasonCode"));
                // 봇은 WEBEX_MEETING_STARTED 를 보내지 않는다. AI 가 처음 회의에 들어온 때부터 회의 시간을 센다.
                if (status == AgentStatus.CONNECTED && meeting.recordStart(Instant.now())) {
                    agentEvents.meetingStatusChanged(meeting);
                }
                // 봇이 회의에서 나가면 더 들을 수 없으니 수집을 멈춘다. 다시 입장한 뒤 관리자가 시작한다.
                if (GONE.contains(status) && meeting.getCollectionStatus() != VoiceCollectionStatus.STOPPED) {
                    meeting.changeCollectionStatus(VoiceCollectionStatus.STOPPED);
                    collectionEvents.changed(meeting.getMeetingId(), VoiceCollectionStatus.STOPPED,
                            participantRepository.countUnconsented(meeting.getMeetingId()) == 0, "AGENT_DISCONNECTED");
                }
                yield "APPLIED";
            }
            case "WEBEX_MEETING_ENDED" -> {
                if (meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS) {
                    yield "IGNORED";
                }
                boolean wasCollecting = meeting.getCollectionStatus() != VoiceCollectionStatus.STOPPED;
                meeting.complete(Instant.now());
                summaries.requestSummary(meeting.getMeetingId());
                agentEvents.meetingStatusChanged(meeting);
                if (wasCollecting) {
                    collectionEvents.changed(meeting.getMeetingId(), VoiceCollectionStatus.STOPPED,
                            participantRepository.countUnconsented(meeting.getMeetingId()) == 0, "MEETING_ENDED");
                }
                yield "APPLIED";
            }
            default -> throw new CustomException(ErrorCode.INVALID_REQUEST);
        };
    }

    private static AgentStatus agentStatus(JsonNode payload) {
        String value = text(payload, "agentStatus");
        if (value == null) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        try {
            return AgentStatus.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private static String text(JsonNode payload, String field) {
        if (payload == null) {
            return null;
        }
        JsonNode node = payload.get(field);
        return node == null || node.isNull() ? null : node.asString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

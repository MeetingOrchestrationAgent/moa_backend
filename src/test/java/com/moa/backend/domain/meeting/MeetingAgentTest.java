package com.moa.backend.domain.meeting;

import com.moa.backend.domain.meeting.dto.AgentEventRequest;
import com.moa.backend.domain.meeting.dto.MeetingDetailResponse;
import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.service.AgentCommandClient;
import com.moa.backend.domain.meeting.service.AgentEventService;
import com.moa.backend.domain.meeting.service.MeetingAgentService;
import com.moa.backend.domain.meeting.service.MeetingCollectionService;
import com.moa.backend.domain.meeting.service.MeetingEvents;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.domain.project.service.ProjectMeetingRegistrationService;
import com.moa.backend.domain.project.service.ProjectMemberService;
import com.moa.backend.domain.project.service.ProjectService;
import com.moa.backend.domain.transcript.entity.TranscriptSegment;
import com.moa.backend.domain.transcript.dto.TranscriptSegmentListResponse;
import com.moa.backend.domain.transcript.enums.SpeakerStatus;
import com.moa.backend.domain.transcript.enums.TranscriptStatus;
import com.moa.backend.domain.transcript.enums.TranscriptType;
import com.moa.backend.domain.transcript.service.TranscriptService;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.oauth.WebexMeetingClient;
import com.moa.backend.global.security.oauth.WebexTokenStore;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class MeetingAgentTest {

    @MockitoBean
    AgentCommandClient commands;
    @MockitoBean
    WebexMeetingClient webexMeetings;
    @MockitoBean
    MeetingEvents meetingEvents;

    @Autowired
    ProjectService projects;
    @Autowired
    ProjectMemberService members;
    @Autowired
    ProjectMeetingRegistrationService registration;
    @Autowired
    UserRepository users;
    @Autowired
    MeetingQueryService queries;
    @Autowired
    MeetingAgentService agent;
    @Autowired
    AgentEventService agentEvents;
    @Autowired
    TranscriptService transcripts;
    @Autowired
    MeetingCollectionService collection;
    @Autowired
    ParticipantService participants;
    @Autowired
    MeetingRepository meetings;
    @Autowired
    WebexTokenStore webexTokens;
    @Autowired
    StringRedisTemplate redis;
    @Autowired
    EntityManager database;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void joinLooksUpJoinUrlOnceAndSendsJoinCommand() {
        Long hostId = registerUser();
        Long memberId = registerUser();
        UUID meetingId = meetingWithMember(hostId, memberId, null);
        participants.joinMeeting(meetingId, memberId);
        String webexMeetingId = meetings.findById(meetingId).orElseThrow().getWebexMeetingId();
        when(commands.send(any(), anyString(), eq("JOIN"), any()))
                .thenReturn(new AgentCommandClient.CommandResult("c", true, null));

        try {
            assertError(ErrorCode.FORBIDDEN, () -> agent.join(meetingId, memberId));
            // Webex 토큰이 없으면 다시 로그인해야 한다
            assertError(ErrorCode.WEBEX_REAUTH_REQUIRED, () -> agent.join(meetingId, hostId));

            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            when(webexMeetings.getJoinUrl("webex-token", webexMeetingId)).thenReturn("https://example.webex.com/meet/x");
            MeetingAgentService.JoinResult started = agent.join(meetingId, hostId);
            assertTrue(started.started());
            assertEquals(AgentStatus.CONNECTING, started.response().agentStatus());

            Meeting meeting = meetings.findById(meetingId).orElseThrow();
            assertEquals("https://example.webex.com/meet/x", meeting.getWebexJoinUrl());
            assertNotNull(meeting.getAgentConnectionId());
            verify(commands).send(eq(meetingId), eq(meeting.getAgentConnectionId()), eq("JOIN"),
                    eq(Map.of("webexMeetingId", webexMeetingId, "joinDestination", "https://example.webex.com/meet/x")));

            // 입장 중이면 명령을 다시 보내지 않는다
            MeetingAgentService.JoinResult again = agent.join(meetingId, hostId);
            assertFalse(again.started());
            assertEquals(AgentStatus.CONNECTING, again.response().agentStatus());
            verify(commands, times(1)).send(any(), anyString(), anyString(), any());
            verify(webexMeetings, times(1)).getJoinUrl(anyString(), anyString());
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void joinLooksUpJoinUrlWithScheduledMeetingId() {
        Long hostId = registerUser();
        UUID meetingId = meetingWithMember(hostId, registerUser(), null, "4fed49727bd946e18d3d3a991cf3cf6b");
        when(commands.send(any(), anyString(), eq("JOIN"), any()))
                .thenReturn(new AgentCommandClient.CommandResult("c", true, null));

        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            // webexMeetingId(instanceId)는 Webex 회의 조회 API 가 받지 않으므로 예약 회의 ID 로 조회한다
            when(webexMeetings.getJoinUrl("webex-token", "4fed49727bd946e18d3d3a991cf3cf6b"))
                    .thenReturn("https://example.webex.com/meet/scheduled");

            assertTrue(agent.join(meetingId, hostId).started());
            assertEquals("https://example.webex.com/meet/scheduled",
                    meetings.findById(meetingId).orElseThrow().getWebexJoinUrl());
            verify(webexMeetings, times(1)).getJoinUrl(anyString(), anyString());
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void joinRejectedOrExpiredTokenLeavesAgentDisconnected() {
        Long hostId = registerUser();
        UUID meetingId = meetingWithMember(hostId, registerUser(), "https://example.webex.com/meet/saved");
        when(commands.send(any(), anyString(), eq("JOIN"), any()))
                .thenReturn(new AgentCommandClient.CommandResult("c", false, "AGENT_NOT_CONNECTED"));

        assertError(ErrorCode.AGENT_JOIN_REJECTED, () -> agent.join(meetingId, hostId));
        // 저장된 회의 주소가 있으면 Webex 를 조회하지 않는다
        verifyNoInteractions(webexMeetings);
    }

    @Test
    void agentEventsFollowCurrentConnection() {
        Long hostId = registerUser();
        UUID meetingId = meetingWithMember(hostId, registerUser(), "https://example.webex.com/meet/saved");
        when(commands.send(any(), anyString(), eq("JOIN"), any()))
                .thenReturn(new AgentCommandClient.CommandResult("c", true, null));
        agent.join(meetingId, hostId);
        String connectionId = meetings.findById(meetingId).orElseThrow().getAgentConnectionId();

        assertEquals("IGNORED", receive(meetingId, "old-connection", "AGENT_STATUS_CHANGED", Map.of("agentStatus", "CONNECTED")));
        assertEquals(AgentStatus.CONNECTING, detail(meetingId, hostId).getAgentStatus());

        assertNull(meetings.findById(meetingId).orElseThrow().getStartedAt());
        assertEquals("APPLIED", receive(meetingId, connectionId, "AGENT_STATUS_CHANGED", Map.of("agentStatus", "CONNECTED")));
        assertEquals(AgentStatus.CONNECTED, detail(meetingId, hostId).getAgentStatus());
        // AI 가 처음 들어온 때가 회의 시작 시각이고, 다시 연결돼도 바뀌지 않는다
        Instant startedAt = meetings.findById(meetingId).orElseThrow().getStartedAt();
        assertNotNull(startedAt);
        assertEquals("APPLIED", receive(meetingId, connectionId, "AGENT_STATUS_CHANGED", Map.of("agentStatus", "RECONNECTING")));
        assertEquals("APPLIED", receive(meetingId, connectionId, "AGENT_STATUS_CHANGED", Map.of("agentStatus", "CONNECTED")));
        assertEquals(startedAt, meetings.findById(meetingId).orElseThrow().getStartedAt());

        String eventId = UUID.randomUUID().toString();
        redis.opsForValue().set("moa:agent:event:" + eventId, "APPLIED", Duration.ofMinutes(1));
        try {
            assertEquals("DUPLICATE", agentEvents.receive(meetingId,
                    new AgentEventRequest(eventId, connectionId, "AGENT_STATUS_CHANGED", null, null, json.valueToTree(Map.of("agentStatus", "FAILED")))).disposition());
        } finally {
            redis.delete("moa:agent:event:" + eventId);
        }
        assertEquals(AgentStatus.CONNECTED, detail(meetingId, hostId).getAgentStatus());

        assertError(ErrorCode.INVALID_REQUEST, () -> receive(meetingId, connectionId, "AGENT_STATUS_CHANGED", Map.of("agentStatus", "WRITING")));
        assertError(ErrorCode.INVALID_REQUEST, () -> receive(meetingId, connectionId, "UNKNOWN", Map.of()));
        assertEquals("IGNORED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", Map.of("text", "안녕하세요")));

        // 수집 중에 봇이 나가면 수집을 멈춘다
        collection.decideConsent(meetingId, hostId, "ACCEPTED");
        collection.control(meetingId, hostId, "START");
        assertEquals("APPLIED", receive(meetingId, connectionId, "AGENT_STATUS_CHANGED",
                Map.of("agentStatus", "DISCONNECTED", "reasonCode", "ALONE_IN_MEETING")));
        MeetingDetailResponse left = detail(meetingId, hostId);
        assertEquals(AgentStatus.DISCONNECTED, left.getAgentStatus());
        assertEquals(VoiceCollectionStatus.STOPPED, left.getCollectionStatus());

        assertEquals("APPLIED", receive(meetingId, connectionId, "WEBEX_MEETING_ENDED", Map.of()));
        Meeting ended = meetings.findById(meetingId).orElseThrow();
        assertEquals(MeetingStatus.COMPLETED, ended.getMeetingStatus());
        assertNotNull(ended.getEndedAt());
        assertEquals("IGNORED", receive(meetingId, connectionId, "WEBEX_MEETING_ENDED", Map.of()));
        assertError(ErrorCode.MEETING_ALREADY_ENDED, () -> agent.join(meetingId, hostId));
    }

    @Test
    void savesBotSpeechOnceAndPublishesFinalAfterCommit() {
        Long hostId = registerUser();
        UUID meetingId = collectingMeeting(hostId);
        String connectionId = meetings.findById(meetingId).orElseThrow().getAgentConnectionId();
        String eventId = UUID.randomUUID().toString();
        String utteranceId = UUID.randomUUID().toString();
        Map<String, Object> speech = new java.util.HashMap<>(speech(utteranceId));
        speech.put("speakerDisplayName", "Webex 화자");
        Long epoch = meetings.findById(meetingId).orElseThrow().getProcessingEpoch();
        Map<String, Object> eventBody = Map.of("eventId", eventId, "agentConnectionId", connectionId,
                "type", "TRANSCRIPT_SEGMENT", "processingEpoch", epoch, "occurredAt", Instant.now().toString(), "payload", speech);
        AgentEventRequest event = json.readValue(json.writeValueAsString(eventBody), AgentEventRequest.class);

        assertEquals("IGNORED", receive(meetingId, "old", "TRANSCRIPT_SEGMENT", speech));
        int before = TransactionSynchronizationManager.getSynchronizations().size();
        assertEquals("APPLIED", agentEvents.receive(meetingId, event).disposition());
        database.flush();
        database.clear();
        assertEquals("DUPLICATE", agentEvents.receive(meetingId, event).disposition());
        assertEquals("DUPLICATE", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", speech));
        verifyNoInteractions(meetingEvents);

        // 테스트 트랜잭션은 롤백하므로 이번 전사에 등록된 커밋 콜백만 실행한다.
        List<TransactionSynchronization> callbacks = TransactionSynchronizationManager.getSynchronizations();
        assertEquals(before + 1, callbacks.size());
        callbacks.getLast().afterCommit();
        verify(meetingEvents).publish(eq(meetingId), eq("TRANSCRIPT_FINAL"), argThat(data -> {
            JsonNode payload = json.valueToTree(data).path("payload");
            JsonNode segment = payload.path("segment");
            return utteranceId.equals(payload.path("utteranceId").asString())
                    && segment.path("segmentId").isString() && segment.path("seq").asInt() == 1
                    && segment.path("speakerParticipantId").isNull()
                    && "Webex 화자".equals(segment.path("speakerDisplayName").asString())
                    && "SPEECH".equals(segment.path("transcriptType").asString())
                    && "FINAL".equals(segment.path("transcriptStatus").asString());
        }));

        assertEquals("APPLIED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", speech("next")));
        List<TranscriptSegment> rows = database.createQuery("""
                select s from TranscriptSegment s where s.meetingId = :meetingId order by s.seq
                """, TranscriptSegment.class).setParameter("meetingId", meetingId).getResultList();
        assertEquals(List.of(1, 2), rows.stream().map(TranscriptSegment::getSeq).toList());
        TranscriptSegment first = rows.getFirst();
        assertEquals(eventId, first.getEventId());
        assertEquals(utteranceId, first.getUtteranceId());
        assertEquals("회의를 시작합니다.", first.getText());
        assertEquals("Webex 화자", first.getSpeakerDisplayName());
        assertNull(rows.getLast().getSpeakerDisplayName());
        assertEquals(SpeakerStatus.UNKNOWN, first.getSpeakerStatus());
        assertEquals(TranscriptStatus.ACTIVE, first.getTranscriptStatus());
        assertEquals(TranscriptType.MEETING_SPEECH, first.getTranscriptType());
        collection.control(meetingId, hostId, "PAUSE");
        assertEquals("IGNORED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", speech("paused")));
        collection.control(meetingId, hostId, "RESUME");
        AgentEventRequest stale = new AgentEventRequest(UUID.randomUUID().toString(), connectionId,
                "TRANSCRIPT_SEGMENT", epoch, null, json.valueToTree(speech("stale")));
        assertEquals("IGNORED", agentEvents.receive(meetingId, stale).disposition());
    }

    @Test
    void listsSpeechChronologicallyAndRecoversBySequence() {
        Long hostId = registerUser();
        UUID meetingId = collectingMeeting(hostId);
        String connectionId = meetings.findById(meetingId).orElseThrow().getAgentConnectionId();

        Map<String, Object> later = Map.of("utteranceId", "later", "text", "나중 발화",
                "startedAt", "2026-01-01T00:00:02Z", "endedAt", "2026-01-01T00:00:03Z",
                "speakerDisplayName", "Webex 게스트");
        assertEquals("APPLIED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", later));
        assertEquals("APPLIED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", speech("earlier")));
        Map<String, Object> identified = new java.util.HashMap<>(speech("same-time"));
        identified.put("speakerWebexUserId", users.findById(hostId).orElseThrow().getWebexUserId());
        identified.put("speakerDisplayName", "Webex 호스트");
        assertEquals("APPLIED", receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", identified));

        TranscriptSegmentListResponse first = transcripts.listSegments(meetingId, hostId, null, null, 1);
        assertEquals(2, first.getItems().getFirst().getSeq());
        assertNotNull(first.getNextCursor());
        assertNull(first.getNextAfterSeq());
        assertNull(first.getItems().getFirst().getSpeakerParticipantId());
        assertNull(first.getItems().getFirst().getSpeakerDisplayName());
        assertEquals("UNKNOWN", first.getItems().getFirst().getSpeakerStatus());

        TranscriptSegmentListResponse second = transcripts.listSegments(meetingId, hostId, first.getNextCursor(), null, 200);
        assertEquals(List.of(3, 1), second.getItems().stream().map(segment -> segment.getSeq()).toList());
        assertEquals("ESTIMATED", second.getItems().getFirst().getSpeakerStatus());
        assertEquals("Webex 호스트", second.getItems().getFirst().getSpeakerDisplayName());
        assertEquals("Webex 게스트", second.getItems().getLast().getSpeakerDisplayName());
        assertEquals(participants.requireParticipant(meetingId, hostId).getId().toString(),
                second.getItems().getFirst().getSpeakerParticipantId());
        assertNull(second.getNextCursor());

        TranscriptSegmentListResponse recovery = transcripts.listSegments(meetingId, hostId, null, 1, 1);
        assertEquals(2, recovery.getItems().getFirst().getSeq());
        assertEquals(2, recovery.getNextAfterSeq());
        assertTrue(transcripts.listSegments(meetingId, hostId, null, 3, 20).getItems().isEmpty());
        Long outsiderId = registerUser();
        assertError(ErrorCode.FORBIDDEN, () -> transcripts.listSegments(meetingId, outsiderId, null, null, 20));
    }

    @Test
    void rejectsReversedSpeechInterval() {
        UUID meetingId = collectingMeeting(registerUser());
        String connectionId = meetings.findById(meetingId).orElseThrow().getAgentConnectionId();
        Map<String, Object> invalid = new java.util.HashMap<>(speech("invalid"));
        invalid.put("endedAt", "2026-01-01T00:00:00Z");
        assertError(ErrorCode.INVALID_REQUEST, () -> receive(meetingId, connectionId, "TRANSCRIPT_SEGMENT", invalid));
    }

    private UUID collectingMeeting(Long hostId) {
        UUID meetingId = meetingWithMember(hostId, registerUser(), "https://example.webex.com/meet/saved");
        Meeting meeting = meetings.findById(meetingId).orElseThrow();
        meeting.startAgentConnection(UUID.randomUUID().toString());
        meeting.changeAgentStatus(AgentStatus.CONNECTED);
        collection.decideConsent(meetingId, hostId, "ACCEPTED");
        collection.control(meetingId, hostId, "START");
        return meetingId;
    }

    private Map<String, Object> speech(String utteranceId) {
        return Map.of("utteranceId", utteranceId, "text", "회의를 시작합니다.",
                "startedAt", "2026-01-01T00:00:01Z", "endedAt", "2026-01-01T00:00:02Z");
    }

    private String receive(UUID meetingId, String connectionId, String type, Map<String, Object> payload) {
        Long epoch = meetings.findById(meetingId).orElseThrow().getProcessingEpoch();
        String disposition = agentEvents.receive(meetingId,
                new AgentEventRequest(UUID.randomUUID().toString(), connectionId, type, epoch, null, json.valueToTree(payload))).disposition();
        database.flush();
        database.clear();
        return disposition;
    }

    private MeetingDetailResponse detail(UUID meetingId, Long userId) {
        database.flush();
        database.clear();
        return queries.getMeeting(meetingId, userId);
    }

    private UUID meetingWithMember(Long hostId, Long memberId, String joinUrl) {
        return meetingWithMember(hostId, memberId, joinUrl, null);
    }

    private UUID meetingWithMember(Long hostId, Long memberId, String joinUrl, String scheduledMeetingId) {
        Long projectId = Long.valueOf(projects.createProject(hostId, "AI 입장").getProjectId());
        members.addMembers(projectId, hostId, List.of(users.findById(memberId).orElseThrow().getEmail()));
        return registration.registerMeeting(projectId, hostId,
                new MeetingRegistrationRequest("webex-" + UUID.randomUUID(), "AI 회의", joinUrl, scheduledMeetingId))
                .getMeetingId();
    }

    private void assertError(ErrorCode expected, Runnable call) {
        assertEquals(expected, assertThrows(CustomException.class, call::run).getErrorCode());
    }

    private Long registerUser() {
        String subject = UUID.randomUUID().toString();
        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", subject);
        User user = users.findForSignup("test", subject).orElseThrow();
        user.agreeToTerms(false);
        return user.getId();
    }
}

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
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.domain.project.service.ProjectMeetingRegistrationService;
import com.moa.backend.domain.project.service.ProjectMemberService;
import com.moa.backend.domain.project.service.ProjectService;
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

        assertEquals("APPLIED", receive(meetingId, connectionId, "AGENT_STATUS_CHANGED", Map.of("agentStatus", "CONNECTED")));
        assertEquals(AgentStatus.CONNECTED, detail(meetingId, hostId).getAgentStatus());

        String eventId = UUID.randomUUID().toString();
        redis.opsForValue().set("moa:agent:event:" + eventId, "APPLIED", Duration.ofMinutes(1));
        try {
            assertEquals("DUPLICATE", agentEvents.receive(meetingId,
                    new AgentEventRequest(eventId, connectionId, "AGENT_STATUS_CHANGED", null, json.valueToTree(Map.of("agentStatus", "FAILED")))).disposition());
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

    private String receive(UUID meetingId, String connectionId, String type, Map<String, Object> payload) {
        String disposition = agentEvents.receive(meetingId,
                new AgentEventRequest(UUID.randomUUID().toString(), connectionId, type, null, json.valueToTree(payload))).disposition();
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
        Long projectId = Long.valueOf(projects.createProject(hostId, "AI 입장").getProjectId());
        members.addMembers(projectId, hostId, List.of(users.findById(memberId).orElseThrow().getEmail()));
        return registration.registerMeeting(projectId, hostId,
                new MeetingRegistrationRequest("webex-" + UUID.randomUUID(), "AI 회의", joinUrl)).getMeetingId();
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

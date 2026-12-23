package com.moa.backend.domain.meeting;

import com.moa.backend.domain.meeting.dto.MeetingInviteResponse;
import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.service.MeetingEvents;
import com.moa.backend.domain.meeting.service.MeetingInviteService;
import com.moa.backend.domain.project.service.ProjectMeetingRegistrationService;
import com.moa.backend.domain.project.service.ProjectService;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.oauth.WebexMeetingClient;
import com.moa.backend.global.security.oauth.WebexTokenStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** 회의 등록과 초대 링크 만들기가 AI 입장 전에도 Webex 참가 주소를 받아 오는지 (moa_backend#34) */
@SpringBootTest
@Transactional
class MeetingJoinUrlLookupTest {

    private static final String JOIN_URL = "https://example.webex.com/meet/lookup";

    @MockitoBean
    WebexMeetingClient webexMeetings;
    @MockitoBean
    MeetingEvents meetingEvents;

    @Autowired
    ProjectService projects;
    @Autowired
    ProjectMeetingRegistrationService registration;
    @Autowired
    MeetingInviteService invites;
    @Autowired
    MeetingRepository meetings;
    @Autowired
    UserRepository users;
    @Autowired
    WebexTokenStore webexTokens;

    @Test
    void registrationLooksUpJoinUrlWithSavedToken() {
        Long hostId = registerUser();
        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            when(webexMeetings.getJoinUrl(eq("webex-token"), anyString())).thenReturn(JOIN_URL);

            UUID meetingId = register(hostId, null);

            assertEquals(JOIN_URL, meetings.findById(meetingId).orElseThrow().getWebexJoinUrl());
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void registrationSucceedsWhenLookupFails() {
        Long hostId = registerUser();
        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            when(webexMeetings.getJoinUrl(eq("webex-token"), anyString())).thenThrow(new RestClientException("404"));

            UUID meetingId = register(hostId, null);

            assertNull(meetings.findById(meetingId).orElseThrow().getWebexJoinUrl());
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void registrationWithJoinUrlDoesNotLookUp() {
        Long hostId = registerUser();
        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            register(hostId, "https://example.webex.com/meet/sent");
            verifyNoInteractions(webexMeetings);
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void inviteLooksUpJoinUrlBeforeAgentJoin() {
        Long hostId = registerUser();
        // 토큰 없이 등록해서 참가 주소가 비어 있는 회의
        UUID meetingId = register(hostId, null);
        assertNull(meetings.findById(meetingId).orElseThrow().getWebexJoinUrl());

        // 토큰이 없으면 다시 로그인해야 한다
        assertError(ErrorCode.WEBEX_REAUTH_REQUIRED, () -> invites.createInvite(meetingId, hostId));

        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            when(webexMeetings.getJoinUrl(eq("webex-token"), anyString())).thenReturn(JOIN_URL);

            MeetingInviteResponse first = invites.createInvite(meetingId, hostId);
            assertTrue(first.inviteUrl().contains("/join/"));
            assertEquals(JOIN_URL, meetings.findById(meetingId).orElseThrow().getWebexJoinUrl());

            // 한 번 받은 주소는 저장돼 다시 조회하지 않는다
            invites.createInvite(meetingId, hostId);
            verify(webexMeetings, times(1)).getJoinUrl(anyString(), anyString());
        } finally {
            webexTokens.delete(hostId);
        }
    }

    @Test
    void inviteFailsWhenWebexHasNoMeeting() {
        Long hostId = registerUser();
        UUID meetingId = register(hostId, null);
        try {
            webexTokens.save(hostId, "webex-token", Instant.now().plus(Duration.ofHours(1)));
            when(webexMeetings.getJoinUrl(eq("webex-token"), anyString())).thenThrow(new RestClientException("404"));

            assertError(ErrorCode.WEBEX_JOIN_URL_UNAVAILABLE, () -> invites.createInvite(meetingId, hostId));
        } finally {
            webexTokens.delete(hostId);
        }
    }

    private UUID register(Long hostId, String joinUrl) {
        Long projectId = Long.valueOf(projects.createProject(hostId, "초대 링크").getProjectId());
        return registration.registerMeeting(projectId, hostId,
                        new MeetingRegistrationRequest("webex-" + UUID.randomUUID(), "초대 회의", joinUrl, null))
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

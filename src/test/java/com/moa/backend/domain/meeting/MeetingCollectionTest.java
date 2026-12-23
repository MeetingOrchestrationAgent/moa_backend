package com.moa.backend.domain.meeting;

import com.moa.backend.domain.meeting.dto.CollectionResponse;
import com.moa.backend.domain.meeting.dto.ConsentResponse;
import com.moa.backend.domain.meeting.dto.MeetingDetailResponse;
import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.enums.ConsentStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.service.MeetingCollectionService;
import com.moa.backend.domain.meeting.service.AgentCommandClient;
import com.moa.backend.domain.meeting.service.MeetingLifecycleService;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.domain.project.service.ProjectMeetingRegistrationService;
import com.moa.backend.domain.project.service.ProjectMemberService;
import com.moa.backend.domain.project.service.ProjectService;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class MeetingCollectionTest {

    @MockitoBean
    AgentCommandClient commands;

    private final ProjectService projects;
    private final ProjectMemberService members;
    private final ProjectMeetingRegistrationService registration;
    private final UserRepository users;
    private final MeetingQueryService queries;
    private final MeetingCollectionService collection;
    private final ParticipantService participants;
    private final MeetingLifecycleService lifecycle;
    private final EntityManager database;

    MeetingCollectionTest(ApplicationContext context) {
        projects = context.getBean(ProjectService.class);
        members = context.getBean(ProjectMemberService.class);
        registration = context.getBean(ProjectMeetingRegistrationService.class);
        users = context.getBean(UserRepository.class);
        queries = context.getBean(MeetingQueryService.class);
        collection = context.getBean(MeetingCollectionService.class);
        participants = context.getBean(ParticipantService.class);
        lifecycle = context.getBean(MeetingLifecycleService.class);
        database = context.getBean(EntityManager.class);
    }

    @Test
    void collectionNeedsConnectedAgentAndEveryonesConsent() {
        Long hostId = registerUser();
        Long memberId = registerUser();
        UUID meetingId = meetingWithMember(hostId, memberId);

        MeetingDetailResponse initial = queries.getMeeting(meetingId, hostId);
        assertEquals(VoiceCollectionStatus.STOPPED, initial.getCollectionStatus());
        assertEquals(ConsentStatus.PENDING, initial.getMyConsent());
        assertFalse(initial.isConsentSatisfied());

        assertError(ErrorCode.AGENT_NOT_CONNECTED, () -> collection.control(meetingId, hostId, "START"));
        connectAgent(meetingId);
        assertError(ErrorCode.CONSENT_REQUIRED, () -> collection.control(meetingId, hostId, "START"));

        ConsentResponse accepted = collection.decideConsent(meetingId, hostId, "ACCEPTED");
        assertEquals(ConsentStatus.ACCEPTED, accepted.myConsent());
        assertTrue(accepted.consentSatisfied());
        assertEquals(new CollectionResponse(VoiceCollectionStatus.COLLECTING, true), collection.control(meetingId, hostId, "START"));
        // 이미 수집 중이면 그대로 돌려준다
        assertEquals(VoiceCollectionStatus.COLLECTING, collection.control(meetingId, hostId, "RESUME").collectionStatus());

        // 수집 중에 미동의 참가자가 들어오면 동의를 기다린다
        participants.joinMeeting(meetingId, memberId);
        MeetingDetailResponse waiting = queries.getMeeting(meetingId, hostId);
        assertEquals(VoiceCollectionStatus.WAITING_CONSENT, waiting.getCollectionStatus());
        assertFalse(waiting.isConsentSatisfied());
        assertError(ErrorCode.FORBIDDEN, () -> collection.control(meetingId, memberId, "RESUME"));
        assertError(ErrorCode.INVALID_COLLECTION_STATE, () -> collection.control(meetingId, hostId, "PAUSE"));
        assertError(ErrorCode.CONSENT_REQUIRED, () -> collection.control(meetingId, hostId, "RESUME"));

        // 동의가 모여도 재개는 관리자가 한다
        ConsentResponse memberAccepted = collection.decideConsent(meetingId, memberId, "ACCEPTED");
        assertEquals(VoiceCollectionStatus.WAITING_CONSENT, memberAccepted.collectionStatus());
        assertTrue(memberAccepted.consentSatisfied());
        assertEquals(VoiceCollectionStatus.COLLECTING, collection.control(meetingId, hostId, "RESUME").collectionStatus());

        assertEquals(VoiceCollectionStatus.PAUSED, collection.control(meetingId, hostId, "PAUSE").collectionStatus());
        assertError(ErrorCode.INVALID_COLLECTION_STATE, () -> collection.control(meetingId, hostId, "START"));
        assertEquals(VoiceCollectionStatus.COLLECTING, collection.control(meetingId, hostId, "RESUME").collectionStatus());
    }

    @Test
    void revokingStopsCollectionAndEndedMeetingRejectsChanges() {
        Long hostId = registerUser();
        Long memberId = registerUser();
        UUID meetingId = meetingWithMember(hostId, memberId);
        participants.joinMeeting(meetingId, memberId);
        connectAgent(meetingId);
        collection.decideConsent(meetingId, hostId, "ACCEPTED");
        collection.decideConsent(meetingId, memberId, "ACCEPTED");
        collection.control(meetingId, hostId, "START");

        ConsentResponse revoked = collection.decideConsent(meetingId, memberId, "REVOKED");
        assertEquals(ConsentStatus.REVOKED, revoked.myConsent());
        assertEquals(VoiceCollectionStatus.WAITING_CONSENT, revoked.collectionStatus());
        assertFalse(revoked.consentSatisfied());
        assertEquals(ConsentStatus.REVOKED, queries.getMeeting(meetingId, memberId).getMyConsent());

        assertError(ErrorCode.INVALID_REQUEST, () -> collection.decideConsent(meetingId, memberId, "PENDING"));
        assertError(ErrorCode.INVALID_REQUEST, () -> collection.decideConsent(meetingId, memberId, null));
        assertError(ErrorCode.INVALID_REQUEST, () -> collection.control(meetingId, hostId, "STOP"));

        lifecycle.endMeeting(meetingId, hostId);
        assertEquals(VoiceCollectionStatus.STOPPED, queries.getMeeting(meetingId, hostId).getCollectionStatus());
        assertError(ErrorCode.MEETING_ALREADY_ENDED, () -> collection.decideConsent(meetingId, memberId, "ACCEPTED"));
        assertError(ErrorCode.MEETING_ALREADY_ENDED, () -> collection.control(meetingId, hostId, "START"));
    }

    private UUID meetingWithMember(Long hostId, Long memberId) {
        Long projectId = Long.valueOf(projects.createProject(hostId, "수집 동의").getProjectId());
        members.addMembers(projectId, hostId, List.of(users.findById(memberId).orElseThrow().getEmail()));
        return registration.registerMeeting(projectId, hostId,
                new MeetingRegistrationRequest("webex-" + UUID.randomUUID(), "수집 회의", null, null)).getMeetingId();
    }

    private void connectAgent(UUID meetingId) {
        database.flush();
        database.createNativeQuery("update meeting set agent_status = 'CONNECTED' where meeting_id = :id")
                .setParameter("id", meetingId).executeUpdate();
        database.clear();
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

package com.moa.backend.domain.meeting;

import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class MeetingByWebexTest {

    private final ProjectService projects;
    private final ProjectMemberService members;
    private final UserRepository users;
    private final MeetingQueryService queries;
    private final EntityManager database;

    MeetingByWebexTest(ApplicationContext context) {
        projects = context.getBean(ProjectService.class);
        members = context.getBean(ProjectMemberService.class);
        users = context.getBean(UserRepository.class);
        queries = context.getBean(MeetingQueryService.class);
        database = context.getBean(EntityManager.class);
    }

    @Test
    void projectMembersFindRegisteredMeetingByWebexId() {
        Long ownerId = registerUser();
        Long memberId = registerUser();
        Long projectId = Long.valueOf(projects.createProject(ownerId, "Webex 조회").getProjectId());
        members.addMembers(projectId, ownerId, List.of(users.findById(memberId).orElseThrow().getEmail()));
        String webexMeetingId = "webex-" + UUID.randomUUID();
        UUID meetingId = insertMeeting(projectId, webexMeetingId);

        MeetingResponse forOwner = queries.findByWebex(webexMeetingId, ownerId);
        assertEquals(meetingId, forOwner.getMeetingId());
        assertEquals(projectId.toString(), forOwner.getProjectId());
        assertEquals(webexMeetingId, forOwner.getWebexMeetingId());
        // 참가 기록이 없는 프로젝트 멤버도 찾을 수 있어야 A21 로 참가를 등록할 수 있다.
        assertEquals(meetingId, queries.findByWebex(webexMeetingId, memberId).getMeetingId());
        assertEquals(meetingId, queries.findByWebex("  " + webexMeetingId + " ", memberId).getMeetingId());
    }

    @Test
    void unregisteredMeetingAndOutsidersGetSameNotFound() {
        Long ownerId = registerUser();
        Long outsiderId = registerUser();
        Long projectId = Long.valueOf(projects.createProject(ownerId, "Webex 조회 권한").getProjectId());
        String webexMeetingId = "webex-" + UUID.randomUUID();
        insertMeeting(projectId, webexMeetingId);

        assertError(ErrorCode.MEETING_NOT_FOUND, () -> queries.findByWebex(webexMeetingId, outsiderId));
        assertError(ErrorCode.MEETING_NOT_FOUND, () -> queries.findByWebex("webex-unknown-" + UUID.randomUUID(), ownerId));
        assertError(ErrorCode.INVALID_REQUEST, () -> queries.findByWebex(" ", ownerId));
        assertError(ErrorCode.INVALID_REQUEST, () -> queries.findByWebex(null, ownerId));
    }

    private void assertError(ErrorCode expected, Runnable call) {
        assertEquals(expected, assertThrows(CustomException.class, call::run).getErrorCode());
    }

    private UUID insertMeeting(Long projectId, String webexMeetingId) {
        UUID meetingId = UUID.randomUUID();
        database.createNativeQuery("""
                        insert into meeting (meeting_id, project_id, webex_meeting_id, title, meeting_status, agent_status)
                        values (:id, :projectId, :webexMeetingId, '테스트 회의', 'IN_PROGRESS', 'DISCONNECTED')
                        """)
                .setParameter("id", meetingId).setParameter("projectId", projectId)
                .setParameter("webexMeetingId", webexMeetingId).executeUpdate();
        return meetingId;
    }

    private Long registerUser() {
        String subject = UUID.randomUUID().toString();
        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", subject);
        User user = users.findForSignup("test", subject).orElseThrow();
        user.agreeToTerms(false);
        return user.getId();
    }
}

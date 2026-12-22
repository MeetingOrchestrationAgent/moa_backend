package com.moa.backend.domain.project;

import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.meeting.dto.MeetingListResponse;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.project.dto.ProjectListResponse;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.project.repository.ProjectRepository;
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
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProjectServiceTest {

    private final ProjectService projects;
    private final ProjectMemberService members;
    private final UserRepository users;

    ProjectServiceTest(ApplicationContext context) {
        projects = context.getBean(ProjectService.class);
        members = context.getBean(ProjectMemberService.class);
        users = context.getBean(UserRepository.class);
    }

    @Test
    void meetingQueriesRespectRecordedParticipation(ApplicationContext context) {
        Long ownerId = registerUser();
        Long memberId = registerUser();
        Long projectId = Long.valueOf(projects.createProject(ownerId, "회의 조회").getProjectId());
        members.addMembers(projectId, ownerId, List.of(emailFor(memberId)));
        EntityManager database = context.getBean(EntityManager.class);
        UUID activeMeetingId = insertMeeting(database, projectId, "IN_PROGRESS");
        UUID completedMeetingId = insertMeeting(database, projectId, "COMPLETED");
        insertMeeting(database, projectId, "IN_PROGRESS");
        insertParticipant(database, activeMeetingId, projectId, ownerId);
        insertParticipant(database, completedMeetingId, projectId, ownerId);

        MeetingQueryService queries = context.getBean(MeetingQueryService.class);
        MeetingListResponse firstPage = queries.listMeetings(projectId, ownerId, null, 1, null);
        MeetingListResponse secondPage = queries.listMeetings(projectId, ownerId, firstPage.nextCursor(), 1, null);
        assertNull(secondPage.nextCursor());
        assertEquals(Set.of(activeMeetingId, completedMeetingId), Set.of(
                firstPage.items().getFirst().getMeetingId(), secondPage.items().getFirst().getMeetingId()));
        assertEquals(completedMeetingId, queries.listMeetings(projectId, ownerId, null, 20, "COMPLETED")
                .items().getFirst().getMeetingId());
        assertTrue(queries.listMeetings(projectId, memberId, null, 20, null).items().isEmpty());
        assertEquals(activeMeetingId, queries.getMeeting(activeMeetingId, ownerId).getMeetingId());
        assertNull(queries.listParticipants(activeMeetingId, ownerId, null, 20).items().getFirst().getIsPresent());
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(CustomException.class,
                () -> queries.getMeeting(activeMeetingId, memberId)).getErrorCode());
    }

    private UUID insertMeeting(EntityManager database, Long projectId, String status) {
        UUID meetingId = UUID.randomUUID();
        database.createNativeQuery("insert into meeting (meeting_id, project_id, meeting_status) values (:id, :projectId, :status)")
                .setParameter("id", meetingId).setParameter("projectId", projectId).setParameter("status", status)
                .executeUpdate();
        return meetingId;
    }

    private void insertParticipant(EntityManager database, UUID meetingId, Long projectId, Long userId) {
        database.createNativeQuery("""
                insert into participant (meeting_id, project_id, user_id, role, first_joined_at)
                values (:meetingId, :projectId, :userId, 'HOST', CURRENT_TIMESTAMP)
                """).setParameter("meetingId", meetingId).setParameter("projectId", projectId)
                .setParameter("userId", userId).executeUpdate();
    }

    @Test
    void deletionOnlyRemovesSelectedProject(ApplicationContext context) {
        Long ownerId = registerUser();
        String firstId = projects.createProject(ownerId, "첫 번째").getProjectId();
        Long nextId = Long.valueOf(projects.createProject(ownerId, "두 번째").getProjectId());
        ProjectListResponse page = projects.listProjects(ownerId, null, 1);
        assertEquals(nextId.toString(), page.items().getFirst().getProjectId());
        assertEquals(firstId, projects.listProjects(ownerId, page.nextCursor(), 1).items().getFirst().getProjectId());

        EntityManager entityManager = context.getBean(EntityManager.class);
        entityManager.createNativeQuery("insert into meeting (meeting_id, project_id) values (:id, :projectId)")
                .setParameter("id", UUID.randomUUID()).setParameter("projectId", nextId).executeUpdate();
        projects.deleteProject(nextId, ownerId);
        entityManager.flush();
        entityManager.clear();

        assertFalse(context.getBean(ProjectRepository.class).existsById(nextId));
        assertFalse(context.getBean(ProjectMemberRepository.class).existsById(new ProjectMemberId(nextId, ownerId)));
        assertEquals(0L, entityManager.createQuery("select count(m) from Meeting m where m.projectId = :id", Long.class)
                .setParameter("id", nextId).getSingleResult());
        assertEquals(firstId, projects.listProjects(ownerId, null, 1).items().getFirst().getProjectId());
    }

    private String emailFor(Long userId) {
        return users.findById(userId).orElseThrow().getEmail();
    }

    private Long registerUser() {
        String subject = UUID.randomUUID().toString();
        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", subject);
        User user = users.findForSignup("test", subject).orElseThrow();
        user.agreeToTerms(false);
        return user.getId();
    }
}

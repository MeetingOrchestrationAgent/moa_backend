package com.moa.backend.domain.project;

import com.moa.backend.domain.meeting.repository.ParticipantRepository;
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

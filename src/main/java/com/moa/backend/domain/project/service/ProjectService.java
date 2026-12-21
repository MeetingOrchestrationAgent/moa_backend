package com.moa.backend.domain.project.service;

import com.moa.backend.domain.project.dto.ProjectListResponse;
import com.moa.backend.domain.project.dto.ProjectResponse;
import com.moa.backend.domain.project.entity.Project;
import com.moa.backend.domain.project.entity.ProjectMember;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.domain.project.repository.ProjectDeletionRepository;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.project.repository.ProjectRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_PAGE_SIZE = 100;

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectDeletionRepository deletionRepository;

    @Transactional
    public ProjectResponse createProject(Long userId, String name) {
        String projectName = validateName(name);

        Project project = projectRepository.save(new Project(projectName, userId));
        memberRepository.save(new ProjectMember(project.getId(), userId, ProjectRole.OWNER));
        return new ProjectResponse(project, ProjectRole.OWNER);
    }

    public ProjectListResponse listProjects(Long userId, String cursor, int size) {
        Long beforeId = decodeCursor(cursor, size);
        List<ProjectResponse> projects = projectRepository.findMyProjects(userId, beforeId, PageRequest.of(0, size + 1));
        if (projects.size() <= size) {
            return new ProjectListResponse(projects, null);
        }

        List<ProjectResponse> items = projects.subList(0, size);
        return new ProjectListResponse(items, encodeCursor(items.getLast().getProjectId()));
    }

    public ProjectResponse getProject(Long projectId, Long userId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new CustomException(ErrorCode.PROJECT_NOT_FOUND));
        return new ProjectResponse(project, requireMember(projectId, userId).getRole());
    }

    @Transactional
    public ProjectResponse renameProject(Long projectId, Long userId, String name) {
        Project project = lockProject(projectId);
        ProjectRole role = requireManager(projectId, userId);
        project.rename(validateName(name));
        return new ProjectResponse(project, role);
    }

    @Transactional
    public void deleteProject(Long projectId, Long userId) {
        Project project = lockProject(projectId);
        requireOwner(projectId, userId);

        deletionRepository.deleteRelatedRecords(projectId);
        projectRepository.delete(project);
    }

    Project lockProject(Long projectId) {
        return projectRepository.findLockedById(projectId)
                .orElseThrow(() -> new CustomException(ErrorCode.PROJECT_NOT_FOUND));
    }

    ProjectMember requireMember(Long projectId, Long userId) {
        return memberRepository.findByIdAndRemovedAtIsNull(new ProjectMemberId(projectId, userId))
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
    }

    ProjectRole requireManager(Long projectId, Long userId) {
        ProjectRole role = requireMember(projectId, userId).getRole();
        if (role != ProjectRole.OWNER) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return role;
    }

    void requireOwner(Long projectId, Long userId) {
        if (requireMember(projectId, userId).getRole() != ProjectRole.OWNER) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    private String validateName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > MAX_NAME_LENGTH) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return name.strip();
    }

    Long decodeCursor(String cursor, int size) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        if (cursor == null) {
            return null;
        }

        try {
            byte[] bytes = Base64.getUrlDecoder().decode(cursor);
            long id = Long.parseLong(new String(bytes, StandardCharsets.US_ASCII));
            if (id < 1) {
                throw new CustomException(ErrorCode.INVALID_REQUEST);
            }
            return id;
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    String encodeCursor(String id) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.US_ASCII));
    }
}

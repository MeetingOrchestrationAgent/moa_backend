package com.moa.backend.domain.project.service;

import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import com.moa.backend.domain.project.entity.ProjectJoinRequest;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;
import com.moa.backend.domain.project.repository.ProjectJoinRequestRepository;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectJoinRequestService {

    private final ProjectService projectService;
    private final ProjectMemberService memberService;
    private final ProjectMemberRepository memberRepository;
    private final ProjectJoinRequestRepository requestRepository;
    private final UserRepository userRepository;

    public ProjectJoinRequestStatus findLatestStatus(Long projectId, Long userId) {
        return requestRepository.findFirstByProjectIdAndUserIdOrderByIdDesc(projectId, userId)
                .map(ProjectJoinRequest::getStatus)
                .filter(status -> status != ProjectJoinRequestStatus.APPROVED)
                .orElse(null);
    }

    @Transactional
    public ProjectJoinRequestResponse requestJoin(Long projectId, Long userId) {
        projectService.lockProject(projectId);
        ProjectMemberId membershipId = new ProjectMemberId(projectId, userId);

        if (memberRepository.findByIdAndRemovedAtIsNull(membershipId).isPresent()) {
            throw new CustomException(ErrorCode.MEMBER_ALREADY_EXISTS);
        }

        ProjectJoinRequest request = requestRepository.findFirstByProjectIdAndUserIdOrderByIdDesc(projectId, userId)
                .filter(previous -> previous.getStatus() != ProjectJoinRequestStatus.APPROVED)
                .orElseGet(() -> requestRepository.save(new ProjectJoinRequest(projectId, userId)));

        return toResponse(request);
    }

    public List<ProjectJoinRequestResponse> listPendingRequests(Long projectId, Long requesterId) {
        projectService.requireOwner(projectId, requesterId);
        return requestRepository.findRequests(projectId, ProjectJoinRequestStatus.PENDING);
    }

    @Transactional
    public ProjectJoinRequestResponse decide(Long projectId, Long requestId, Long requesterId, ProjectJoinRequestStatus status) {
        if (status != ProjectJoinRequestStatus.APPROVED && status != ProjectJoinRequestStatus.REJECTED) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        projectService.lockProject(projectId);
        projectService.requireOwner(projectId, requesterId);

        ProjectJoinRequest request = requestRepository.findByIdAndProjectId(requestId, projectId)
                .orElseThrow(() -> new CustomException(ErrorCode.PROJECT_JOIN_REQUEST_NOT_FOUND));

        if (request.getStatus() == status) {
            return toResponse(request);
        }
        if (request.getStatus() != ProjectJoinRequestStatus.PENDING) {
            throw new CustomException(ErrorCode.PROJECT_JOIN_REQUEST_ALREADY_DECIDED);
        }
        if (status == ProjectJoinRequestStatus.APPROVED) {
            memberService.registerMember(projectId, request.getUserId());
        }

        request.decide(status);
        return toResponse(request);
    }

    private ProjectJoinRequestResponse toResponse(ProjectJoinRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_USER_NOT_FOUND));

        return new ProjectJoinRequestResponse(request, user.getName(), user.getEmail());
    }
}

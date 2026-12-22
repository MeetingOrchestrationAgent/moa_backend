package com.moa.backend.domain.project.service;

import com.moa.backend.domain.project.dto.MemberListResponse;
import com.moa.backend.domain.project.dto.MemberRegistrationResult;
import com.moa.backend.domain.project.dto.MemberResponse;
import com.moa.backend.domain.project.entity.ProjectMember;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectMemberService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[^@\\s]+@[^@\\s]+");

    private final ProjectService projectService;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public MemberListResponse listMembers(Long projectId, Long requesterId, String cursor, int size) {
        projectService.requireMember(projectId, requesterId);
        Long beforeId = projectService.decodeCursor(cursor, size);
        List<MemberResponse> members = memberRepository.findMembers(projectId, beforeId, PageRequest.of(0, size + 1));
        if (members.size() <= size) {
            return new MemberListResponse(members, null);
        }

        List<MemberResponse> items = members.subList(0, size);
        String nextCursor = projectService.encodeCursor(items.getLast().getUserId());
        return new MemberListResponse(items, nextCursor);
    }

    public MemberRegistrationResult addMembers(Long projectId, Long requesterId, List<String> emails) {
        projectService.lockProject(projectId);
        projectService.requireManager(projectId, requesterId);
        List<User> invitedUsers = findInvitedUsers(emails);

        List<MemberResponse> members = new ArrayList<>(invitedUsers.size());
        boolean hasNewMembers = false;
        for (User user : invitedUsers) {
            ProjectMemberId membershipId = new ProjectMemberId(projectId, user.getId());
            ProjectMember member = memberRepository.findById(membershipId).orElse(null);
            if (member == null) {
                member = createMember(projectId, user.getId());
                hasNewMembers = true;
            } else {
                member.restore();
            }
            members.add(new MemberResponse(member, user.getName()));
        }
        return new MemberRegistrationResult(members, hasNewMembers);
    }

    public MemberResponse changeRole(Long projectId, Long requesterId, Long userId, ProjectRole role) {
        ProjectMember member = findManagedMember(projectId, requesterId, userId);
        User user = findRegisteredUser(userId);

        member.changeRole(role);
        return new MemberResponse(member, user.getName());
    }

    void registerMember(Long projectId, Long userId) {
        findRegisteredUser(userId);
        ProjectMember member = memberRepository.findById(new ProjectMemberId(projectId, userId)).orElse(null);
        if (member == null) {
            createMember(projectId, userId);
        } else if (member.getRemovedAt() != null) {
            member.restore();
        }
    }

    private ProjectMember createMember(Long projectId, Long userId) {
        return memberRepository.save(new ProjectMember(projectId, userId, ProjectRole.MEMBER));
    }

    public void removeMember(Long projectId, Long requesterId, Long userId) {
        ProjectMember member = findManagedMember(projectId, requesterId, userId);
        member.remove();
    }

    private ProjectMember findManagedMember(Long projectId, Long requesterId, Long userId) {
        projectService.lockProject(projectId);
        projectService.requireOwner(projectId, requesterId);
        return memberRepository.findByIdAndRemovedAtIsNull(new ProjectMemberId(projectId, userId))
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
    }

    private List<User> findInvitedUsers(List<String> emails) {
        if (emails == null || emails.isEmpty()) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        List<User> invitedUsers = new ArrayList<>(emails.size());
        Set<Long> userIds = new HashSet<>();
        for (String email : emails) {
            User user = findRegisteredUserByEmail(email);
            if (!userIds.add(user.getId())) {
                throw new CustomException(ErrorCode.INVALID_REQUEST);
            }
            invitedUsers.add(user);
        }
        return invitedUsers;
    }

    private User findRegisteredUserByEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email.strip()).matches()) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        List<User> matchingUsers = userRepository.findTop2ByEmailIgnoreCaseAndTermsAgreedAtIsNotNull(email.strip());
        if (matchingUsers.isEmpty()) {
            throw new CustomException(ErrorCode.MEMBER_USER_NOT_FOUND);
        }
        if (matchingUsers.size() > 1) {
            throw new CustomException(ErrorCode.MEMBER_EMAIL_AMBIGUOUS);
        }
        return matchingUsers.getFirst();
    }

    private User findRegisteredUser(Long userId) {
        return userRepository.findById(userId)
                .filter(user -> user.getTermsAgreedAt() != null)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_USER_NOT_FOUND));
    }
}

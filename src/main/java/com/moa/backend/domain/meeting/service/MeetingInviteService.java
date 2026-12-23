package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.MeetingInviteResolution;
import com.moa.backend.domain.meeting.dto.MeetingInviteResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.MeetingInvite;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.repository.MeetingInviteRepository;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import com.moa.backend.domain.project.entity.ProjectMember;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.enums.ProjectRole;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.project.service.ProjectJoinRequestService;
import com.moa.backend.global.config.AuthProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingInviteService {

    private static final Duration INVITE_LIFETIME = Duration.ofHours(24);
    private static final Pattern INVITE_CODE = Pattern.compile("[a-f0-9-]{36}");

    private final MeetingRepository meetingRepository;
    private final MeetingInviteRepository inviteRepository;
    private final ProjectMemberRepository memberRepository;
    private final ParticipantRepository participantRepository;
    private final ProjectJoinRequestService joinRequestService;
    private final AuthProperties authProperties;
    private final WebexJoinUrlResolver joinUrls;

    @Transactional
    public MeetingInviteResponse createInvite(UUID meetingId, Long requesterId) {
        Meeting meeting = meetingRepository.findLockedByMeetingId(meetingId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
        requireInvitePermission(meeting, requesterId);
        requireOpenMeeting(meeting);
        // AI 입장 전이라 참가 주소가 없으면 링크를 만드는 사람의 Webex 토큰으로 받아 저장한다
        joinUrls.resolve(meeting, requesterId);
        requireJoinUrl(meeting);

        String code = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(INVITE_LIFETIME);
        inviteRepository.save(new MeetingInvite(hashCodeValue(code), meetingId, expiresAt));
        String inviteUrl = UriComponentsBuilder.fromUri(authProperties.getFrontendRedirectUri())
                .replacePath("/join/" + code).replaceQuery(null).fragment(null).build().toUriString();
        return new MeetingInviteResponse(inviteUrl, expiresAt);
    }

    public MeetingInviteResolution resolveInvite(String code, Long userId) {
        Meeting meeting = findInvitedMeeting(code);
        if (findMembership(meeting, userId).isPresent()) {
            return new MeetingInviteResolution(meeting.getMeetingId(), true, requireJoinUrl(meeting), null);
        }

        return new MeetingInviteResolution(null, false, null, joinRequestService.findLatestStatus(meeting.getProjectId(), userId));
    }

    @Transactional
    public ProjectJoinRequestResponse requestJoin(String code, Long userId) {
        Meeting meeting = findInvitedMeeting(code);
        return joinRequestService.requestJoin(meeting.getProjectId(), userId);
    }

    private Meeting findInvitedMeeting(String code) {
        if (!INVITE_CODE.matcher(code).matches()) {
            throw new CustomException(ErrorCode.MEETING_INVITE_NOT_FOUND);
        }

        MeetingInvite invite = inviteRepository.findById(hashCodeValue(code))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_INVITE_NOT_FOUND));
        if (!invite.getExpiresAt().isAfter(Instant.now())) {
            throw new CustomException(ErrorCode.MEETING_INVITE_EXPIRED);
        }

        Meeting meeting = meetingRepository.findById(invite.getMeetingId())
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_INVITE_NOT_FOUND));
        requireOpenMeeting(meeting);
        return meeting;
    }

    private void requireInvitePermission(Meeting meeting, Long requesterId) {
        ProjectMember membership = findMembership(meeting, requesterId)
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
        if (membership.getRole() == ProjectRole.OWNER) {
            return;
        }

        boolean canInvite = participantRepository.findByMeetingIdAndUserId(meeting.getMeetingId(), requesterId)
                .filter(participant -> meeting.getProjectId().equals(participant.getProjectId()))
                .map(participant -> participant.getRole() == ParticipantRole.HOST || participant.getRole() == ParticipantRole.ADMIN)
                .orElse(false);
        if (!canInvite) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    private Optional<ProjectMember> findMembership(Meeting meeting, Long userId) {
        return memberRepository.findByIdAndRemovedAtIsNull(new ProjectMemberId(meeting.getProjectId(), userId));
    }

    private void requireOpenMeeting(Meeting meeting) {
        if (meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS) {
            throw new CustomException(ErrorCode.MEETING_ALREADY_ENDED);
        }
    }

    private String requireJoinUrl(Meeting meeting) {
        String url = meeting.getWebexJoinUrl();
        if (url != null) {
            try {
                URI uri = URI.create(url);
                String host = uri.getHost();
                if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null && host != null
                        && (host.equalsIgnoreCase("webex.com") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".webex.com"))) {
                    return url;
                }
            } catch (IllegalArgumentException ignored) {
                // 기존 회의에 잘못 저장된 주소는 초대에 사용하지 않는다.
            }
        }
        throw new CustomException(ErrorCode.WEBEX_JOIN_URL_UNAVAILABLE);
    }

    private String hashCodeValue(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.MeetingParticipantResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final ParticipantRepository participantRepository;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final MeetingRepository meetingRepository;
    private final CollectionEvents collectionEvents;
    private final AgentCommandClient commands;

    public Participant requireParticipant(UUID meetingId, Long userId) {
        Participant participant = participantRepository.findByMeetingIdAndUserId(meetingId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
        requireActiveMembership(participant.getProjectId(), userId);
        return participant;
    }

    @Transactional
    public MeetingParticipantResponse joinMeeting(UUID meetingId, Long userId) {
        // 회의 종료 및 동일 사용자의 동시 참가 등록과 순서를 맞춘다.
        Meeting meeting = meetingRepository.findLockedByMeetingId(meetingId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));

        // 회의 참가자는 해당 회의가 속한 프로젝트의 활성 멤버여야 함
        requireActiveMembership(meeting.getProjectId(), userId);

        if (meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS) {
            throw new CustomException(ErrorCode.MEETING_ALREADY_ENDED);
        }

        Participant participant = participantRepository.findByMeetingIdAndUserId(meetingId, userId)
                .orElse(null);
        if (participant == null) {
            participant = participantRepository.save(new Participant(meeting, userId, ParticipantRole.ATTENDEE));
            waitForNewcomerConsent(meeting);
        }
        return toResponse(participant);
    }

    /** 수집 중에 아직 동의하지 않은 참가자가 들어오면 수집을 멈추고 동의를 기다린다 (A05–A06 정책). */
    private void waitForNewcomerConsent(Meeting meeting) {
        if (meeting.getCollectionStatus() != VoiceCollectionStatus.COLLECTING) {
            return;
        }
        meeting.changeCollectionStatus(VoiceCollectionStatus.WAITING_CONSENT);
        commands.stopAudioAfterCommit(meeting);
        boolean satisfied = participantRepository.countUnconsented(meeting.getMeetingId()) == 0;
        collectionEvents.changed(meeting.getMeetingId(), VoiceCollectionStatus.WAITING_CONSENT, satisfied, "NEW_PARTICIPANT");
    }

    @Transactional
    public MeetingParticipantResponse changeRole(UUID meetingId, Long participantId, Long requesterId, ParticipantRole role) {
        Participant host = requireParticipant(meetingId, requesterId);
        if (host.getRole() != ParticipantRole.HOST || host.getId().equals(participantId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        if (role != ParticipantRole.ADMIN && role != ParticipantRole.ATTENDEE) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        Participant participant = participantRepository.findByIdAndMeetingIdAndProjectId(participantId, meetingId, host.getProjectId())
                .orElseThrow(() -> new CustomException(ErrorCode.PARTICIPANT_NOT_FOUND));
        if (participant.getRole() == ParticipantRole.HOST) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        requireActiveMembership(participant.getProjectId(), participant.getUserId());
        participant.changeRole(role);
        return toResponse(participant);
    }

    private void requireActiveMembership(Long projectId, Long userId) {
        ProjectMemberId membershipId = new ProjectMemberId(projectId, userId);

        if (memberRepository.findByIdAndRemovedAtIsNull(membershipId).isEmpty()) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    private MeetingParticipantResponse toResponse(Participant participant) {
        String name = userRepository.findById(participant.getUserId()).map(User::getName).orElse(null);
        return new MeetingParticipantResponse(participant, name);
    }
}

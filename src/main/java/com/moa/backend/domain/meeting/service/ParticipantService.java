package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final ParticipantRepository participantRepository;
    private final ProjectMemberRepository memberRepository;

    public Participant requireParticipant(UUID meetingId, Long userId) {
        Participant participant = participantRepository.findByMeetingIdAndUserId(meetingId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
        ProjectMemberId membershipId = new ProjectMemberId(participant.getProjectId(), userId);
        if (memberRepository.findByIdAndRemovedAtIsNull(membershipId).isEmpty()) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return participant;
    }
}

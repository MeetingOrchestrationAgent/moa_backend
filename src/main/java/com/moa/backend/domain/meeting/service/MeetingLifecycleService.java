package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.MeetingEndResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.summary.service.MeetingSummaryService;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MeetingLifecycleService {

    private final MeetingRepository meetingRepository;
    private final ParticipantService participantService;
    private final AgentCommandClient commands;
    private final MeetingSummaryService summaries;

    @Transactional
    public MeetingEndResponse endMeeting(UUID meetingId, Long userId) {
        Participant participant = participantService.requireParticipant(meetingId, userId);
        if (participant.getRole() != ParticipantRole.HOST) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        Meeting meeting = meetingRepository.findLockedByMeetingId(meetingId)
                .filter(row -> row.getProjectId().equals(participant.getProjectId()))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
        meeting.complete(Instant.now());
        commands.stopAudioAfterCommit(meeting);
        summaries.requestSummary(meetingId);
        return new MeetingEndResponse(meeting);
    }
}

package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final ParticipantRepository participantRepository;

    public Participant requireParticipant(UUID meetingId, Long userId) {
        return participantRepository.findByMeetingIdAndUserId(meetingId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
    }
}

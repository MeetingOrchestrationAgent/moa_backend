package com.moa.backend.domain.meeting.dto;


import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import lombok.Getter;

@Getter
public final class MeetingParticipantResponse {

    private final String participantId;

    private final String userId;

    private final String name;

    private final ParticipantRole role;

    // 검증된 실시간 참석 정보가 들어오기 전에는 참석 여부를 확정할 수 없다.
    private final Boolean isPresent = null;

    public MeetingParticipantResponse(Participant participant, String name) {
        participantId = participant.getId().toString();
        userId = participant.getUserId().toString();
        role = participant.getRole();
        this.name = name;
    }
}

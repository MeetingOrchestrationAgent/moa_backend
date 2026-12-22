package com.moa.backend.domain.meeting.dto;


import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import lombok.Getter;

@Getter
public final class MeetingDetailResponse extends MeetingResponse {

    private final String myParticipantId;

    private final ParticipantRole myRole;

    private final VoiceCollectionStatus collectionStatus = VoiceCollectionStatus.STOPPED;

    private final String myConsent = "PENDING";

    public MeetingDetailResponse(Meeting meeting, Participant participant) {
        super(meeting);
        myParticipantId = participant.getId().toString();
        myRole = participant.getRole();
    }
}

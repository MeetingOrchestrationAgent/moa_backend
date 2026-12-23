package com.moa.backend.domain.meeting.dto;


import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.ConsentStatus;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import lombok.Getter;

@Getter
public final class MeetingDetailResponse extends MeetingResponse {

    private final String myParticipantId;

    private final ParticipantRole myRole;

    private final VoiceCollectionStatus collectionStatus;

    private final ConsentStatus myConsent;

    /** 수집 대상(활성 프로젝트 멤버인 참가자) 전원이 동의했는지 */
    private final boolean consentSatisfied;

    public MeetingDetailResponse(Meeting meeting, Participant participant, boolean consentSatisfied) {
        super(meeting);
        myParticipantId = participant.getId().toString();
        myRole = participant.getRole();
        collectionStatus = meeting.getCollectionStatus();
        myConsent = participant.getConsentStatus();
        this.consentSatisfied = consentSatisfied;
    }
}

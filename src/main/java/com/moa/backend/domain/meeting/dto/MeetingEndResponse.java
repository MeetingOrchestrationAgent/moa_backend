package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public final class MeetingEndResponse {

    private final UUID meetingId;
    private final MeetingStatus meetingStatus;
    private final Instant endedAt;
    private final Instant rawTranscriptDeleteAt;

    public MeetingEndResponse(Meeting meeting) {
        this.meetingId = meeting.getMeetingId();
        this.meetingStatus = meeting.getMeetingStatus();
        this.endedAt = meeting.getEndedAt();
        this.rawTranscriptDeleteAt = meeting.getRawTranscriptDeleteAt();
    }
}

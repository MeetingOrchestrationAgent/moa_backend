package com.moa.backend.domain.meeting.dto;


import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public class MeetingResponse {

    private final UUID meetingId;

    private final String projectId;

    private final String webexMeetingId;

    private final String webexJoinUrl;

    private final String title;

    private final MeetingStatus meetingStatus;

    private final AgentStatus agentStatus;

    private final Instant startedAt;

    private final Instant endedAt;

    private final Instant rawTranscriptDeleteAt;

    public MeetingResponse(Meeting meeting) {
        meetingId = meeting.getMeetingId();
        projectId = meeting.getProjectId().toString();
        webexMeetingId = meeting.getWebexMeetingId();
        webexJoinUrl = meeting.getWebexJoinUrl();
        title = meeting.getTitle();
        meetingStatus = meeting.getMeetingStatus();
        agentStatus = meeting.getAgentStatus();
        startedAt = meeting.getStartedAt();
        endedAt = meeting.getEndedAt();
        rawTranscriptDeleteAt = meeting.getRawTranscriptDeleteAt();
    }
}

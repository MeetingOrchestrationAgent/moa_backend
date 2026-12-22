package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.project.enums.ProjectJoinRequestStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public final class MeetingInviteResolution {

    private final UUID meetingId;
    private final boolean projectMember;
    private final String webexJoinUrl;
    private final ProjectJoinRequestStatus joinRequestStatus;
}

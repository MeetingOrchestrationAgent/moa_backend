package com.moa.backend.domain.meeting.dto;

import com.moa.backend.domain.meeting.enums.ParticipantRole;

public record MeetingParticipantRoleRequest(ParticipantRole role) {
}

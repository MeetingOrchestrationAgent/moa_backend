package com.moa.backend.domain.meeting.dto;

import java.time.Instant;

public record MeetingInviteResponse(String inviteUrl, Instant expiresAt) {
}

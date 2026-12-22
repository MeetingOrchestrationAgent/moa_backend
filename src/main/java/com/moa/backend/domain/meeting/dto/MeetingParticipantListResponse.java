package com.moa.backend.domain.meeting.dto;

import java.util.List;

public record MeetingParticipantListResponse(List<MeetingParticipantResponse> items, String nextCursor) {
}

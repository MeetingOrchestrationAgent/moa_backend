package com.moa.backend.domain.meeting.dto;

import java.util.List;

public record MeetingListResponse(List<MeetingResponse> items, String nextCursor) {
}

package com.moa.backend.domain.summary.dto;

import com.moa.backend.domain.summary.entity.MeetingSummary;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public final class MeetingSummaryContent {

    private final String summaryId;
    private final UUID meetingId;
    private final String summary;
    private final Instant createdAt;

    public MeetingSummaryContent(MeetingSummary summary) {
        summaryId = summary.getId().toString();
        meetingId = summary.getMeetingId();
        this.summary = summary.getSummary();
        createdAt = summary.getCreatedAt();
    }
}

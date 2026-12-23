package com.moa.backend.domain.summary.dto;

import com.moa.backend.domain.summary.entity.SummaryStatus;
import lombok.Getter;

@Getter
public final class MeetingSummaryResponse {

    private final SummaryStatus status;
    private final MeetingSummaryContent summary;
    private final String errorCode;

    public MeetingSummaryResponse(SummaryStatus status, MeetingSummaryContent summary, String errorCode) {
        this.status = status;
        this.summary = summary;
        this.errorCode = errorCode;
    }
}

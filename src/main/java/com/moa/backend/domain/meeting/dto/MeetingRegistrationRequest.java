package com.moa.backend.domain.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class MeetingRegistrationRequest {

    @Schema(description = "프론트에서 확보한 실제 Webex 회의 발생 건 ID")
    private final String webexMeetingId;

    @Schema(description = "회의 제목")
    private final String title;

    @Schema(description = "Webex 참가용 HTTPS URL")
    private final String webexJoinUrl;
}

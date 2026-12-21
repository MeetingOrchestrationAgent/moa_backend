package com.moa.backend.domain.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 초대 (Meeting Invite)")
public interface MeetingInviteApi {

    @Operation(
            summary = "회의 초대 링크 생성",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> createInvite(UUID meetingId);

    @Operation(
            summary = "초대 코드로 회의 확인",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> resolveInvite(String inviteCode);
}

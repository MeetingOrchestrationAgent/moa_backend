package com.moa.backend.domain.meeting.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 (Meeting)")
public interface MeetingApi {

    @Operation(
            summary = "회의 상세 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> getMeeting(UUID meetingId);

    @Operation(
            summary = "Webex 회의 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> findByWebex(String webexMeetingRef);

    @Operation(
            summary = "회의 에이전트 초대",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> joinAgent(UUID meetingId);

    @Operation(
            summary = "회의 참가자 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> listParticipants(UUID meetingId,
                                          @Parameter(description = "다음 페이지의 시작 위치") String cursor, int size);

    @Operation(
            summary = "회의 종료",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> endMeeting(UUID meetingId);

    @Operation(
            summary = "구독 티켓 발급",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> issueEventsTicket(UUID meetingId);

    @Operation(
            summary = "회의 삭제",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> deleteMeeting(UUID meetingId);
}

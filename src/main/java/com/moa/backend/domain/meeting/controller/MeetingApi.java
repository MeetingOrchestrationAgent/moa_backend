package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.MeetingDetailResponse;
import com.moa.backend.domain.meeting.dto.MeetingEndResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantListResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantRoleRequest;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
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
            description = "회의 참가자에게 저장된 회의 정보와 본인의 참가 정보를 반환합니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 완료", useReturnTypeSchema = true)
    MeetingDetailResponse getMeeting(UUID meetingId, @Parameter(hidden = true) Long userId);

    @Operation(
            summary = "Webex 회의로 MOA 회의 조회",
            description = """
                    임베디드 앱이 Embedded SDK 로 받은 Webex 회의 ID 로 등록된 MOA 회의를 찾습니다.
                    회의가 속한 프로젝트의 활성 멤버만 조회할 수 있습니다.
                    등록되지 않은 회의와 멤버가 아닌 사용자는 모두 404 를 받습니다.
                    `webexMeetingRef` 는 `webexMeetingId` 의 이전 이름이며, 둘 다 있으면 `webexMeetingId` 를 씁니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "조회 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Webex 회의 ID 누락")
    @ApiResponse(responseCode = "404", description = "등록되지 않은 회의 또는 조회 권한 없음")
    MeetingResponse findByWebex(
            @Parameter(description = "A01 에 등록한 Webex 회의 ID") String webexMeetingId,
            @Parameter(description = "webexMeetingId 의 이전 이름") String webexMeetingRef,
            @Parameter(hidden = true) Long userId);

    @Operation(
            summary = "회의 참가자 조회",
            description = "저장된 참가 기록을 반환합니다. 다음 페이지는 nextCursor를 cursor로 전달합니다. 실시간 참석 여부가 확인되지 않으면 isPresent는 null입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 완료", useReturnTypeSchema = true)
    MeetingParticipantListResponse listParticipants(UUID meetingId, @Parameter(hidden = true) Long userId, @Parameter(description = "다음 페이지의 시작 위치") String cursor, int size);

    @Operation(
            summary = "내 MOA 회의 참가 등록",
            description = """
                    진행 중인 회의에 로그인한 활성 프로젝트 멤버를 ATTENDEE로 등록합니다.
                    첫 등록과 재요청 모두 200을 반환하며, 기존 참가 기록이 있으면 ID와 역할을 유지합니다.
                    프론트는 등록 성공 후 실시간 이벤트를 구독합니다. 실시간 Webex 참석 상태는 별도 연동 범위입니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "내 참가 기록 반환", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "활성 프로젝트 멤버 권한 필요")
    @ApiResponse(responseCode = "404", description = "회의를 찾을 수 없음")
    @ApiResponse(responseCode = "409", description = "종료된 회의")
    MeetingParticipantResponse joinMeeting(UUID meetingId, @Parameter(hidden = true) Long userId);

    @Operation(
            summary = "회의 참가자 역할 변경",
            description = """
                    회의 주최자가 해당 회의의 참가자에게 ADMIN 역할을 부여하거나 ATTENDEE로 되돌립니다.
                    HOST 역할은 변경하거나 부여할 수 없습니다. participantId는 회의 참가 기록의 ID입니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "역할 변경 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "요청 역할이 올바르지 않음")
    @ApiResponse(responseCode = "403", description = "주최자 권한이 없거나 변경 대상에 대한 권한 없음")
    @ApiResponse(responseCode = "404", description = "해당 회의의 참가자를 찾을 수 없음")
    MeetingParticipantResponse changeParticipantRole(UUID meetingId, Long participantId,
            @Parameter(hidden = true) Long requesterId, MeetingParticipantRoleRequest request);

    @Operation(
            summary = "회의 종료",
            description = """
                    회의 주최자가 MOA 회의를 종료합니다. 종료 시각과 전사 삭제 예정일을 저장합니다.
                    이미 종료된 회의는 기존 종료 정보를 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "회의 종료 정보 반환", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", description = "회의 주최자 권한 필요")
    @ApiResponse(responseCode = "404", description = "회의를 찾을 수 없음")
    MeetingEndResponse endMeeting(UUID meetingId, @Parameter(hidden = true) Long userId);

    @Operation(
            summary = "회의 삭제",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> deleteMeeting(UUID meetingId);
}

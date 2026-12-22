package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.MeetingInviteResolution;
import com.moa.backend.domain.meeting.dto.MeetingInviteResponse;
import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

@Tag(name = "회의 초대 (Meeting Invite)")
public interface MeetingInviteApi {

    @Operation(summary = "회의 초대 링크 생성", description = "프로젝트 소유자 또는 회의 HOST·ADMIN이 24시간 유효한 공유 링크를 발급합니다.")
    @ApiResponse(responseCode = "201", description = "초대 링크 발급", useReturnTypeSchema = true)
    ResponseEntity<MeetingInviteResponse> createInvite(UUID meetingId, @Parameter(hidden = true) Long userId);

    @Operation(summary = "초대 코드로 회의 확인", description = "활성 프로젝트 멤버에게 Webex 입장 정보를 반환합니다. 비멤버에게는 본인의 참여 요청 상태를 반환합니다.")
    @ApiResponse(responseCode = "200", description = "초대 확인 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "초대 링크를 찾을 수 없음")
    @ApiResponse(responseCode = "410", description = "초대 링크 만료")
    ResponseEntity<MeetingInviteResolution> resolveInvite(String inviteCode, @Parameter(hidden = true) Long userId);

    @Operation(summary = "프로젝트 참여 요청", description = "유효한 초대 링크로 프로젝트 참여를 요청합니다. 이미 대기 또는 거절된 요청은 기존 상태를 반환합니다.")
    @ApiResponse(responseCode = "200", description = "신규 또는 기존 참여 요청 반환", useReturnTypeSchema = true)
    ProjectJoinRequestResponse requestJoin(String inviteCode, @Parameter(hidden = true) Long userId);
}

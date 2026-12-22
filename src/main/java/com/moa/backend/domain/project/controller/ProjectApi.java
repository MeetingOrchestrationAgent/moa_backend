package com.moa.backend.domain.project.controller;

import com.moa.backend.domain.meeting.dto.MeetingListResponse;
import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.project.dto.*;
import com.moa.backend.global.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

import java.util.List;

@Tag(name = "프로젝트 (Project)")
public interface ProjectApi {

    @Operation(
            summary = "프로젝트 생성",
            description = """
                    로그인한 사용자가 프로젝트 이름을 입력해 프로젝트를 생성합니다.

                    - 생성자를 `OWNER`로 등록합니다.
                    - 생성된 프로젝트와 호출자의 역할을 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "201", description = "생성 완료", useReturnTypeSchema = true)
    ResponseEntity<ProjectResponse> createProject(
            @Parameter(hidden = true) Long requesterId,
            ProjectNameRequest request);

    @Operation(
            summary = "내 프로젝트 목록 조회",
            description = """
                    로그인한 사용자가 현재 참여 중인 프로젝트를 최신 ID 순으로 조회합니다.

                    - `size`는 기본 20이며 1~100을 허용합니다.
                    - 다음 페이지는 응답의 `nextCursor`를 `cursor`로 전달합니다. 마지막 페이지의 `nextCursor`는 `null`입니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    ProjectListResponse listProjects(@Parameter(hidden = true) Long requesterId, String cursor, int size);

    @Operation(
            summary = "프로젝트 상세 조회",
            description = """
                    현재 프로젝트 멤버에게 프로젝트 정보와 자신의 역할(`myRole`)을 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    ProjectResponse getProject(Long projectId, @Parameter(hidden = true) Long requesterId);

    @Operation(
            summary = "프로젝트 이름 변경",
            description = """
                    프로젝트 소유자(`OWNER`) 또는 관리자(`ADMIN`)가 프로젝트 이름을 변경합니다.
                    변경된 프로젝트 정보와 호출자의 역할을 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    ProjectResponse renameProject(
            Long projectId,
            @Parameter(hidden = true) Long requesterId,
            ProjectNameRequest request);

    @Operation(
            summary = "프로젝트 삭제",
            description = """
                    프로젝트 소유자만 삭제할 수 있습니다.
                    프로젝트 멤버십과 소속 회의, 참가 기록, 전사, 요약, 문답 및 답변 근거를 함께 삭제합니다.
                    """
    )
    @ApiResponse(responseCode = "204", description = "삭제 완료")
    ResponseEntity<Void> deleteProject(Long projectId, @Parameter(hidden = true) Long requesterId);

    @Operation(
            summary = "프로젝트에 회의 등록",
            description = """
                    프로젝트 멤버가 프론트에서 확보한 Webex 회의 ID와 제목을 제출해 MOA 회의를 등록합니다.
                    로그인한 등록자를 MOA 회의의 HOST로 함께 저장합니다.
                    같은 프로젝트의 중복 등록이면 409 MEETING_EXISTS와 기존 meetingId를 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "201", description = "회의와 주최자 등록 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "회의 ID, 제목 또는 참가 URL이 올바르지 않음")
    @ApiResponse(responseCode = "403", description = "프로젝트 멤버 권한 필요")
    @ApiResponse(responseCode = "404", description = "프로젝트를 찾을 수 없음")
    @ApiResponse(responseCode = "409", description = "이미 등록된 Webex 회의")
    ResponseEntity<MeetingResponse> registerMeeting(
            Long projectId, @Parameter(hidden = true) Long requesterId, MeetingRegistrationRequest request);

    @Operation(
            summary = "프로젝트 회의 목록 조회",
            description = "현재 프로젝트 멤버에게 본인의 참가 기록이 있는 회의를 반환합니다. 다음 페이지는 nextCursor를 cursor로 전달합니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 완료", useReturnTypeSchema = true)
    MeetingListResponse listMeetings(Long projectId, @Parameter(hidden = true) Long requesterId,
                                     @Parameter(description = "다음 페이지의 시작 위치") String cursor, int size,
                                     @Parameter(description = """
                                             회의 상태

                                             - `IN_PROGRESS`: 진행 중
                                             - `COMPLETED`: 종료
                                             """, schema = @Schema(allowableValues = {"IN_PROGRESS", "COMPLETED"})) String meetingStatus);

    @Operation(
            summary = "프로젝트 멤버 목록 조회",
            description = """
                    현재 프로젝트 멤버에게 활성 멤버와 각 멤버의 역할을 반환합니다.

                    - `size`는 기본 20이며 1~100을 허용합니다.
                    - 다음 페이지는 응답의 `nextCursor`를 `cursor`로 전달합니다. 마지막 페이지의 `nextCursor`는 `null`입니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "커서 또는 페이지 크기 오류",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "프로젝트 멤버만 조회할 수 있습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    MemberListResponse listMembers(
            Long projectId,
            @Parameter(hidden = true) Long requesterId,
            String cursor,
            int size);

    @Operation(
            summary = "프로젝트 멤버 추가",
            description = """
                    프로젝트 관리 권한이 있는 사용자가 가입을 완료한 사용자의 이메일 목록으로 멤버를 추가합니다.
                    이메일은 양끝 공백을 제거하고 대소문자를 구분하지 않고 비교합니다.

                    - 신규 멤버가 한 명 이상이면 `201 Created`를 반환합니다.
                    - 제외된 멤버는 `MEMBER`로 복구합니다. 모두 재등록이면 `200 OK`를 반환합니다.
                    - 응답은 입력 순서의 멤버 배열입니다. 한 명이라도 처리할 수 없으면 요청 전체를 취소합니다.
                    - 이미 참여 중인 멤버나 동일 이메일로 가입한 계정이 여러 개 있는 경우 `409 Conflict`를 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "201", description = "생성 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200", description = "모두 기존 멤버 복구", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "이메일 목록 누락, 빈 목록, 형식 오류 또는 같은 계정 중복 지정",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "프로젝트 관리 권한이 필요합니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "PROJECT_NOT_FOUND 또는 USER_NOT_FOUND",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "MEMBER_ALREADY_EXISTS 또는 MEMBER_EMAIL_AMBIGUOUS",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    ResponseEntity<List<MemberResponse>> addMembers(
            Long projectId,
            @Parameter(hidden = true) Long requesterId,
            AddMemberRequest request);

    @Operation(
            summary = "프로젝트 멤버 역할 변경",
            description = """
                    프로젝트 소유자가 다른 활성 멤버의 역할을 `ADMIN` 또는 `MEMBER`로 변경합니다.
                    프로젝트 소유권은 유지됩니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "요청 성공", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "소유자 역할 변경 또는 허용되지 않은 역할",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "프로젝트 소유자 권한이 필요합니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "프로젝트 또는 활성 멤버를 찾을 수 없습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    MemberResponse changeRole(
            Long projectId,
            Long userId,
            @Parameter(hidden = true) Long requesterId,
            ChangeRoleRequest request);

    @Operation(
            summary = "프로젝트 멤버 제외",
            description = """
                    프로젝트 소유자가 다른 활성 멤버를 제외합니다.

                    - 제외 시각을 기록해 프로젝트와 회의 접근을 해제합니다.
                    - 기존 회의 참가 이력은 보존합니다.
                    - 소유자 제외 요청은 `409 CANNOT_REMOVE_OWNER`로 처리합니다.
                    """
    )
    @ApiResponse(responseCode = "204", description = "삭제 완료")
    @ApiResponse(responseCode = "403", description = "프로젝트 소유자 권한이 필요합니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "프로젝트 또는 활성 멤버를 찾을 수 없습니다.",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "CANNOT_REMOVE_OWNER",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    ResponseEntity<Void> removeMember(Long projectId, Long userId, @Parameter(hidden = true) Long requesterId);
}

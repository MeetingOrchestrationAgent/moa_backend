package com.moa.backend.domain.project.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "프로젝트 (Project)")
public interface ProjectApi {

    @Operation(
            summary = "프로젝트 생성",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> createProject();

    @Operation(
            summary = "내 프로젝트 목록 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> listProjects(@Parameter(description = "다음 페이지의 시작 위치") String cursor, int size);

    @Operation(
            summary = "프로젝트 상세 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> getProject(Long projectId);

    @Operation(
            summary = "프로젝트 이름 변경",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> renameProject(Long projectId);

    @Operation(
            summary = "프로젝트 삭제",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> deleteProject(Long projectId);

    @Operation(
            summary = "프로젝트에 회의 등록",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> registerMeeting(Long projectId);

    @Operation(
            summary = "프로젝트 회의 목록 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> listMeetings(Long projectId,
            @Parameter(description = "다음 페이지의 시작 위치") String cursor, int size,
            @Parameter(description = """
                    회의 상태

                    - `IN_PROGRESS`: 진행 중
                    - `COMPLETED`: 종료
                    """, schema = @Schema(allowableValues = {"IN_PROGRESS", "COMPLETED"})) String meetingStatus);

    @Operation(
            summary = "프로젝트 멤버 조회",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> listMembers(Long projectId,
            @Parameter(description = "다음 페이지의 시작 위치") String cursor, int size);

    @Operation(
            summary = "프로젝트 멤버 추가",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> addMember(Long projectId);

    @Operation(
            summary = "프로젝트 멤버 역할 변경",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> changeRole(Long projectId, Long userId);

    @Operation(
            summary = "프로젝트 멤버 제외",
            description = "구현 예정인 기능입니다."
    )
    @ApiResponse(responseCode = "501", description = "구현 예정")
    ResponseEntity<Void> removeMember(Long projectId, Long userId);
}

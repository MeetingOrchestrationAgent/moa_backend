package com.moa.backend.domain.project.controller;

import com.moa.backend.domain.project.dto.ProjectJoinDecisionRequest;
import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import com.moa.backend.domain.project.service.ProjectJoinRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects/{projectId}/join-requests")
public class ProjectJoinRequestController {

    private final ProjectJoinRequestService joinRequestService;

    @GetMapping
    @Operation(summary = "프로젝트 참여 요청 목록", description = "프로젝트 소유자가 승인 대기 중인 참여 요청만 조회합니다.")
    public ResponseEntity<List<ProjectJoinRequestResponse>> listPendingRequests(@PathVariable Long projectId, @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(joinRequestService.listPendingRequests(projectId, userId));
    }

    @PatchMapping("/{requestId}")
    @Operation(summary = "프로젝트 참여 요청 승인 또는 거절", description = "프로젝트 소유자가 요청을 처리합니다. 승인 시 해당 사용자를 프로젝트 멤버로 등록합니다.")
    public ProjectJoinRequestResponse decide(@PathVariable Long projectId, @PathVariable Long requestId, @Parameter(hidden = true) @AuthenticationPrincipal Long userId, @RequestBody ProjectJoinDecisionRequest request) {
        return joinRequestService.decide(projectId, requestId, userId, request.status());
    }
}

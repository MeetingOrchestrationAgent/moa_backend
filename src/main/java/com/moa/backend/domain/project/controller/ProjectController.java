package com.moa.backend.domain.project.controller;

import com.moa.backend.domain.meeting.dto.MeetingListResponse;
import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.project.dto.*;
import com.moa.backend.domain.project.service.ProjectMeetingRegistrationService;
import com.moa.backend.domain.project.service.ProjectMemberService;
import com.moa.backend.domain.project.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects")
public class ProjectController implements ProjectApi {

    private final ProjectService projectService;
    private final ProjectMemberService memberService;
    private final MeetingQueryService meetingQueryService;
    private final ProjectMeetingRegistrationService meetingRegistrationService;

    @PostMapping
    @Override
    public ResponseEntity<ProjectResponse> createProject(@AuthenticationPrincipal Long requesterId, @RequestBody ProjectNameRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(requesterId, request.name()));
    }

    @GetMapping
    @Override
    public ProjectListResponse listProjects(@AuthenticationPrincipal Long requesterId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return projectService.listProjects(requesterId, cursor, size);
    }

    @GetMapping("/{projectId}")
    @Override
    public ProjectResponse getProject(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId) {
        return projectService.getProject(projectId, requesterId);
    }

    @PatchMapping("/{projectId}")
    @Override
    public ProjectResponse renameProject(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId, @RequestBody ProjectNameRequest request) {
        return projectService.renameProject(projectId, requesterId, request.name());
    }

    @DeleteMapping("/{projectId}")
    @Override
    public ResponseEntity<Void> deleteProject(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId) {
        projectService.deleteProject(projectId, requesterId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{projectId}/meetings")
    @Override
    public ResponseEntity<MeetingResponse> registerMeeting(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId, @RequestBody MeetingRegistrationRequest request) {
        MeetingResponse meeting = meetingRegistrationService.registerMeeting(projectId, requesterId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(meeting);
    }

    @GetMapping("/{projectId}/meetings")
    @Override
    public MeetingListResponse listMeetings(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String meetingStatus) {
        return meetingQueryService.listMeetings(projectId, requesterId, cursor, size, meetingStatus);
    }

    @GetMapping("/{projectId}/members")
    @Override
    public MemberListResponse listMembers(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return memberService.listMembers(projectId, requesterId, cursor, size);
    }

    @PostMapping("/{projectId}/members")
    @Override
    public ResponseEntity<List<MemberResponse>> addMembers(@PathVariable Long projectId, @AuthenticationPrincipal Long requesterId, @RequestBody AddMemberRequest request) {
        MemberRegistrationResult result = memberService.addMembers(projectId, requesterId, request.emails());
        HttpStatus status = result.hasNewMembers() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.members());
    }

    @PatchMapping("/{projectId}/members/{userId}")
    @Override
    public MemberResponse changeRole(@PathVariable Long projectId, @PathVariable Long userId, @AuthenticationPrincipal Long requesterId, @RequestBody ChangeRoleRequest request) {
        return memberService.changeRole(projectId, requesterId, userId, request.role());
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @Override
    public ResponseEntity<Void> removeMember(@PathVariable Long projectId, @PathVariable Long userId, @AuthenticationPrincipal Long requesterId) {
        memberService.removeMember(projectId, requesterId, userId);
        return ResponseEntity.noContent().build();
    }
}

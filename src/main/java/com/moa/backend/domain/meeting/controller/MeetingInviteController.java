package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.MeetingInviteResolution;
import com.moa.backend.domain.meeting.dto.MeetingInviteResponse;
import com.moa.backend.domain.meeting.service.MeetingInviteService;
import com.moa.backend.domain.project.dto.ProjectJoinRequestResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class MeetingInviteController implements MeetingInviteApi {

    private final MeetingInviteService inviteService;

    @PostMapping("/meetings/{meetingId}/invites")
    @Override
    public ResponseEntity<MeetingInviteResponse> createInvite(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(inviteService.createInvite(meetingId, userId));
    }

    @GetMapping("/meeting-invites/{inviteCode}")
    @Override
    public ResponseEntity<MeetingInviteResolution> resolveInvite(@PathVariable String inviteCode, @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(inviteService.resolveInvite(inviteCode, userId));
    }

    @PostMapping("/meeting-invites/{inviteCode}/join-requests")
    @Override
    public ProjectJoinRequestResponse requestJoin(@PathVariable String inviteCode, @AuthenticationPrincipal Long userId) {
        return inviteService.requestJoin(inviteCode, userId);
    }
}

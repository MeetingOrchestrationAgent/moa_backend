package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.MeetingDetailResponse;
import com.moa.backend.domain.meeting.dto.MeetingEndResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantListResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantRoleRequest;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.meeting.service.MeetingLifecycleService;
import com.moa.backend.domain.meeting.service.MeetingQueryService;
import com.moa.backend.domain.meeting.service.ParticipantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class MeetingController implements MeetingApi {

    private final MeetingQueryService meetingQueryService;
    private final MeetingLifecycleService meetingLifecycleService;
    private final ParticipantService participantService;

    @GetMapping("/meetings/{meetingId}")
    @Override
    public MeetingDetailResponse getMeeting(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        return meetingQueryService.getMeeting(meetingId, userId);
    }

    @GetMapping("/meetings/by-webex")
    @Override
    public MeetingResponse findByWebex(@RequestParam(required = false) String webexMeetingId,
                                       @RequestParam(required = false) String webexMeetingRef,
                                       @AuthenticationPrincipal Long userId) {
        return meetingQueryService.findByWebex(webexMeetingId != null ? webexMeetingId : webexMeetingRef, userId);
    }

    @GetMapping("/meetings/{meetingId}/participants")
    @Override
    public MeetingParticipantListResponse listParticipants(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return meetingQueryService.listParticipants(meetingId, userId, cursor, size);
    }

    @PostMapping("/meetings/{meetingId}/participants/me")
    @Override
    public MeetingParticipantResponse joinMeeting(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        return participantService.joinMeeting(meetingId, userId);
    }

    @PatchMapping("/meetings/{meetingId}/participants/{participantId}/role")
    @Override
    public MeetingParticipantResponse changeParticipantRole(@PathVariable UUID meetingId, @PathVariable Long participantId,
            @AuthenticationPrincipal Long requesterId, @RequestBody MeetingParticipantRoleRequest request) {
        return participantService.changeRole(meetingId, participantId, requesterId, request.role());
    }

    @PostMapping("/meetings/{meetingId}/end")
    @Override
    public MeetingEndResponse endMeeting(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        return meetingLifecycleService.endMeeting(meetingId, userId);
    }

    @Override
    @DeleteMapping("/meetings/{meetingId}")
    public ResponseEntity<Void> deleteMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

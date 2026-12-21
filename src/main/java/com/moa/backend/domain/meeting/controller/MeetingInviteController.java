package com.moa.backend.domain.meeting.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class MeetingInviteController implements MeetingInviteApi {

    @PostMapping("/meetings/{meetingId}/invites")
    @Override
    public ResponseEntity<Void> createInvite(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meeting-invites/{inviteCode}")
    @Override
    public ResponseEntity<Void> resolveInvite(@PathVariable String inviteCode) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

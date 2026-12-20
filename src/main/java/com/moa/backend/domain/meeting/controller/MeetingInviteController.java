package com.moa.backend.domain.meeting.controller;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

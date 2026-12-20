package com.moa.backend.domain.meeting.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class MeetingController implements MeetingApi {

    @GetMapping("/meetings/{meetingId}")
    @Override
    public ResponseEntity<Void> getMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meetings/by-webex")
    @Override
    public ResponseEntity<Void> findByWebex(@RequestParam String webexMeetingRef) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/agent/join")
    @Override
    public ResponseEntity<Void> joinAgent(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meetings/{meetingId}/participants")
    @Override
    public ResponseEntity<Void> listParticipants(@PathVariable UUID meetingId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/end")
    @Override
    public ResponseEntity<Void> endMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/events-ticket")
    @Override
    public ResponseEntity<Void> issueEventsTicket(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @DeleteMapping("/meetings/{meetingId}")
    @Override
    public ResponseEntity<Void> deleteMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

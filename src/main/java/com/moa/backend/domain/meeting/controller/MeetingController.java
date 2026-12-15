package com.moa.backend.domain.meeting.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class MeetingController {

    @PostMapping("/projects/{projectId}/meetings")
    public ResponseEntity<Void> registerMeeting(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/projects/{projectId}/meetings")
    public ResponseEntity<Void> listMeetings(@PathVariable Long projectId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String meetingStatus) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meetings/{meetingId}")
    public ResponseEntity<Void> getMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meetings/by-webex")
    public ResponseEntity<Void> findByWebex(@RequestParam String webexMeetingRef) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/agent/join")
    public ResponseEntity<Void> joinAgent(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/meetings/{meetingId}/participants")
    public ResponseEntity<Void> listParticipants(@PathVariable UUID meetingId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/end")
    public ResponseEntity<Void> endMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/meetings/{meetingId}/events-ticket")
    public ResponseEntity<Void> issueEventsTicket(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @DeleteMapping("/meetings/{meetingId}")
    public ResponseEntity<Void> deleteMeeting(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

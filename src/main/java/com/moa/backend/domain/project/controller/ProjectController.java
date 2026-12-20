package com.moa.backend.domain.project.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    @PostMapping
    public ResponseEntity<Void> createProject() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping
    public ResponseEntity<Void> listProjects(@RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<Void> getProject(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PatchMapping("/{projectId}")
    public ResponseEntity<Void> renameProject(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> deleteProject(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/{projectId}/meetings")
    public ResponseEntity<Void> registerMeeting(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/{projectId}/meetings")
    public ResponseEntity<Void> listMeetings(@PathVariable Long projectId,
            @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String meetingStatus) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @GetMapping("/{projectId}/members")
    public ResponseEntity<Void> listMembers(@PathVariable Long projectId, @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PostMapping("/{projectId}/members")
    public ResponseEntity<Void> addMember(@PathVariable Long projectId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @PatchMapping("/{projectId}/members/{userId}")
    public ResponseEntity<Void> changeRole(@PathVariable Long projectId, @PathVariable Long userId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable Long projectId, @PathVariable Long userId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

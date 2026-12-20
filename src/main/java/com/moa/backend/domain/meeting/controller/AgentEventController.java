package com.moa.backend.domain.meeting.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/v1/meetings/{meetingId}/agent-events")
public class AgentEventController implements AgentEventApi {

    @PostMapping
    @Override
    public ResponseEntity<Void> receiveEvent(@PathVariable UUID meetingId) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

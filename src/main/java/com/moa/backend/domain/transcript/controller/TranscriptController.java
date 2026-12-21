package com.moa.backend.domain.transcript.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/meetings/{meetingId}/transcripts")
public class TranscriptController implements TranscriptApi {

    @GetMapping
    @Override
    public ResponseEntity<Void> listSegments(
            @PathVariable UUID meetingId,
            @RequestParam(defaultValue = "0") int afterSeq,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}

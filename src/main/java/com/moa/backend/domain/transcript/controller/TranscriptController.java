package com.moa.backend.domain.transcript.controller;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

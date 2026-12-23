package com.moa.backend.domain.transcript.controller;

import com.moa.backend.domain.transcript.dto.TranscriptSegmentListResponse;
import com.moa.backend.domain.transcript.service.TranscriptService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/meetings/{meetingId}/transcripts")
public class TranscriptController implements TranscriptApi {

    private final TranscriptService transcriptService;

    @GetMapping
    @Override
    public TranscriptSegmentListResponse listSegments(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId,
                                                      @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer afterSeq,
                                                      @RequestParam(defaultValue = "20") int size) {
        return transcriptService.listSegments(meetingId, userId, cursor, afterSeq, size);
    }
}

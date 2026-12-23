package com.moa.backend.domain.summary.controller;

import com.moa.backend.domain.summary.dto.MeetingSummaryResponse;
import com.moa.backend.domain.summary.service.MeetingSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/meetings/{meetingId}/summary")
public class MeetingSummaryController implements MeetingSummaryApi {

    private final MeetingSummaryService summaries;

    @GetMapping
    @Override
    public MeetingSummaryResponse getSummary(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        return summaries.getSummary(meetingId, userId);
    }
}

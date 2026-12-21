package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.service.MeetingEvents;
import com.moa.backend.domain.meeting.service.ParticipantService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class MeetingEventController implements MeetingEventApi {

    private final MeetingEvents meetingEvents;
    private final ParticipantService participantService;

    @GetMapping(value = "/meetings/{meetingId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Override
    public SseEmitter subscribe(@AuthenticationPrincipal Long userId, @PathVariable UUID meetingId, HttpServletResponse response) throws IOException {
        participantService.requireParticipant(meetingId, userId);

        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");

        return meetingEvents.subscribe(meetingId, userId);
    }
}

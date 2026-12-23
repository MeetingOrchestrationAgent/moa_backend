package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.AgentJoinResponse;
import com.moa.backend.domain.meeting.service.MeetingAgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/meetings/{meetingId}/agent")
public class MeetingAgentController implements MeetingAgentApi {

    private final MeetingAgentService agentService;

    @PostMapping("/join")
    @Override
    public ResponseEntity<AgentJoinResponse> joinAgent(@PathVariable UUID meetingId, @AuthenticationPrincipal Long userId) {
        MeetingAgentService.JoinResult result = agentService.join(meetingId, userId);
        return ResponseEntity.status(result.started() ? HttpStatus.ACCEPTED : HttpStatus.OK).body(result.response());
    }
}

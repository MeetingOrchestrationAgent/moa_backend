package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.AgentEventRequest;
import com.moa.backend.domain.meeting.dto.AgentEventResponse;
import com.moa.backend.domain.meeting.service.AgentEventService;
import com.moa.backend.global.config.AgentProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/meetings/{meetingId}/agent-events")
public class AgentEventController implements AgentEventApi {

    private final AgentEventService agentEventService;
    private final AgentProperties agentProperties;

    @PostMapping
    @Override
    public AgentEventResponse receiveEvent(@PathVariable UUID meetingId,
                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                           @RequestBody(required = false) AgentEventRequest event) {
        requireServiceToken(authorization);
        return agentEventService.receive(meetingId, event);
    }

    private void requireServiceToken(String authorization) {
        if (!agentProperties.hasServiceToken() || authorization == null
                || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new CustomException(ErrorCode.UNAUTHENTICATED);
        }
        byte[] given = authorization.substring(7).strip().getBytes(StandardCharsets.UTF_8);
        byte[] expected = agentProperties.getServiceToken().getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(given, expected)) {
            throw new CustomException(ErrorCode.UNAUTHENTICATED);
        }
    }
}

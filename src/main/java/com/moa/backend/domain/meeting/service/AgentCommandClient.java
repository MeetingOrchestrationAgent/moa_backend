package com.moa.backend.domain.meeting.service;

import com.moa.backend.global.config.AgentProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.domain.meeting.entity.Meeting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Map;
import java.util.UUID;

/**
 * M01. 백엔드 → 봇 명령 POST {botUrl}/internal/v1/meetings/{meetingId}/agent-commands.
 * 봇은 명령을 받기만 하고(202) 결과는 M02 상태 보고로 알려 준다.
 */
@Component
public class AgentCommandClient {

    private static final Logger log = LoggerFactory.getLogger(AgentCommandClient.class);
    private final AgentProperties properties;
    private final RestClient restClient;

    public AgentCommandClient(AgentProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.properties = properties;
        this.restClient = builder.clone()
                .baseUrl(properties.getBotUrl().toString())
                .requestFactory(requestFactory)
                .build();
    }

    public CommandResult send(UUID meetingId, String agentConnectionId, String type, Map<String, Object> payload) {
        return send(meetingId, agentConnectionId, type, payload, null);
    }

    public void setAudioForwarding(Meeting meeting, boolean enabled) {
        CommandResult result = send(meeting.getMeetingId(), meeting.getAgentConnectionId(),
                "SET_AUDIO_FORWARDING", Map.of("enabled", enabled), meeting.getProcessingEpoch());
        if (!result.accepted()) {
            throw new CustomException(ErrorCode.BOT_UNAVAILABLE);
        }
    }

    public void stopAudioAfterCommit(Meeting meeting) {
        UUID meetingId = meeting.getMeetingId();
        String connectionId = meeting.getAgentConnectionId();
        Long epoch = meeting.getProcessingEpoch();
        if (connectionId == null || epoch == null) {
            return;
        }
        // DB 수집 권한을 먼저 닫아 명령 전달이 실패해도 현재 전사를 저장하지 않는다.
        W01Events.afterCommit(() -> sendStop(meetingId, connectionId, epoch));
    }

    private void sendStop(UUID meetingId, String connectionId, long epoch) {
        try {
            CommandResult result = send(meetingId, connectionId, "SET_AUDIO_FORWARDING", Map.of("enabled", false), epoch);
            if (!result.accepted() && !Objects.equals(result.reasonCode(), "STALE_EPOCH")) {
                log.warn("봇의 수집 중지 거절. 회의 {} 세대 {}", meetingId, epoch);
            }
        } catch (CustomException exception) {
            log.warn("봇에 수집 중지 명령을 전달하지 못했습니다. 회의 {} 세대 {}", meetingId, epoch);
        }
    }

    private CommandResult send(UUID meetingId, String agentConnectionId, String type, Map<String, Object> payload, Long epoch) {
        if (!properties.hasServiceToken()) {
            throw new CustomException(ErrorCode.BOT_UNAVAILABLE);
        }
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("commandId", UUID.randomUUID().toString());
        command.put("agentConnectionId", agentConnectionId);
        command.put("type", type);
        if (epoch != null) {
            command.put("processingEpoch", epoch);
        }
        command.put("payload", payload);

        CommandResult result;
        try {
            result = restClient.post()
                    .uri("/internal/v1/meetings/{meetingId}/agent-commands", meetingId)
                    .headers(headers -> headers.setBearerAuth(properties.getServiceToken()))
                    .body(command)
                    .retrieve()
                    .body(CommandResult.class);
        } catch (RestClientException exception) {
            throw new CustomException(ErrorCode.BOT_UNAVAILABLE);
        }
        if (result == null) {
            throw new CustomException(ErrorCode.BOT_UNAVAILABLE);
        }
        return result;
    }

    public record CommandResult(String commandId, boolean accepted, String reasonCode) {
    }
}

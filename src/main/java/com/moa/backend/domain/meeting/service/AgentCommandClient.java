package com.moa.backend.domain.meeting.service;

import com.moa.backend.global.config.AgentProperties;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * M01. 백엔드 → 봇 명령 POST {botUrl}/internal/v1/meetings/{meetingId}/agent-commands.
 * 봇은 명령을 받기만 하고(202) 결과는 M02 상태 보고로 알려 준다.
 */
@Component
public class AgentCommandClient {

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
        if (!properties.hasServiceToken()) {
            throw new CustomException(ErrorCode.BOT_UNAVAILABLE);
        }
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("commandId", UUID.randomUUID().toString());
        command.put("agentConnectionId", agentConnectionId);
        command.put("type", type);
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

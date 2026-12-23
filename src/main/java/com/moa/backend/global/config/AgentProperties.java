package com.moa.backend.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.net.URI;

/**
 * 회의 봇(moa_meeting_bot) 연동 설정.
 * service-token 은 봇의 INTERNAL_SERVICE_TOKEN 과 같은 값으로, M01(백엔드 → 봇)과 M02(봇 → 백엔드) 양쪽 인증에 쓴다.
 * 비어 있으면 A04 는 503 BOT_UNAVAILABLE, M02 는 401 로 응답한다.
 */
@Getter
@ConfigurationProperties("moa.agent")
public class AgentProperties {

    private final URI botUrl;
    private final String serviceToken;

    public AgentProperties(@DefaultValue("http://127.0.0.1:3001") URI botUrl, String serviceToken) {
        if (botUrl.getHost() == null
                || !("http".equalsIgnoreCase(botUrl.getScheme()) || "https".equalsIgnoreCase(botUrl.getScheme()))) {
            throw new IllegalArgumentException("moa.agent.bot-url 은 HTTP(S) 주소여야 합니다.");
        }
        this.botUrl = botUrl;
        this.serviceToken = serviceToken == null || serviceToken.isBlank() ? null : serviceToken.strip();
    }

    public boolean hasServiceToken() {
        return serviceToken != null;
    }
}

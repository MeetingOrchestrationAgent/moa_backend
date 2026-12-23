package com.moa.backend.global.security.oauth;

import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/** Webex 회의 조회 GET /v1/meetings/{id}. 회의 호스트(또는 권한 있는 사용자)의 토큰이어야 읽힌다. */
@Component
public class WebexMeetingClient {

    private final RestClient restClient;

    public WebexMeetingClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = builder.clone()
                .baseUrl("https://webexapis.com")
                .requestFactory(requestFactory)
                .build();
    }

    /**
     * 봇이 들어갈 회의 주소(webLink)를 돌려준다.
     *
     * @throws Unauthorized 토큰이 만료되었거나 회의 조회 권한(scope)이 없을 때
     * @throws RestClientException 그 밖의 실패(권한 없는 회의, 없는 회의, 네트워크)
     */
    public String getJoinUrl(String accessToken, String webexMeetingId) {
        MeetingResponse meeting;
        try {
            meeting = restClient.get()
                    .uri("/v1/meetings/{id}", webexMeetingId)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(MeetingResponse.class);
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)) {
                throw new Unauthorized();
            }
            throw exception;
        }

        if (meeting == null) {
            throw new RestClientException("Webex 회의 응답이 비어 있습니다.");
        }
        String joinUrl = meeting.webLink() != null && !meeting.webLink().isBlank() ? meeting.webLink() : meeting.sipAddress();
        if (joinUrl == null || joinUrl.isBlank()) {
            throw new RestClientException("Webex 회의 응답에 입장 주소가 없습니다.");
        }
        return joinUrl;
    }

    public static class Unauthorized extends RestClientException {
        Unauthorized() {
            super("Webex 토큰이 만료되었거나 회의 조회 권한이 없습니다.");
        }
    }

    private record MeetingResponse(String webLink, String sipAddress) {
    }
}

package com.moa.backend.global.security.oauth;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Component
public class WebexPeopleClient {

    private final RestClient restClient;

    public WebexPeopleClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = builder.clone()
                .baseUrl("https://webexapis.com")
                .requestFactory(requestFactory)
                .build();
    }

    public String getMyUserId(String accessToken) {
        PersonResponse person = restClient.get()
                .uri("/v1/people/me")
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .body(PersonResponse.class);

        if (person == null || person.id() == null || person.id().isBlank()) {
            throw new RestClientException("Webex 사용자 응답에 ID가 없습니다.");
        }
        return person.id();
    }

    private record PersonResponse(String id) {
    }
}

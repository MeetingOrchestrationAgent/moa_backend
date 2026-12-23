package com.moa.backend;

import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class MoaBackendApplication {

    /**
     * 설정 파일에 값이 없을 때 쓰는 기본값.
     * open-in-view 를 켜 두면 SSE(GET /meetings/{id}/events) 요청이 처음 DB 를 읽을 때 빌린 연결을
     * 응답이 끝날 때까지(최대 30분) 붙잡아, 회의 화면을 몇 번 열고 닫으면 연결 풀이 바닥난다.
     */
    static final Map<String, Object> DEFAULTS = Map.of("spring.jpa.open-in-view", "false");

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(MoaBackendApplication.class);
        app.setDefaultProperties(DEFAULTS);
        app.run(args);
    }
}

package com.moa.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MoaBackendApplicationDefaultsTest {

    @Test
    void openInViewIsOffByDefault() {
        // SSE 응답이 DB 연결을 붙잡지 않도록 끈다 (이슈 #37)
        assertThat(MoaBackendApplication.DEFAULTS).containsEntry("spring.jpa.open-in-view", "false");
    }
}

package com.moa.backend.domain.user;

import com.moa.backend.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class UserRegistrationTest {

    private final UserRepository users;
    private final EntityManager database;

    UserRegistrationTest(ApplicationContext context) {
        users = context.getBean(UserRepository.class);
        database = context.getBean(EntityManager.class);
    }

    @Test
    void loginFillsWebexUserIdOfExistingUser() {
        String subject = UUID.randomUUID().toString();
        // webex_user_id 컬럼이 생기기 전에 가입한 사용자
        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", null);

        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", "webex-person-1");
        assertEquals("webex-person-1", webexUserId(subject));

        // Webex 응답이 비어 있으면 지우지 않는다
        users.registerIfAbsent("test", subject, subject + "@example.com", "테스트", null);
        assertEquals("webex-person-1", webexUserId(subject));
    }

    private String webexUserId(String subject) {
        database.flush();
        database.clear();
        return users.findForSignup("test", subject).orElseThrow().getWebexUserId();
    }
}

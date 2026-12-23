package com.moa.backend.domain.user.repository;

import com.moa.backend.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByIdAndTermsAgreedAtIsNotNull(Long id);

    List<User> findTop2ByEmailIgnoreCaseAndTermsAgreedAtIsNotNull(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.webexOidcIssuer = :issuer and u.webexOidcSub = :subject")
    Optional<User> findForSignup(@Param("issuer") String issuer, @Param("subject") String subject);

    /**
     * 처음 로그인하면 가입 대기 사용자를 만든다. 이미 있으면 Webex 사용자 ID 만 최신 값으로 맞춘다.
     * webex_user_id 컬럼이 생기기 전에 가입한 사용자도 다음 로그인에서 채워져야 전사 화자를 찾을 수 있다.
     */
    @Modifying
    @Query(value = """
            INSERT INTO users (webex_oidc_issuer, webex_oidc_sub, webex_user_id, email, name, auth_provider, created_at, status)
            VALUES (:issuer, :subject, :webexUserId, :email, :name, 'WEBEX', CURRENT_TIMESTAMP, 'PENDING')
            ON CONFLICT (webex_oidc_issuer, webex_oidc_sub) DO UPDATE SET webex_user_id = EXCLUDED.webex_user_id
            WHERE EXCLUDED.webex_user_id IS NOT NULL AND users.webex_user_id IS DISTINCT FROM EXCLUDED.webex_user_id
            """, nativeQuery = true)
    int registerIfAbsent(@Param("issuer") String issuer, @Param("subject") String subject,
                         @Param("email") String email, @Param("name") String name,
                         @Param("webexUserId") String webexUserId);
}

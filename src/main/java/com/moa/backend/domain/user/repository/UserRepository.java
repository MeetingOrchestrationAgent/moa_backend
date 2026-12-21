package com.moa.backend.domain.user.repository;

import com.moa.backend.domain.user.entity.User;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByIdAndTermsAgreedAtIsNotNull(Long id);

    List<User> findTop2ByEmailIgnoreCaseAndTermsAgreedAtIsNotNull(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.webexOidcIssuer = :issuer and u.webexOidcSub = :subject")
    Optional<User> findForSignup(@Param("issuer") String issuer, @Param("subject") String subject);

    @Modifying
    @Query(value = """
            INSERT INTO users (webex_oidc_issuer, webex_oidc_sub, webex_user_id, email, name, auth_provider, created_at, status)
            VALUES (:issuer, :subject, :webexUserId, :email, :name, 'WEBEX', CURRENT_TIMESTAMP, 'PENDING')
            ON CONFLICT (webex_oidc_issuer, webex_oidc_sub) DO NOTHING
            """, nativeQuery = true)
    int registerIfAbsent(@Param("issuer") String issuer, @Param("subject") String subject,
                         @Param("email") String email, @Param("name") String name,
                         @Param("webexUserId") String webexUserId);
}

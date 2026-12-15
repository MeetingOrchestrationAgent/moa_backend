package com.moa.backend.domain.user.entity;

import com.moa.backend.domain.user.enums.AuthProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Getter
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = {"webex_oidc_issuer", "webex_oidc_sub"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "webex_oidc_sub")
    private String webexOidcSub;

    @Column(name = "webex_oidc_issuer")
    private String webexOidcIssuer;

    @Column(name = "webex_user_id")
    private String webexUserId;

    @Column(name = "email")
    private String email;

    @Column(name = "nickname", length = 100)
    private String nickname;

    @Column(name = "name", length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", length = 30)
    @ColumnDefault("'WEBEX'")
    private AuthProvider authProvider = AuthProvider.WEBEX;

    @Column(name = "created_at")
    private Instant createdAt;
}

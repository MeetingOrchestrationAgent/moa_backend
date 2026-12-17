package com.moa.backend.domain.user.entity;

import com.moa.backend.domain.user.enums.AuthProvider;
import com.moa.backend.domain.user.enums.UserStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;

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

    @Column(name = "terms_agreed_at")
    private Instant termsAgreedAt;

    @Column(name = "marketing_agreed")
    private Boolean marketingAgreed;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30)
    private UserStatus status;

    public void initializeStatus() {
        if (status == null) {
            status = termsAgreedAt == null ? UserStatus.PENDING : UserStatus.ACTIVE;
        }
    }

    public void agreeToTerms(boolean marketing) {
        if (this.termsAgreedAt == null) {
            this.termsAgreedAt = Instant.now();
        }

        this.marketingAgreed = marketing;
        this.status = UserStatus.ACTIVE;
    }
}

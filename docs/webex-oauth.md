# Webex 로그인 실행

Webex Developer Portal에서 Integration을 등록하고 openid, email, profile, spark:people_read, meeting:schedules_read 권한을 사용한다.
Integration의 Scopes에 `spark:people_read`와 `meeting:schedules_read`를 활성화해야 한다.
로그인 성공 시 Webex 액세스 토큰으로 `/v1/people/me`를 조회해 응답의 `id`를 `users.webex_user_id`에 저장한다.
OIDC의 `sub`와 People API의 `id`는 구분해서 저장하며, 신규 회원 INSERT 시 `webex_user_id`도 함께 저장한다.
기존 회원은 `ON CONFLICT DO NOTHING`으로 갱신하지 않으므로, 이미 누락된 사용자 ID는 별도 보정이 필요하다.
사용자 조회가 실패하면 로그인 실패 응답을 반환하고, 조회 후 OAuth 세션의 Webex 토큰은 제거한다.
AI 입장(A04)에서 봇이 들어갈 회의 주소(`webLink`)를 읽도록, Webex 액세스 토큰만 Redis `moa:webex:token:{userId}` 에 토큰 만료 시각(최대 14일)까지 둔다. DB 와 리프레시 토큰은 쓰지 않는다. 토큰이 없거나 만료되면 A04 는 `409 WEBEX_REAUTH_REQUIRED` 로 다시 로그인을 요청한다 (moa_backend#21).
Redirect URI는 http://localhost:8080/api/v1/auth/webex/callback 과 정확히 일치시킨다.

## 실행 설정

Git에서 제외된 `src/main/resources/application-local.yml`에 설정한다.

```yaml
moa:
  auth:
    client-id: "Webex Integration의 Client ID"
    client-secret: "Webex Integration의 Client Secret"
    redirect-uri: "http://localhost:8080/api/v1/auth/webex/callback"
    frontend-redirect-uri: "http://localhost:3000/auth/complete"
    ticket-ttl: 60s
    access-token-ttl: 1h
  agent:
    bot-url: "http://127.0.0.1:3001"          # 회의 봇 주소 (기본값)
    service-token: "봇의 INTERNAL_SERVICE_TOKEN 과 같은 값"
jwt:
  secret: "32바이트 이상의 랜덤 키를 Base64로 인코딩한 값"
```

Client ID와 Client Secret은 Developer Portal에서 생성한 Integration 상세 페이지에서 확인한다.
기존 JWT 서명 키가 있으면 `jwt.secret`에 설정된 값을 사용한다.
로컬 서명 키는 PowerShell에서 `[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`로 생성할 수 있다.
같은 환경의 서버에는 동일한 서명 키를 설정한다.
PostgreSQL과 Redis를 먼저 실행하고 기존 Spring 프로필의 접속 설정을 사용한다.

| 설정 | 로컬 예시와 용도 |
| --- | --- |
| `ticket-ttl` | 60s. 일회용 로그인 티켓 수명 |
| `access-token-ttl` | 1h. MOA 액세스 토큰 수명 |

프론트 복귀 URI의 origin만 credential CORS를 허용한다.
배포 시 Redirect URI와 Frontend Redirect URI를 HTTPS 주소로 설정한다.
프론트와 백엔드가 서로 다른 사이트이면 세션 쿠키의 SameSite와 Secure 설정도 배포 환경에 맞춰야 한다.

## 호출 순서

1. 브라우저를 GET /api/v1/auth/webex/start 로 이동시킨다.
2. Webex 인증 후 Spring Security가 콜백을 처리한다. state, PKCE, 서명, issuer, audience, 만료, nonce와 UserInfo의 subject를 검증한다.
3. 검증된 (issuer, subject)로 기존 사용자를 찾고 신규 사용자는 DB에 PENDING으로 저장한다. 약관 동의를 제출하면 ACTIVE로 전환하고 JWT를 발급한다.
4. 프론트 복귀 주소의 fragment로 #status=LOGIN&ticket=... 또는 #status=SIGNUP&ticket=... 을 받는다. 프론트는 값을 읽은 뒤 fragment를 주소에서 제거한다.
5. LOGIN은 POST /api/v1/auth/token 에 {"loginTicket":"받은 티켓"}을 보낸다. SIGNUP은 약관 동의 후 POST /api/v1/users/signup 에 {"ticket":"받은 티켓","serviceTerms":true,"privacy":true,"voiceCollection":true,"marketing":false}를 보낸다.
6. 응답의 accessToken을 Authorization: Bearer 헤더로 전달해 GET /api/v1/users/me 를 호출한다.

토큰 교환 요청은 로그인한 브라우저의 세션 쿠키를 함께 보내야 한다.
프론트 fetch에서는 credentials: 'include'를 지정한다.
로그인과 가입 티켓은 한 번만 소비하고 성공 시 OAuth 세션을 종료한다.
응답은 accessToken, tokenType, expiresIn, user와 선택적 returnTo를 포함한다.
초대 코드 전달과 가입 후 프로젝트 참여는 아직 구현되지 않았다.

MOA 액세스 토큰은 HS256으로 서명한 JWT다. sub에는 MOA 내부 사용자 ID가 들어간다.
API 요청은 서명과 만료 등 JWT 클레임을 확인해 인증한다. Redis는 로그인 티켓 저장에 사용한다.
기존 불투명 액세스 토큰을 사용하던 사용자는 다시 로그인해야 한다.
Webex 토큰은 로그인 완료 시 authorized client 저장소에서 제거한다.
MOA refresh API는 제공하지 않으며 토큰 만료 시 다시 로그인한다.
토큰 교환 응답은 캐시하지 않는다.

OAuth 로그인 트랜잭션은 현재 서버의 HTTP 세션에 저장한다.
여러 서버에서는 Spring Session Redis 또는 세션 고정 라우팅 구성이 필요하다.

## 검증 범위

등록한 자격 증명으로 Webex 리다이렉트와 PostgreSQL·Redis 연동을 확인한다.
로그인 시 PKCE·nonce 생성과 state 검증, 티켓 재사용 및 다른 브라우저의 교환 차단도 확인한다.

- [Webex 공식 로그인 문서](https://developer.webex.com/create/docs/login-with-webex)
- [Spring Security OAuth2 문서](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorization-grants.html)

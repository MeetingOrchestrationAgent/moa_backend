# [API 명세서] v1

Spring Boot가 회의 제어, 동의, 음성 처리, 문답·요약 작업과 결과 저장을 담당한다.
Spring AI는 동일 애플리케이션에서 답변·요약·임베딩 모델을 호출하는 라이브러리로 사용한다.
Webex Meetings SDK 참가자 서비스는 회의 입장·퇴장 및 미디어 송수신을 맡으며,
Spring Boot와 내부 WebSocket으로 오디오를 교환한다.

## 1. 공통 규칙

- 공개 REST 경로 앞에 `/api/v1`을 붙인다. 표의 내부 경로는 전체 경로다.
  공개 REST는 MOA Bearer 인증, 내부 API와 미디어 채널은 서비스 인증을 사용한다.
- `meetingId`는 `Meeting.meeting_id`의 UUID 문자열이다.
  `webexMeetingId`는 검증·정규화한 실제 회의 발생 건의 외부 식별자다.
  Embedded App의 컨텍스트 식별값, 실제 회의 발생 건 식별자, SDK 입장 대상은 PoC에서 매핑을 확인한다. 반복 회의와 개인 회의실의 재사용 식별자는 단독 중복 키로 쓰지 않는다.
- `projectId`, `userId`, `participantId`, `interactionId`, `segmentId`, `summaryId`, `evidenceId`, `sourceId`는
  DB `bigint`를 JSON 문자열로 전달한다. `seq`와 `size`는 정수다. 시간은 UTC ISO 8601 문자열이다.
- 요청 표의 `?`는 생략 가능, 응답 스키마의 `?`는 키를 유지하면서 값이 `null`일 수 있다는 뜻이다. 나머지 필드는 필수다. 본문이 없는 요청은 표에 `없음`으로 표시한다.
- 목록은 `{items, nextCursor}` 구조다. `cursor`는 서버가 발급한 불투명 문자열이고 `size`는 기본 20, 최대 100이다. 다음 페이지가 없으면 `nextCursor=null`이다.
- 프로젝트 역할은 `OWNER / ADMIN / MEMBER`, 회의 역할은 `HOST / ADMIN / ATTENDEE`다. 회의 역할 변경과 종료는 해당 회의의 `HOST`만 가능하다. 프로젝트 소속과
  회의 참가·호스트 권한은 서버가 검증하며 사용자 요청의 역할 값으로 회의 권한을 부여하지 않는다. 회의 데이터는 해당 프로젝트의 현재 멤버이면서 회의 참가 기록이 있는 사람에게 제공한다.
- `201`은 새 리소스 생성, `202`는 비동기 처리 접수다. 클라이언트는 최종 상태를 조회하거나 이벤트로 받는다. 실패 응답은 `{code, message, requestId}`다. 아래 상태값과 운영 정책은
  ERD의 코드·제약이 확정되기 전 적용할 설계안이다.

### 저장 위치

| 데이터                                       | 저장 위치 및 기준                                                          |
|-------------------------------------------|---------------------------------------------------------------------|
| 사용자 인증 식별자                                | `Users`. OIDC의 `(webex_oidc_issuer, webex_oidc_sub)`를 인증 식별자로 사용한다. 
 검증 가능한 매핑이 있는 경우에만 `webex_user_id`를 연결한다. |
| 프로젝트·멤버                                   | `Project`, `Project_Member`. 멤버 식별자는 `(project_id, user_id)`다.      |
| 회의·참가자                                    | `Meeting`, `Participant`. 실시간 참석 여부는 Redis,                         
 회의 참가 이력은 PostgreSQL에서 관리한다.              |
| 동의·수집·질문 잠금                               | Redis. 현재 참가자별 동의, 수집 상태, 질문 잠금, 처리 세대 `processingEpoch`를 저장한다.     

상태 복구가 불가능하면 수집을 닫은 뒤 참석·동의를 다시 확인한다.
장기 동의 이력이 필요하면 별도 저장 구조를 결정한다. |
| 전사·문답·근거·요약 | 각각 `Transcript_Segment`, `Interaction`, `Interaction_Evidence`, `Meeting_Summary`.
요약용 임베딩은 내부 필드다. |
| 프로젝트 목표·기한·제약 | 현재 `Project`에는 해당 필드가 없다. 기존 프로젝트 조건 저장 API는 스키마와
조건 이력 범위를 정한 뒤 추가할 수 있다. |

## 2. 사용자 · 프로젝트와 Spring Boot

- 토큰 양식

  ### 비교와 추천

  |  | JWT | 불투명 토큰 | 세션 쿠키 |
      | --- | --- | --- | --- |
  | 검증 방법 | 서명 확인(저장소 조회 없음) | Redis 조회 | Redis 조회 |
  | 즉시 로그아웃·차단 | 어려움 | 쉬움 | 쉬움 |
  | Embedded App(iframe) 호환 | 좋음 | 좋음 | **확인 필요** |
  | 서버 여러 대 확장 | 쉬움 | Redis 공유로 해결 | Redis 공유로 해결 |
  | Spring 구현 난이도 | 보통 | 쉬움 | 가장 쉬움 |

  이 프로젝트에는 **불투명 토큰**이 더 잘 맞는다고 봐요.

    - Redis가 이미 있어서 조회 비용이 문제가 안 돼요.
    - 권한은 어차피 회의마다 서버가 DB로 확인하기로 했으니, JWT에 정보를 담는 장점(조회 없이 검증)이 거의 살아나지 않아요.
    - 동의 철회나 세션 강제 종료처럼 **즉시 끊어야 하는 상황**이 명세에 많아요.

| ID   | Method · URL                                    | 비고                                                                                          | Request body 및 Query                                    | Response body                                                                                                                  | 호출 방향                                       | 권한           | 성공                         |
|------|-------------------------------------------------|---------------------------------------------------------------------------------------------|---------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------|--------------|----------------------------|
| U01. | `GET /auth/webex/start`                         | 서버가 로그인 트랜잭션을 시작하고 Webex 인가 화면으로 보낸다.                                                       | 선택 Query inviteCode (초대 링크에서 시작한 로그인)                   | 없음, Location 헤더                                                                                                                | React 프론트(브라우저) → Spring Boot               | 공개           | 302                        |
| U02. | `GET /auth/webex/callback`                      | 코드 교환과 ID 토큰 검증 후 첫 접속 사용자를 생성한다. 일회용 loginTicket을 발급하고 React 복귀 URL의 프래그먼트(#)에 담아 리다이렉트한다. | 성공 Query `code, state`                                  | 본문 없음. Location: [https://moa.example/auth/complete#loginTicket=](https://moa.example/auth/complete#loginTicket=)<ticket> (예시) | 브라우저 → Spring Boot (Webex 인증 서버의 302 리다이렉트) | 로그인 트랜잭션 소유자 | 302                        |
| U03. | `POST /auth/token`                              | 짧게 유지되는 LOGINTICKET（ 일회용 티켓）을 MOA 토큰으로 교환한다.                                                | `loginTicket` opaque token                              | accessToken (JWT), tokenType, expiresIn, user: User, returnTo? (초대 로그인 시 MOA 내부 상대 경로)                                         | React 프론트(브라우저) → Spring Boot               | 로그인 완료 사용자   | 200                        |
| U04. | `GET /users/me`                                 | 로그인 사용자 정보를 조회한다.                                                                           | 없음                                                      | `User`                                                                                                                         | React 프론트(브라우저) → Spring Boot               | 로그인          | 200                        |
| P01. | `POST /projects`                                | 프로젝트를 만들고 생성자를 `OWNER`로 등록한다.                                                               | `name`                                                  | `Project`                                                                                                                      | React 프론트(브라우저) → Spring Boot               | 로그인          | 201                        |
| P02. | `GET /projects`                                 | 내가 속한 프로젝트를 조회한다.                                                                           | Query `cursor?, size?`                                  | `items: Project[], nextCursor?`                                                                                                | React 프론트(브라우저) → Spring Boot               | 로그인          | 200                        |
| P03. | `GET /projects/{projectId}`                     | 프로젝트 상세와 내 역할을 조회한다.                                                                        | 없음                                                      | `Project`                                                                                                                      | React 프론트(브라우저) → Spring Boot               | 프로젝트 멤버      | 200                        |
| P04. | `PATCH /projects/{projectId}`                   | 프로젝트 이름을 수정한다.                                                                              | `name`                                                  | `Project`                                                                                                                      | React 프론트(브라우저) → Spring Boot               | 프로젝트 관리 권한   | 200                        |
| P06. | `GET /projects/{projectId}/members`             | 멤버와 프로젝트 역할을 조회한다.                                                                          | Query `cursor?, size?`                                  | `items: Member[], nextCursor?`                                                                                                 | React 프론트(브라우저) → Spring Boot               | 프로젝트 멤버      | 200                        |
| P07. | `POST /projects/{projectId}/members`            | 가입을 완료한 사용자를 이메일 목록으로 찾아 `MEMBER`로 등록하거나 복구한다. 응답은 입력 순서를 따른다. 실패하면 전체 요청을 롤백한다.            | `{"emails":["first@example.com","second@example.com"]}` | `Member[]`                                                                                                                     | React 프론트(브라우저) → Spring Boot               | 프로젝트 관리 권한   | 201 (신규 포함) / 200 (모두 재등록) |
| P08. | `PATCH /projects/{projectId}/members/{userId}`  | 소유권을 유지한 채 다른 멤버의 관리 권한을 바꾼다.                                                               | `role` (`ADMIN` 또는 `MEMBER`)                            | `Member`                                                                                                                       | React 프론트(브라우저) → Spring Boot               | 프로젝트 소유자     | 200                        |
| P09. | `DELETE /projects/{projectId}`                  | • 프로젝트 삭제  (연관 기록인 프로젝트 요약, 전사 기록, 참여자까지 삭제)                                                | 없음                                                      | 없음                                                                                                                             | React 프론트(브라우저) → Spring Boot               | 프로젝트 소유자     | 204                        |
| P10. | `DELETE /projects/{projectId}/members/{userId}` | • 프로젝트 멤버 삭제                                                                                

• Project_Member.removedAt에 제거 시각을 기록해 프로젝트·회의 접근을 해제하고 기존 참가 이력을 보존한다.
소유자 제거는 409 CANNOT_REMOVE_OWNER. P06.은 활성 멤버만 반환하며 P07. 재등록 시 기존 *멤버십을* 복구한다. | 없음 | 없음 | React 프론트(브라우저) → Spring
Boot | 프로젝트 소유자 | 204 |

`User` = `userId, name?, email?, authProvider, createdAt`

`Project` = `projectId, name, createdAt, endedAt?, myRole`

`Member` = `projectId, userId, name?, role`

**P07. 이메일 목록 처리**

- 이메일은 양끝 공백을 제거하고 대소문자를 구분하지 않는다. 제외된 멤버는 `removedAt`을 비우고 `MEMBER`로 복구한다.
- 목록이 없거나 비어 있거나, 이메일 형식이 잘못되거나, 같은 계정이 목록에 두 번 이상 있으면 `400 INVALID_REQUEST`를 반환한다.
- 일치하는 가입 계정이 없으면 `404 USER_NOT_FOUND`, 여러 개면 `409 MEMBER_EMAIL_AMBIGUOUS`, 이미 참여 중이면 `409 MEMBER_ALREADY_EXISTS`를 반환한다.

U01.–U03.은 서버 주도 Authorization Code + PKCE 설계안이다. 서버가 `state`, `nonce`, PKCE verifier를 로그인 트랜잭션에 묶고 ID 토큰의 서명, 발급자, 대상,
만료와 nonce를 검증한다. 콜백은 일회용 티켓을 사용해 정해진 앱 복귀 위치로 이동한다. Webex 로그인과 개인 정보 보호 모드에서 반환되는 Embedded App 사용자 정보는 서로 다른
계약이다. [Login with Webex](https://developer.webex.com/create/docs/login-with-webex)

## 3. Webex Embedded App과 Spring Boot

### 회의 등록 · AI 입장 · 수집 제어

> `/projects/{projectId}` : 해당 프로젝트에서의 조작
`/meetings/{meetingId}` : 해당 미팅에서의 조작
>

| ID                                        | Method · URL                            | 비고                            | Request body 및 Query                   | Response body                   | 호출 방향                         | 권한      | 성공  |
|-------------------------------------------|-----------------------------------------|-------------------------------|----------------------------------------|---------------------------------|-------------------------------|---------|-----|
| A01. | `POST /projects/{projectId}/meetings` | 프론트가 전달한 Webex 회의를 프로젝트에 연결하고 로그인한 등록자를 MOA 회의의 HOST로 기록한다. | `webexMeetingId, title, webexJoinUrl?, webexScheduledMeetingId?` | `Meeting` | React 프론트(브라우저) → Spring Boot | 활성 프로젝트 멤버 | 201 |
| A10.                                      | `GET /projects/{projectId}/meetings`    | 내 참가 기록이 있는 프로젝트 회의 목록을 조회한다. | Query `cursor?, size?, meetingStatus?` | `items: Meeting[], nextCursor?` | React 프론트(브라우저) → Spring Boot | 프로젝트 멤버 | 200 |
| A02.                                      | `GET /meetings/{meetingId}`             | DB 회의 정보와 현재 연결 상태를 조회한다.     | 없음                                     | `MeetingDetail`                 | React 프론트(브라우저) → Spring Boot | 회의 참가자  | 200 |
| A03. | `GET /meetings/by-webex` | 임베디드 앱이 Embedded SDK 로 받은 Webex 회의 ID 로 등록된 MOA 회의를 찾는다. 미등록 회의와 프로젝트 멤버가 아닌 사용자는 모두 `404 MEETING_NOT_FOUND`. | Query `webexMeetingId` (이전 이름 `webexMeetingRef`) | `Meeting` | React 프론트(브라우저) → Spring Boot | 회의가 속한 프로젝트의 활성 멤버 | 200 |
| A04. | `POST /meetings/{meetingId}/agent/join` | AI 봇을 회의에 들여보낸다. 봇에 M01 `JOIN` 을 보내고 `202 CONNECTING`, 이미 입장 중이거나 연결돼 있으면 명령 없이 `200`. 봇이 들어갈 주소는 저장된 `webexJoinUrl` 을 쓰고, 없으면 요청자의 Webex 토큰으로 `GET /v1/meetings/{id}` 의 `webLink` 를 읽어 저장한다 (moa_backend#21). `{id}` 는 A01 에서 받은 `webexScheduledMeetingId` 이고, 없으면 `webexMeetingId` 다 (moa_backend#26). 오류 `409 WEBEX_REAUTH_REQUIRED`(다시 로그인), `409 WEBEX_JOIN_URL_UNAVAILABLE`, `409 AGENT_JOIN_REJECTED`, `503 BOT_UNAVAILABLE`. | 없음 | `meetingId, agentStatus` | React 프론트(브라우저) → Spring Boot | 회의 관리자 (`HOST`, `ADMIN`) | 202 / 200 |
| A05. | `POST /meetings/{meetingId}/consent` | 내 음성 수집 동의·거절·철회. 거절·철회하면 수집 중이던 회의는 `WAITING_CONSENT` 로 멈춘다. | `{decision}` (`ACCEPTED`, `DECLINED`, `REVOKED`) | `myConsent, collectionStatus, consentSatisfied` | React 프론트(브라우저) → Spring Boot | 회의 참가자 | 200 |
| A06. | `POST /meetings/{meetingId}/collection` | 음성 수집 시작·일시중지·재개. `START` 는 `STOPPED`, `RESUME` 은 `PAUSED`·`WAITING_CONSENT`, `PAUSE` 는 `COLLECTING` 에서 쓴다. | `{action}` (`START`, `PAUSE`, `RESUME`) | `collectionStatus, consentSatisfied` | React 프론트(브라우저) → Spring Boot | 회의 관리자 (`HOST`, `ADMIN`) | 200 |
| A07. | `GET /meetings/{meetingId}/participants` | 회의 참여자 목록 조회 |
Query `cursor?, size?` | `items: Participant[], nextCursor?` | React 프론트(브라우저) → Spring Boot | 회의 참가자 | 200 |
| A21. | `POST /meetings/{meetingId}/participants/me` | MOA 참가를 등록한다. 신규 참가자의 역할은 `ATTENDEE`이며 재요청 시 기존 기록과 역할을 반환한다. | 없음 | `Participant` | React 프론트(브라우저) → Spring Boot | 활성 프로젝트 멤버 | 200 |
| A22. | `PATCH /meetings/{meetingId}/participants/{participantId}/role` | 같은 회의의 활성 참가자 역할을 변경한다. | `{role}` (`ADMIN` 또는 `ATTENDEE`) | `Participant` | React 프론트(브라우저) → Spring Boot | 활성 프로젝트 멤버인 회의 `HOST` | 200 |
| A09. | `POST /meetings/{meetingId}/end` | MOA 회의를 `COMPLETED`로 변경하고 종료 시각과 전사 삭제 예정일을 저장한다. 다시 호출하면 저장된 종료 정보를 반환한다. | 없음 | `meetingId, meetingStatus, endedAt?, rawTranscriptDeleteAt?` | React 프론트(브라우저) → Spring Boot | 활성 프로젝트 멤버인 회의 `HOST` | 200 |
| I01. | `POST /api/v1/meetings/{meetingId}/invites` | 공유용 MOA 초대 링크를 발급한다. 초대 링크 복사 버튼은 inviteUrl을 복사한다. | Path
meetingId (UUID). 본문 없음. | `{inviteUrl, expiresAt}` | React → Spring Boot | 프로젝트 소유자 또는 회의 관리자 | 201 |
| I02. | `GET /join/{inviteCode}` | • 프로젝트 멤버 유무 확인
• React 초대 페이지를 연다. 로그인 상태이면 I03.을 호출하고, 로그인이 필요하면 MOA 로그인 화면을 표시한다. | Path inviteCode. 본문 없음. | `React 페이지 (HTML)` |
사용자 브라우저 → React 웹 호스트 | 공개 | 200 |

### MOA 회의 초대 링크 및 로그인 리다이렉트

- **로그인 및 회의초대 플로우**

    ```mermaid
    sequenceDiagram
        autonumber
        actor Host as 회의 관리자
        actor User as 참가자(브라우저)
        participant React as MOA 웹(React)
        participant API as Spring Boot
        participant Auth as Webex 인증(OAuth)
        participant Meet as Webex 회의
        participant EA as Embedded App
    
        %% 1. 초대 링크 발급
        Host->>API: I01. POST /meetings/{meetingId}/invites
        opt 저장된 Webex 입장 URL 없음 (AI 입장 전)
            API->>API: 발급자의 Webex 토큰으로 GET /v1/meetings/{id} 조회 후 저장
        end
        API->>API: inviteCode 해시 · meetingId · expiresAt 저장
        alt 검증된 Webex 입장 URL 없음
            API-->>Host: 409 WEBEX_JOIN_URL_UNAVAILABLE
        else 발급 성공
            API-->>Host: 201 { inviteUrl, expiresAt }
            Host-)User: 초대 링크 공유
        end
    
        %% 2. 초대 링크 열기
        User->>React: I02. GET /join/{inviteCode}
    
        alt 로그인 상태 (유효한 accessToken)
            Note over React: 바로 I03. 호출로 진행
        else 미로그인 또는 토큰 만료
            React-->>User: MOA 로그인 화면 표시
            User->>API: U01. GET /auth/webex/start?inviteCode=...
            API->>API: 로그인 트랜잭션에 inviteCode 보관
            API-->>User: 302 Webex 인가 화면
            User->>Auth: Webex 로그인
            Auth-->>User: 302 /auth/webex/callback?code&state
            User->>API: U02. GET /auth/webex/callback
            API->>Auth: 코드 교환 · ID 토큰 검증
            API->>API: 사용자 생성(첫 접속) · 초대 문맥을 loginTicket에 연결
            API-->>User: 302 /auth/complete#loginTicket=...
            User->>React: /auth/complete
            React->>API: U03. POST /auth/token { loginTicket }
            API-->>React: 200 { accessToken, user, returnTo=/join/{inviteCode} }
            React->>React: returnTo로 복귀
        end
    
        %% 3. 초대 검증 및 Webex 입장 URL 획득
        React->>API: I03. GET /meeting-invites/{inviteCode} (Bearer)
        API->>API: 초대 만료 · 회의 상태 · 프로젝트 멤버십 재확인
    
        alt 검증 성공
            API-->>React: 200 { projectMember=true, meetingId, webexJoinUrl } (캐시 금지)
            React->>User: webexJoinUrl로 브라우저 이동
            User->>Meet: Webex 회의 입장
    
            %% 4. 회의 진입 후
            Meet->>EA: Embedded App 열림
            EA->>EA: MOA 인증 상태 확인
            EA->>API: A21. POST /meetings/{meetingId}/participants/me
            API-->>EA: 200 Participant
        else 인증 없음 · 토큰 만료
            API-->>React: 401 UNAUTHENTICATED → 로그인 흐름으로
        else 프로젝트 멤버 아님
            API-->>React: 200 { projectMember=false, joinRequestStatus }
            React->>API: 참여 요청 버튼 클릭 시 I04. POST /meeting-invites/{inviteCode}/join-requests
        else 초대 코드 없음
            API-->>React: 404 MEETING_INVITE_NOT_FOUND
        else 초대 만료 또는 회의 종료
            API-->>React: 410 MEETING_INVITE_EXPIRED / 409 MEETING_ALREADY_ENDED
        end
    ```

| ID                                                  | Method · URL               | 비고                                      | Request body 및 Query          | Response body | 호출 방향 | 권한 | 성공 |
|-----------------------------------------------------|----------------------------|-----------------------------------------|-------------------------------|---------------|-------|----|----|
| U01.                                                | `GET /auth/webex/start`    | • 서버가 로그인 트랜잭션을 시작하고 Webex 인가 화면으로 보낸다. 
 • 초대 링크로 들어온 경우 선택 쿼리 `inviteCode`를 로그인 트랜잭션에 보관한다. | Query `inviteCode?`        | 없음, Location 헤더                         | React 프론트(브라우저) → Spring Boot | 공개            | 302   |
| U02.                                                | `GET /auth/webex/callback` | • 코드 교환과 ID 토큰 검증 후 첫 접속 사용자를 생성한다.     

• 로그인 트랜잭션에 보관된 초대 문맥을 일회용 `loginTicket`에 연결한다.
• `/auth/complete#loginTicket=<ticket>`으로 리다이렉트한다. | 성공 Query `code, state` | 본문 없음, Location 헤더 | 브라우저 → Spring Boot (
Webex 인증 서버의 302 리다이렉트) | 로그인 트랜잭션 소유자 | 302 |
| U03. | `POST /auth/token` | • 짧게 유지되는 일회용 `loginTicket`을 MOA 토큰으로 교환한다.
• 티켓에 초대 문맥이 있으면 `returnTo`(예: `/join/{inviteCode}`)를 반환한다. `returnTo`는 서버가 생성한 MOA 내부 상대 경로이며, 일반 로그인에서는 생략한다.
• React는 `returnTo`로 이동한 뒤 I03.을 호출한다. | `loginTicket` | `accessToken, tokenType, expiresIn, user: User, returnTo?` |
React 프론트(브라우저) → Spring Boot | 로그인 완료 사용자 | 200 |
| I01. | `POST /api/v1/meetings/{meetingId}/invites` | • 공유용 MOA 초대 링크를 발급한다. 초대 링크 복사 버튼은 `inviteUrl`을 복사한다.
• 서버는 `inviteCode`의 해시, `meetingId`, `expiresAt`을 저장한다.
• 여러 프로젝트 멤버가 같은 링크를 사용할 수 있으며, 만료 시각에 도달하거나 회의가 종료되면 사용할 수 없다.
• 저장된 Webex 입장 URL이 없으면 발급자의 Webex 토큰으로 Webex 회의를 조회해 저장한 뒤 발급한다 (AI 입장 전에도 발급 가능, moa_backend#34).
• 실패: 검증된 Webex 입장 URL을 확보할 수 없으면 `409 WEBEX_JOIN_URL_UNAVAILABLE`, 발급자의 Webex 토큰이 없거나 만료되면 `409 WEBEX_REAUTH_REQUIRED` | Path `meetingId` (UUID). 본문
없음. | `{inviteUrl, expiresAt}` | React → Spring Boot | 프로젝트 소유자 또는 회의 관리자 | 201 |
| I02. | `GET /join/{inviteCode}` | React 초대 페이지를 연다.
• **로그인 상태:** I03.을 호출하고, 검증에 성공하면 `webexJoinUrl`로 브라우저를 이동시킨다.
• **미로그인 또는 토큰 만료:** MOA 로그인 화면을 표시하고 U01.에 `inviteCode`를 전달해 Webex 인증을 시작한다. U02. → U03. 후 `/join/{inviteCode}`로 돌아와
I03.을 호출한다. | Path `inviteCode`. 본문 없음. | React 페이지 (HTML) | 사용자 브라우저 → React 웹 호스트 | 공개 | 200 |
| I03. | `GET /api/v1/meeting-invites/{inviteCode}` | 유효한 초대의 프로젝트 멤버십과 본인의 참여 요청 상태를 확인한다. Webex 주소와 회의 ID는 활성 멤버에게만 반환한다. | 없음 | `{projectMember, meetingId?, webexJoinUrl?, joinRequestStatus?}` | React → Spring Boot | 인증 사용자 | 200 |
| I04. | `POST /api/v1/meeting-invites/{inviteCode}/join-requests` | 비멤버가 참여를 요청한다. 대기·거절된 요청이 있으면 그 요청을 반환한다. | 없음 | `ProjectJoinRequest` | React → Spring Boot | 인증 사용자 | 200 |
| I05. | `GET /api/v1/projects/{projectId}/join-requests` | 승인 대기 중인(`PENDING`) 참여 요청만 조회한다. | 없음 | `ProjectJoinRequest[]` | React → Spring Boot | 프로젝트 OWNER | 200 |
| I06. | `PATCH /api/v1/projects/{projectId}/join-requests/{requestId}` | 참여 요청을 판정하고 승인 시 멤버십을 함께 저장한다. 이미 처리한 요청에 같은 결정을 다시 보내면 기존 결과를 반환한다. | `{status}` (`APPROVED` 또는 `REJECTED`) | `ProjectJoinRequest` | React → Spring Boot | 프로젝트 OWNER | 200 |

`ProjectJoinRequest` = `requestId, userId, name, email, status, requestedAt`.

- 초대 링크는 발급 후 24시간 동안 사용할 수 있다. 회의 종료 시 `409 MEETING_ALREADY_ENDED`, 링크 만료 시 `410 MEETING_INVITE_EXPIRED`를 반환한다.
- 회원가입 여부는 Webex OAuth 콜백의 `status=LOGIN` 또는 `status=SIGNUP`으로 구분한다. 실제 티켓 교환 경로는 `POST /api/v1/auth/login`과 `POST /api/v1/auth/signup`이며 요청의 공통 필드는 `ticket`이다. 성공 시 받은 `returnTo`로 이동한다.
- 참여 요청은 프로젝트 단위다. 요청을 접수한 회의가 종료되더라도 OWNER는 프로젝트 참여 요청을 승인할 수 있다. 회의 입장 시에는 초대 유효성과 회의 상태를 다시 확인한다.

`Meeting` = `meetingId, projectId, webexMeetingId, webexJoinUrl?, title, meetingStatus, agentStatus, startedAt?, endedAt?, rawTranscriptDeleteAt?`

`MeetingDetail` = `Meeting`의 모든
필드 + `myParticipantId, myRole, collectionStatus, myConsent, consentSatisfied`.

`Participant` = `participantId, userId, name?, role, isPresent` (`isPresent`는 상태를 재확인 중이면 `null`).

- A05.–A06.의 수집 대상은 활성 프로젝트 멤버인 참가자다. `consentSatisfied` 는 이들 전원이 `ACCEPTED` 인지다. 수집 중 미동의 참가자가 A21.로 들어오거나 누가 거절·철회하면 `WAITING_CONSENT` 로 멈추고, 동의가 다시 모여도 재개(`RESUME`)는 관리자가 한다.
- A06.의 `START`·`RESUME` 은 AI 가 연결되지 않았으면 `409 AGENT_NOT_CONNECTED`, 전원 동의가 아니면 `409 CONSENT_REQUIRED`, 지금 상태에서 쓸 수 없는 동작이면 `409 INVALID_COLLECTION_STATE` 다. 이미 목표 상태면 그대로 200 을 반환한다. 수집 상태가 바뀌면 W01 `COLLECTION_STATUS_CHANGED` 를 보낸다.
- A21.은 로그인 사용자와 활성 프로젝트 멤버 여부를 확인해 MOA 참가 기록을 저장한다. 실제 Webex 참석 검증은 별도 연동 범위이므로 `isPresent`는 `null`이다. 종료된 회의는 `409 MEETING_ALREADY_ENDED`를 반환한다.
- A22.는 회의 참가 기록의 `participantId`를 받는다. 다른 회의 소속이거나 존재하지 않는 참가 기록은 `404 PARTICIPANT_NOT_FOUND`를 반환한다. `HOST` 부여는 `400 INVALID_REQUEST`, 주최자 기록 변경은 `403 FORBIDDEN`이다.

- A01.의 `webexMeetingId`는 프론트에서 확보한 실제 Webex 회의 발생 건 ID다. 등록자의 ID는 MOA 인증 정보에서 가져오고 활성 프로젝트 멤버인지 검증한다. 등록자는 MOA의 `HOST`로 기록되며 Webex 측 호스트 권한 검증은 별도 연동 범위다.
- 회의와 주최자 참가 기록은 한 트랜잭션으로 저장한다. 초기 상태는 `IN_PROGRESS`와 `DISCONNECTED`다. `webexJoinUrl`은 선택이며, 제공할 때는 `webex.com` 또는 그 하위 도메인의 HTTPS 참가 주소를 전달한다. 제공하지 않으면 등록자의 Webex 토큰으로 한 번 조회해 저장한다. 조회에 실패해도 등록은 성공하고, 초대 링크 발급(I01)이나 AI 입장(A04) 때 다시 조회한다.
- A01.의 `webexScheduledMeetingId`는 선택이며 Embedded SDK `meeting.id`(예약 회의 ID)다. `webexMeetingId`로 쓰는 `meeting.instanceId`는 회의를 시작할 때마다 새로 생기는 파생 ID라 Webex 회의 조회 API가 받지 않으므로(`400 Invalid meeting id`), A04는 이 값으로 `webLink`를 조회한다.
- 동일 Webex 회의의 중복 등록은 DB 유니크 제약으로 막고 `409 MEETING_EXISTS`를 반환한다. 기존 `meetingId`는 같은 프로젝트인 경우에만 반환한다.
- A03.은 MOA 회의를 찾기만 한다. 참가 기록은 만들지 않으므로, 찾은 뒤 A21.로 참가를 등록한다. 다른 프로젝트 회의의 존재를 드러내지 않도록 미등록과 권한 없음을 같은 404로 응답한다.
- A03.의 참석자 확인은 검증된 Webex 참가자 매핑을 전제로 한다. 앱 실행이나 클라이언트의 Webex ID 제출만으로 참가 권한을 주지 않는다. MVP는 프로젝트 멤버만 MOA 대상으로 삼는다. 혼합
  오디오에서 게스트 또는 미식별 참가자의 음성을 배제할 수 없으면 수집을 막고 관리자에게 `UNVERIFIED_ATTENDEE` 상태를 표시한다.
- A05.–A06.은 현재 수집 대상 전원 동의를 기본 정책으로 가정한다. 새 미동의 참석자 입장·동의 철회·참석 확인 실패 시 수집을 중단하고 대기 상태로 전환한다. 동의 조건 복구 후 관리자가 재개한다.
- A09.는 MOA 회의 상태를 종료한다. `rawTranscriptDeleteAt`은 `endedAt`에서 30일 뒤로 설정한다. 종료된 회의의 새 질문은 `409 MEETING_ALREADY_ENDED`를 반환한다. A09 및 M02 `WEBEX_MEETING_ENDED`로 회의가 종료되면 J05. 요약 작업을 접수한다.

### 4. AI 질의응답 · 전사 · 요약

| ID                     | Method · URL                                                     | 비고                                                                                           | Request body 및 Query          | Response body                               | 호출 방향                         | 권한                 | 성공  |
|------------------------|------------------------------------------------------------------|----------------------------------------------------------------------------------------------|-------------------------------|---------------------------------------------|-------------------------------|--------------------|-----|
| A12.                   | `POST /meetings/{meetingId}/interactions`                        | **• v1: 버튼 및 채팅 질문**                                                                         
 • v2: 음성 호출 추가         | 음성 `{channel: VOICE}`, 채팅 `{channel: CHAT, questionText}`        | `interactionId, meetingId, channel, invocationType, status`                                  | React 프론트(브라우저) → Spring Boot | 현재 회의 참석자                                   | 202                           |
| A13.                   | `POST /meetings/{meetingId}/interactions/{interactionId}/cancel` | 진행 중인 질문의 수집·생성·송출을 중단한다.                                                                    
 이미 취소된 경우 200을 반환한다.   | 없음                                                               | `interactionId, status`                                                                      | React 프론트(브라우저) → Spring Boot | 질문자 본인 또는 회의 관리자                            | 202 / 200                     |
| A14.                   | `GET /meetings/{meetingId}/interactions`                         | **• v1 : 공개 음성 및 공개 채팅 문답 조회 (화면정의서 7페이지)**                                                  
 • v2 :  개인 채팅 문답 조회 추가 | Query `cursor?, size?, channel?`                                 | `items: Interaction[], nextCursor?`                                                          | React 프론트(브라우저) → Spring Boot | 회의 참가자                                      | 200                           |
| A15.                   | `GET /meetings/{meetingId}/interactions/{interactionId}`         | 질문·답변·처리 상태·답변 근거를 조회한다.                                                                     | 없음                            | `Interaction` + `evidence: Evidence[]`      | React 프론트(브라우저) → Spring Boot | 문답 열람 권한           | 200 |
| A16.                   | `GET /meetings/{meetingId}/transcripts`                          | 확정 전사를 발언 순서로 조회하거나 재접속 시 누락 전사를 복구한다. (화면정의서 8페이지)                                          | Query `cursor?, afterSeq?, size?`      | `items: TranscriptSegment[], nextCursor?, nextAfterSeq?` | React 프론트(브라우저) → Spring Boot | 회의 참가자             | 200 |
| A17.                   | `GET /meetings/{meetingId}/summary`                              | 종료 후 요약의 생성 상태와 최신 요약을 조회한다.                                                                 | 없음                            | `status, summary: Summary?, errorCode?`     | React 프론트(브라우저) → Spring Boot | 회의 참가자             | 200 |
| A20.                   | `DELETE /meetings/{meetingId}`                                   | 종료된 Mate 회의와 전사·AI 대화·답변 근거·요약·참가 기록을 삭제한다. 회의 캐시와 임베딩도 정리한다. 미종료 회의는 409 MEETING_NOT_ENDED. | 없음                            | 없음                                          | React 프론트(브라우저) → Spring Boot | 프로젝트 소유자 또는 회의 관리자 | 204 |

`Interaction` = `interactionId, meetingId, askedByParticipantId?, channel, invocationType, questionText?, answerText?, status, questionStartedAt?, questionEndedAt?, responseStartedAt?, responseEndedAt?, failReason?`

`Evidence` = `evidenceId, sourceType, sourceId?, sourceUrl?, available`

`TranscriptSegment` = `segmentId, meetingId, seq, speakerParticipantId?, speakerDisplayName?, speakerStatus, transcriptType, transcriptStatus, text?, startedAt, endedAt`

`Summary` = `summaryId, meetingId, summary, createdAt`

`Deletion` = `deletionId, meetingId, status, completedAt?, errorCode?`

- A12.에서 `BUTTON`·`CHAT`은 서버가 채널로부터 결정하고 `WAKEWORD`는 내부 감지 이벤트로 생성한다. `askedByParticipantId`는 로그인한 사용자의 참가 ID에서 결정하고 호출어
  화자를 확인할 수 없을 때만 `null`을 허용한다. 음성 호출은 `COLLECTING` 상태에서 허용한다. 채팅은 마이크 수집 없이 접수하되 회의의 읽기 권한과 처리 상태를 확인한다.
- MVP는 회의별 한 건의 질문 잠금을 사용한다. 질문 접수 API의 필수 `Idempotency-Key` 헤더를 동일 참가자·회의·요청에 재사용하면 같은 `interactionId`를 반환한다. 다른 요청이
  잠금을 선점한 경우 `409 INTERACTION_IN_PROGRESS`를 반환한다. 질문자 없는 호출어 문답은 회의 관리자에게 취소 권한을 둔다. 종료된 답변은 취소 요청에서 409를 반환한다.
- A14.–A15.에서 개인 채팅은 질문자 본인만 열람한다. 채팅 본문과 답변의 실시간 이벤트도 질문자에게만 전송하며 공용 회의 요약 입력에서 제외한다.
- A16. 기본 조회는 발화 시작 시각과 구간 ID 오름차순으로 반환한다. 시각이 없는 기존 행은 마지막에 반환한다. 다음 페이지는 응답의 `nextCursor`를 요청의 `cursor`에 그대로 전달한다.
  재연결 복구에서 `afterSeq`를 명시하면 `seq > afterSeq`를 순번 오름차순으로 반환하고 `nextAfterSeq`로 이어 읽는다. 두 커서를 함께 전달하면 400을 반환한다.
  페이지 크기는 기본 20, 최대 200이다. 다음 페이지가 없으면 커서가 null이다. 초안 전사는 이벤트로 전달하고 확정 전사와 구간 마커만 저장한다.
- A17.의 `status`는 `NOT_REQUESTED / PENDING / READY / FAILED`다. 완료 시 `summary`를 반환하고 실패 시 `errorCode`를 반환한다.
  진행 상태와 결과는 `Meeting_Summary`에서 읽는다. 실패 또는 일정 시간 내 완료되지 않은 작업은 `SUMMARY_GENERATION_FAILED`로 조회된다.
- A18.–A19.는 **원문만 조기 삭제하는 범위로 가정한 선택 기능**이다. 회의가 끝나고 요약의 원문 사용이 끝난 후 접수하며 작업 상태 저장소가 필요하다. 기존 회의 전체 데이터 삭제 흐름을 유지하려면 삭제
  대상과 요약·문답·근거의 보존 정책을 먼저 확정해야 한다. 자동 삭제와 수동 삭제 모두 원문 전사 근거를 `available=false`로 조회할 수 있게 처리한다. 요약·문답에 인용된 원문까지 삭제해야 한다면
  별도 정책이 필요하다.

### 요청과 응답 JSON 예시

**A01. 회의 등록 요청** · `POST /api/v1/projects/12/meetings`

```
{
  "webexMeetingId": "webex-occurrence-01",
  "webexScheduledMeetingId": "4fed49727bd946e18d3d3a991cf3cf6b",
  "webexJoinUrl": "https://example.webex.com/meet/team",
  "title": "Webex AI Agent 스프린트 회의"
}
```

**A01. 응답** · 201 Created

```
{
  "meetingId": "018f6a40-d114-7d4c-9ce6-79bb18f091ea",
  "projectId": "12",
  "webexMeetingId": "webex-occurrence-01",
  "webexJoinUrl": "https://example.webex.com/meet/team",
  "title": "Webex AI Agent 스프린트 회의",
  "meetingStatus": "IN_PROGRESS",
  "agentStatus": "DISCONNECTED",
  "startedAt": null,
  "endedAt": null,
  "rawTranscriptDeleteAt": null
}
```

**A12. 채팅 질문 요청** · `POST /api/v1/meetings/{meetingId}/interactions`

```
{"channel":"CHAT","questionText":"금요일까지 구현 가능한 범위가 어디까지야?"}
```

**A12. 응답** · 202 Accepted

```
{
  "interactionId": "531",
  "meetingId": "018f6a40-d114-7d4c-9ce6-79bb18f091ea",
  "channel": "CHAT",
  "invocationType": "CHAT",
  "status": "QUEUED"
}
```

## 4. 실시간 이벤트 · Embedded Apps SDK

| ID                        | Method · URL 또는 SDK 동작                            | 비고                                  | Request                             | Response         | 호출 방향                              |
|---------------------------|---------------------------------------------------|-------------------------------------|-------------------------------------|------------------|------------------------------------|
| E01.                      | `GET /embedded/webex`                             | 회의 안에서 MOA 화면을 연다.                  | 없음                                  | 200 · HTML       | Webex 클라이언트(내장 브라우저) → React 웹 호스트 |
| E02.                      | `app.onReady()` → `app.context.getMeeting()`      | •회의 정보를 가져오는 메소드 (회의 제목, 시작 시간…)    
 • 회의 컨텍스트를 읽어 A03.에 전달한다. | 현재 Embedded App 컨텍스트                              | `Meeting` 객체 또는 SDK 오류              | React 프론트 → Webex Embedded Apps SDK |
| E03.                      | `app.context.getUser()`                           | • MOA 임베디드 앱을 열고 있는 사용자 한 명의 정보     
 • 화면에 표시할 수 있는 정보를 읽는다.   | 현재 앱 사용자 컨텍스트                                     | `User` 객체 또는 SDK 오류                 | React 프론트 → Webex Embedded Apps SDK |
| W01.                      | `GET /api/v1/meetings/{meetingId}/events` | 초기 화면은 A02.로 구성하고 접속 후 변경 사항을 반영한다. 서버가 회의 참가 권한을 확인한다. | `Authorization: Bearer <accessToken>` | 200 · `text/event-stream` | React 프론트(브라우저) → Spring Boot |

Embedded Apps SDK 문서는 `getUser()`의 개인 정보가 보호 설정에 따라 원래 값 또는 파생값일 수 있다고 설명한다. SDK에서 읽은 값을 OIDC의 `sub`나 회의 참가자 식별자와 동일하게
가정하지 않는다. [Embedded Apps API Reference](https://developer.webex.com/docs/embedded-apps-api-reference)

W01 구독은 30분 뒤 서버가 끝내고, 그 사이 15초마다 주석 `:ping` 을 보낸다. Vite·ngrok 같은 프록시는 서버가 끝낸 스트림을 클라이언트에 알리지 않을 수 있으므로, 클라이언트는 한동안(프론트 45초) 아무것도 받지 못하면 다시 연결하고 놓친 내용을 다시 읽는다 (moa_backend#32).

현재 W01은 연결 직후 `READY`를 보내고, 질문 등록과 AI 답변 조각·완료·실패·취소 및 확정 전사(`TRANSCRIPT_FINAL`)를 같은 SSE 연결로 전달한다. 연결 예시는 [회의 채팅 연동 문서](../meeting-chat.md)에서 확인한다.

아래는 W01 회의 이벤트 목록이다.

| 이벤트 `type`                   | `payload`                                                     | 대상                        |
|------------------------------|---------------------------------------------------------------|---------------------------|
| `MEETING_STATUS_CHANGED`     | `meetingStatus, startedAt?, endedAt?, rawTranscriptDeleteAt?` | 해당 회의 참석자                 |
| `AGENT_STATUS_CHANGED`       | `agentStatus, reasonCode?`                                    | 해당 회의 참석자                 |
| `COLLECTION_STATUS_CHANGED`  | `collectionStatus, consentSatisfied, reasonCode?`             | 해당 회의 참석자                 |
| `PARTICIPANT_CHANGED`        | `participantId, isPresent`                                    | 해당 회의 참석자                 |
| `TRANSCRIPT_PARTIAL`         | `utteranceId, text, speakerParticipantId?, startedAt`         | 전사 열람 권한이 있는 해당 회의 참석자    |
| `TRANSCRIPT_FINAL`           | `utteranceId, segment: TranscriptSegment`                     | 전사 열람 권한이 있는 해당 회의 참석자    |
| `INTERACTION_STATUS_CHANGED` | `interactionId, status, reasonCode?`                          | 음성 문답은 회의 참석자, 개인 채팅은 질문자 |
| `SUMMARY_STATUS_CHANGED`     | `status, summaryId?, errorCode?`                              | 해당 회의 참석자                 |

이벤트 공통 필드는 `type, meetingId, eventSequence, occurredAt, payload`다. `eventSequence`는 변경 적용 순서와 재접속 후 최신 상태 확인에 쓰는 문자열이다.
권한별 필터링으로 번호가 건너뛸 수 있다. 재접속 시 A02.와 A16.으로 복구하고 질문과 요약 상태는 각각 A15., A17.에서 확인한다.

## 5. Spring Boot와 Meetings SDK 참가자 서비스

| ID   | Method · URL                                            | 비고                                                                                                   | Request                                                                   | 성공 · Response                                                   | 호출 방향                                                                                |
|------|---------------------------------------------------------|------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------|-----------------------------------------------------------------|--------------------------------------------------------------------------------------|
| M01. | `POST /internal/v1/meetings/{meetingId}/agent-commands` | AI 입장·퇴장, 마이크 수신 전달 및 TTS 재생 중단을 지시한다.                                                               | `commandId, agentConnectionId, type, processingEpoch?, payload`           | 202 · `commandId, accepted`                                     | Spring Boot → SDK 참가자 서비스                                                            |
| M02. | `POST /internal/v1/meetings/{meetingId}/agent-events`   | 입장·참석·실제 TTS 재생·Webex 종료를 보고한다.                                                                      | `eventId, agentConnectionId, type, processingEpoch?, occurredAt, payload` | 200 · `eventId, disposition`                                    | SDK 참가자 서비스 → Spring Boot                                                            |
| M03. | `WSS /internal/v1/meetings/{meetingId}/media`           | SDK가 연결을 시작한다. Webex 수신 음성과 합성 음성을 같은 연결에서 양방향으로 전달한다.                                               | 서비스 Bearer 인증 → `MEDIA_HELLO` → 오디오 프레임                                   | 101 → `MEDIA_READY` → TTS 오디오 프레임                               | SDK 참가자 서비스 → Spring Boot                                                            |
| M04. | `meeting.on('media:ready', handler)`                    | Webex 회의의 원격 오디오 스트림을 받는다. M01의 `SET_AUDIO_FORWARDING`이 활성화된 동안에만 음성을 M03의 `INPUT_AUDIO` 프레임으로 전달한다. | 회의 `meeting` 객체에 이벤트 핸들러 등록                                               | 콜백에서 `media.type === 'remoteAudio'`이면 `media.stream`으로 회의 음성 수신 | 핸들러 등록 시 SDK 참가자 서비스 → Webex Meetings SDK, 이벤트 수신 시 Webex Meetings SDK → SDK 참가자 서비스 |

| ID   | `type`                                                 | `payload` 및 동작                                                                                                                   |
|------|--------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|
| M01. | `JOIN`                                                 | `{webexMeetingId, joinDestination}`. 검증한 SDK 입장 대상에 접속한다.                                                                        |
| M01. | `LEAVE`                                                | `{}`. AI 참가자의 연결을 종료한다.                                                                                                          |
| M01. | `SET_AUDIO_FORWARDING`                                 | `{enabled}`. 활성화 시 해당 `processingEpoch`의 수신 프레임을 Spring Boot에 전달한다.                                                              |
| M01. | `STOP_PLAYBACK`                                        | `{interactionId}`. 지정 문답의 재생과 대기 오디오를 중단한다.                                                                                      |
| M02. | `AGENT_STATUS_CHANGED`                                 | `{agentStatus, reasonCode?}`. 로비·입장·재연결·실패를 보고한다.                                                                                |
| M02. | `ATTENDANCE_SNAPSHOT`                                  | `{rosterVersion, attendees: [{webexParticipantRef, verifiedWebexUserId?}]}`. 확인된 사용자만 프로젝트 멤버에 연결한다. 미식별 참석자도 수집 허용 여부 판단에 포함한다. |
| M02. | `WEBEX_MEETING_STARTED / WEBEX_MEETING_ENDED`          | `{startedAt}` 또는 `{endedAt}`. 실제 회의 시각을 반영하며 종료는 A09.와 동일한 MOA 종료 흐름을 실행한다.                                                      |
| M02. | `PLAYBACK_STARTED / PLAYBACK_ENDED / PLAYBACK_STOPPED` | `{interactionId, at}`. 실제 송출 시각을 문답의 응답 시각에 반영한다.                                                                                |

`agentConnectionId`는 Spring Boot가 발급하는 SDK 참가자 연결 ID다. `processingEpoch`는 수집을 시작·중단할 때 변경되는 처리
세대다. `SET_AUDIO_FORWARDING`, `STOP_PLAYBACK` 및 세 `PLAYBACK_*` 이벤트에는 필수다. 취소·종료의 재생 중단 명령에는 대상 문답이 시작된 세대를 사용한다. 연결 및 참석
이벤트는 활성 `agentConnectionId`와 `rosterVersion`을 기준으로 처리한다. 명령과 이벤트의 재시도에는 원래 ID를 그대로 사용한다. 이벤트의 `disposition`
은 `APPLIED / DUPLICATE / IGNORED`다.

현재 구현 (moa_backend#21):
- M01 은 `moa.agent.bot-url` 로 보내고, M01·M02 모두 `Authorization: Bearer {moa.agent.service-token}` 으로 인증한다. 봇의 `INTERNAL_SERVICE_TOKEN` 과 같은 값이다.
- A04 가 `JOIN` 마다 새 `agentConnectionId` 를 만들어 회의에 저장한다. 이 ID 가 아닌 M02 보고는 `IGNORED` 다.
- M02 `AGENT_STATUS_CHANGED` 는 저장 뒤 W01 `AGENT_STATUS_CHANGED` 로 알린다. `DISCONNECTED`·`FAILED` 면 수집을 `STOPPED` 로 멈춘다 (`reasonCode: AGENT_DISCONNECTED`).
- M02 `WEBEX_MEETING_ENDED` 는 회의를 `COMPLETED` 로 바꾸고 W01 `MEETING_STATUS_CHANGED` 로 알린다.
- M02 `TRANSCRIPT_SEGMENT`(#23)는 봇이 STT를 완료한 뒤 `payload: {utteranceId, text, startedAt, endedAt, speakerWebexUserId?, speakerDisplayName?}`을 보낸다. 현재 연결의 진행 중인 회의가 `COLLECTING`일 때만 반영한다. 나머지는 `IGNORED`다. 발화 ID와 본문은 공백이 아닌 문자열이며 시작 시각은 종료 시각보다 앞서야 한다. 잘못된 전사 입력은 400이다.

- 같은 회의에 저장된 `eventId` 또는 `utteranceId`가 다시 들어오면 `DUPLICATE`로 답한다. 전사 외 이벤트는 Redis에 `eventId`를 하루 동안 기록한다.
- 회의별 순번으로 저장한 뒤 W01 `TRANSCRIPT_FINAL`의 `payload`에 `utteranceId`와 `segment`를 보낸다. 일반 발언은 DB의 `MEETING_SPEECH / ACTIVE`를 API의 `SPEECH / FINAL`로 변환한다. 단일 활성 화자의 Webex 사용자 ID가 현재 회의의 활성 참가자 한 명과 일치하면 해당 ID를 `speakerParticipantId`에 연결하고 `ESTIMATED`를 사용한다. 후보가 복수이거나 참가자와 일치하지 않으면 `speakerParticipantId=null`, `speakerStatus=UNKNOWN`이다.
- 단일 활성 화자의 Webex 표시 이름이 있으면 참가자 매핑 결과와 관계없이 `transcript_segment.speaker_display_name`에 저장한다. W01 `TRANSCRIPT_FINAL`과 A16 저장 전사 조회는 이 값을 `speakerDisplayName`으로 반환한다. 화면에서는 A07 참가자 목록의 이름을 우선 사용하고, 참가자 이름을 찾지 못하면 `speakerDisplayName`을 표시한다.
- A06 시작·재개 시 M01 `SET_AUDIO_FORWARDING`으로 새 수집 세대를 연다. 중지 시 저장 권한을 먼저 닫고 M01로 봇의 입력을 중단한다. M02 전사 보고는 현재 수집 세대와 일치해야 저장한다.

### M03. 미디어 메시지

| 메시지                     | 전송 필드                                                                 | 의미                                                                | 호출방향              |
|-------------------------|-----------------------------------------------------------------------|-------------------------------------------------------------------|-------------------|
| `MEDIA_HELLO` (JSON)    | `type, agentConnectionId, inboundFormats[], outboundFormats[]`        | 연결 ID와 양방향 지원 오디오 포맷을 제안한다. 각 포맷은 `codec, sampleRate, channels`다. | SDK → Spring Boot |
| `MEDIA_READY` (JSON)    | `type, inboundFormat, outboundFormat`                                 | 송수신에 적용할 포맷을 선택한다. 전사 수집 권한은 별도의 `SET_AUDIO_FORWARDING`으로 제어한다.   | Spring Boot → SDK |
| `INPUT_AUDIO` (binary)  | 헤더 `type, processingEpoch, frameSeq, capturedAt` + 오디오 바이트            | 회의 수신 오디오를 전달한다. `frameSeq`는 처리 세대별로 증가한다.                        | SDK → Spring Boot |
| `OUTPUT_AUDIO` (binary) | 헤더 `type, processingEpoch, interactionId, chunkSeq, isLast` + 오디오 바이트 | 합성 오디오를 문답별 순서로 전달한다. 빈 마지막 청크를 허용한다.                             | Spring Boot → SDK |
| `MEDIA_ERROR` (JSON)    | `type, code`                                                          | 예를 들어 포맷 합의 실패 또는 유효하지 않은 연결을 알리고 연결을 닫는다.                        | Spring Boot → SDK |

바이너리 메시지는 4바이트 big-endian 헤더 길이, UTF-8 JSON 헤더, 오디오 바이트 순서로 구성하는 초안이다. Spring Boot는 인증된 연결의 회의·처리 세대와 Redis 수집 허용 상태를
검사한 뒤 STT에 전달한다. SDK는 취소한 문답과 만료된 세대의 재생 데이터를 폐기한다. 입력과 출력 버퍼는 크기를 제한하고, 입력 프레임 유실은 `GAP` 구간으로 남긴다.

| ID   | SDK 내부 동작                     | 입력                   | 결과                  |
|------|-------------------------------|----------------------|---------------------|
| S01. | SDK 초기화·등록                    | SDK 서비스용 Webex 자격 증명 | Webex 회의 SDK 객체 준비  |
| S02. | SDK 회의 객체 생성·`meeting.join()` | 검증한 입장 대상 및 입장 옵션    | 입장 시도, 로비·입장 결과 관측  |
| S03. | 미디어 연결 및 오디오 이벤트 구독           | 오디오 옵션·송출용 스트림       | 원격 오디오 수신, 송출 상태 관측 |
| S04. | SDK 회의 퇴장                     | 활성 회의 객체             | 참가자 연결·미디어 정리       |

입장·미디어 설정은 Webex Meetings SDK 문서의 흐름을 따른다. 실제 입장 대상 매핑, 믹스 오디오의 화자 식별 범위, 합성 음성 송출은 적용 SDK 버전과 회의 설정으로 PoC 검증이
필요하다. [SDK 등록](https://developer.webex.com/meeting/docs/sdks/webex-meetings-sdk-authorization-device-registration) · [회의 입장 및 미디어](https://developer.webex.com/meeting/docs/sdks/webex-meetings-sdk-web-join-a-meeting)

## 6. Spring Boot 내부 음성 처리와 Spring AI

Spring Boot의 Java 서비스가 M03. 오디오 수신, 발화 구간·호출어 감지, 문답 상태, 회의 맥락 조회, 전사·답변·요약 저장을 관리한다. Spring AI는 같은 애플리케이션에 의존성으로 추가한다.
답변·요약은 `ChatClient`, 임베딩은 `EmbeddingModel`로 처리한다. 아래 표는 Java 호출과 작업
계약이다. [ChatClient](https://docs.spring.io/spring-ai/reference/api/chatclient.html) · [EmbeddingModel](https://docs.spring.io/spring-ai/reference/api/embeddings.html)

| ID                         | 호출 시점                                         | 입력                                                                                                                                     | 출력 및 반영                                                                                                                      |
|----------------------------|-----------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| J01.                       | M03.의 수신 오디오 → 발화 구간 처리·STT                   | `meetingId, processingEpoch, utteranceId`, 프레임 또는 오디오 구간, 포맷과 시각                                                                       | 전사 중간 결과가 있으면 W01.로 전달한다. 확정 결과는 `text, startedAt, endedAt, speakerParticipantId?, speakerStatus`로 매핑하고 회의별 `seq`를 부여해 저장한다. |
| J02.                       | STT 결과 → AI 채팅 답변                             
 (호출어 감지 및 TTS 답변은 V2에서 구현) | 확정된 전사 구간, `processingEpoch`                  | 확정된 전사 텍스트를 `questionText`로 사용하고, 발화 시작·종료 시각을 `questionStartedAt`, `questionEndedAt`에 기록한다. AI 답변을 생성해 회의 채팅에 표시한다(`channel = CHAT`). |
| J03.                       | 확정 음성 질문 또는 A12. 채팅 → 회의 맥락 조회 및 `ChatClient` | `interactionId, questionText, throughSeq`, 권한을 검증한 전사·구간 공백·요약 및 근거 후보                                                                 | `answerText, evidence[]`를 저장한다. 모델이 반환한 근거 식별값은 서버가 후보·열람 범위와 대조한다. 채팅은 저장 후 `COMPLETED`가 된다.                                |
| J04. (V2에서 구현)             | J03. 답변 저장 → TTS                              | `meetingId, interactionId, processingEpoch, answerText`, 음성 옵션 및 출력 포맷                                                                 | 합성 오디오를 M03.으로 보낸다. 실제 재생 시작·종료는 M02.에서 받아 `SPEAKING / COMPLETED`와 응답 시각을 기록한다.                                              |
| J05.                       | A09. 회의 종료 → `ChatClient` 요약 작업               | `jobId, meetingId, throughSeq`, 확정 회의 전사와 공백 정보                                                                                        | 요약 텍스트를 `Meeting_Summary`에 저장하고 A17.과 W01.에 상태를 반영한다.                                                                        |
| J06.                       | J05. 요약 저장 → `EmbeddingModel`                 | `summaryId`, 요약 텍스트, 선택한 임베딩 모델                                                                                                        | 선택 기능이다. `embedding, embeddingModel`을 요약에 반영한다. 임베딩 실패 시 요약 조회는 가능하고 임베딩 작업만 재시도한다.                                          |

### 실시간 STT와 TTS 연결

| 항목        | Spring Boot 구현 계약                                                                                                                                    |
|-----------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| 실시간 STT   | Java STT 어댑터가 선택한 제공자의 WebSocket 또는 SDK로 오디오를 스트리밍하고 중간·확정 결과를 돌려받는 구성을 기본으로 한다. Spring AI에 사용할 제공자·버전이 연속 오디오 입력과 원하는 결과 계약을 지원하면 해당 구현을 어댑터에 연결한다. |
| 구간 STT    | 발화 구간 단위 처리로 MVP를 구성하는 경우, 완결된 오디오 구간을 `Resource`로 만들어 Spring AI의 `TranscriptionModel`에 전달할 수 있다. 이 방식에서는 구간 확정 후 결과가 화면에 반영된다.                      |
| TTS       | 선택한 제공자·Spring AI 버전의 음성 합성 모델 또는 Java SDK를 사용한다. 음성 전체를 한 번에 받는 구현과 청크 스트리밍 구현 모두 M03. 포맷으로 변환해 SDK에 전달한다.                                          |
| 발화·호출어·화자 | 발화 시작·종료 판단, 호출어 매칭, 질문 잠금은 Java 애플리케이션에서 제어한다. 화자 식별값은 SDK 또는 STT가 제공하는 근거로 검증하고, 회의 참가자에 매핑할 수 없으면 `UNKNOWN`을 기록한다.                                |

Spring AI의 채팅 응답 스트리밍, STT 전사 응답의 스트리밍, 실제 라이브 오디오 스트림 입력은 각기 확인할 기능이다. Spring AI와 Spring Boot 버전, 음성 제공자와 모델을 확정하는 단계에서
라이브 입력, 중간 결과, 한국어 지연, 지원 포맷과 취소 동작을
검증한다. [Transcription API](https://docs.spring.io/spring-ai/reference/api/audio/transcriptions.html) · [StreamingTranscriptionModel](https://docs.spring.io/spring-ai/docs/current/api/org/springframework/ai/audio/transcription/StreamingTranscriptionModel.html) · [TTS API](https://docs.spring.io/spring-ai/reference/2.0/api/audio/speech.html) · [Spring AI 의존성](https://docs.spring.io/spring-ai/reference/getting-started.html)

### 상태와 비동기 작업 처리

- A06. 시작·재개 시 Spring Boot가 수집 조건을 확인하고 새 `processingEpoch`를 열어 M01.로 전달을 활성화한다. 일시중지·동의 철회 시 Spring Boot의 수집 권한을 먼저 닫고
  SDK 전달 중단, STT 입력 종료, 해당 음성 문답과 대기 TTS 정리를 진행한다. 수집 중단이나 연결 오류 이후 이전 세대 결과는 저장·표시·송출하기 전에 폐기한다.
- `throughSeq`는 각 질문 접수 시점 또는 요약용 전사 스냅샷 확정 시점에 기록한 마지막 전사 순번이다. 그 순번까지의 확정 회의 발언과 정지·누락 구간을 전달한다. 공용 요약에는 현재 A14·A15에서 회의 참가자 전체에 공개하는 CHAT 문답과 저장된 근거를 함께 사용한다. 질문자만 볼 수 있는 개인 채팅은 해당 질문에만 사용한다.
- A12.와 A09.는 문답 또는 요약 작업 접수 상태를 기록한 뒤 응답한다. 모델 호출은 요청 스레드와 DB 트랜잭션을 점유하지 않는 비동기 작업에서 수행한다. 문답은 `interactionId`,
  요약은 `jobId`를 기준으로 중복 반영을 막고, 결과 저장 시 작업 상태를 다시 확인한다.
- A13. 취소는 문답을 `CANCELING`으로 전환하고 진행 중인 생성·합성 작업 및 SDK 재생을 중지한다. 제공자 호출을 중단할 수 없는 경우에도 늦게 도착한 결과는 반영하지 않는다. 기존 답변과 근거가
  이미 저장된 음성 문답은 조회 시 취소 상태와 함께 제공한다.
- A09. 종료는 음성 입력과 진행 중 문답을 정리하고 새로운 질문 접수를 막는다. 최종 전사 조회 범위를 확정한 뒤 요약을 생성한다. A18. 원문 삭제는 Spring Boot가 DB와 원문 파생 캐시 정리를
  수행하고 A19. 조회 결과를 갱신한다.

## 7. 상태 · 제약 · 오류

### 상태값 초안

| 필드                                  | 값                                                                                 | 기준                                                  |
|-------------------------------------|-----------------------------------------------------------------------------------|-----------------------------------------------------|
| `meetingStatus`                     | `REGISTERED, ACTIVE, ENDING, ENDED`                                               | 등록 후 검증된 회의 시작에 `ACTIVE`, MOA 종료 완료에 `ENDED`를 기록한다. |
| `agentStatus`                       | `DISCONNECTED, CONNECTING, LOBBY, CONNECTED, RECONNECTING, FAILED`                | SDK 참가자 연결 상태다. `CONNECTED`와 수집 가능 여부를 개별로 체크한다.    |
| `collectionStatus`                  | `STOPPED, WAITING_CONSENT, COLLECTING, PAUSED`                                     | 회의 음성 수집 상태다. 수집 대상 전원 동의와 `agentStatus=CONNECTED` 일 때만 `COLLECTING` 이 된다. |
| `myConsent`                         | `PENDING, ACCEPTED, DECLINED, REVOKED`                                            | 최초 미동의와 기존 동의 철회를 구분한다.                             |
| `channel / invocationType`          | `VOICE, CHAT` / `BUTTON, WAKEWORD, CHAT`                                          | 문답의 응답 채널과 호출 방식을 기록한다.                             |
| `Interaction.status`                | `QUEUED, LISTENING, GENERATING, SPEAKING, COMPLETED, CANCELING, CANCELED, FAILED` | 채팅은 음성 수집·재생 단계를 생략한다.                              |
| `speakerStatus`                     | `IDENTIFIED, ESTIMATED, UNKNOWN, NOT_APPLICABLE`                                             | 화자 ID가 검증되지 않으면 `speakerParticipantId=null`이다.      |
| `transcriptType / transcriptStatus` | `SPEECH, QUESTION, GAP` / `FINAL, PAUSED, AUDIO_GAP`                              | 확정 발언은 텍스트를 저장한다. `GAP`은 화자와 텍스트가 없고 시작·종료 시각을 갖는다. |
| `sourceType`                        | `TRANSCRIPT, SUMMARY, EXTERNAL, DOCUMENT`                                         | 유형별 원천에 맞춰 서버에서 검증한다.                               |
| `Deletion.status`                   | `PENDING, RUNNING, COMPLETED, FAILED`                                             | DB와 원문 캐시 정리가 모두 끝난 시점에 완료를 반환한다.                   |

### ERD와 구현이 함께 보장할 규칙

| 대상                       | 적용할 규칙                                                                                                                                                                                             |
|--------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Participant`            | `(meeting_id, user_id)` 중복 방지. `(project_id, user_id)`는 `Project_Member`에서 검증하고, `Participant.project_id`와 `Meeting.project_id`의 일치는 서버에서 확인하거나 `(meeting_id, project_id)` 복합 FK로 보장한다.            |
| 문답·전사의 참가자 참조            | `asked_by`와 `speaker_participant_id`는 해당 `meeting_id`의 참가자만 참조한다. 화자 확인 실패나 구간 마커를 지원하려면 해당 컬럼의 null 허용 여부를 확정한다.                                                                                  |
| `Transcript_Segment.seq` | 회의별 순번으로 `UNIQUE(meeting_id, seq)`를 둔다. 중복 이벤트 확인과 순번 할당, 전사 저장을 일관되게 처리한다.                                                                                                                        |
| `Meeting_Summary`        | MVP는 회의 한 건당 최신 대표 요약 하나를 기준으로 하고 `UNIQUE(meeting_id)`를 가정한다. 버전 이력이 필요하면 최신 요약 선택 기준을 별도로 확정한다.                                                                                                   |
| `Interaction_Evidence`   | `TRANSCRIPT`는 전사 ID, `SUMMARY`는 요약 ID, `EXTERNAL`은 URL을 사용한다. 문서 테이블이 추가되기 전 `DOCUMENT`는 검증 가능한 URL이 있는 경우만 사용한다. 유형별로 다른 테이블을 참조하는 `source_id`는 DB의 단일 일반 FK로 보장할 수 없으므로 서비스에서 존재·유형·열람 범위를 확인한다. |
| 구간 마커와 후속 질문             | 구간 전용 테이블이 현재 ERD에 없으므로 일시정지·음성누락을 `Transcript_Segment` 마커로 남기는 안을 사용한다. `Interaction`에는 후속 질문 참조 컬럼이 없어 요청·응답에서 `refInteractionId`를 제외했다.                                                         |
| 운영 작업 상태                 | 동의·수집은 Redis로 관리한다. 요약·수동 삭제 작업에 재시작 후 추적이 필요하면 영속 작업 저장소 또는 작업 테이블을 사용한다. 저장소를 정하지 않은 환경에서는 삭제 API의 작업 추적을 보장할 수 없다.                                                                              |

### 주요 오류

| HTTP | `code` 예시                                                                                                                                                                           | 의미                                                                      |
|------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------|
| 400  | `INVALID_REQUEST`                                                                                                                                                                   | 필드 값이나 채널 조합이 잘못됐다.                                                     |
| 401  | `UNAUTHENTICATED`                                                                                                                                                                   | MOA 인증이 없거나 만료됐다.                                                       |
| 403  | `FORBIDDEN`                                                                                                                                                                         | 프로젝트 또는 회의 동작 권한이 없다.                                                   |
| 404  | `MEETING_NOT_FOUND`, `INTERACTION_NOT_FOUND`                                                                                                                                        | 조회 대상이 없거나 호출자의 조회 범위에 없다.                                              |
| 409  | `MEETING_EXISTS`, `ATTENDANCE_NOT_VERIFIED`, `CONSENT_REQUIRED`, `AGENT_NOT_CONNECTED`, `MEDIA_NOT_READY`, `INTERACTION_IN_PROGRESS`, `MEETING_ALREADY_ENDED`, `SUMMARY_PROCESSING` | 중복 또는 현재 상태와 요청이 충돌한다.                                                  |
| 410  | `TRANSCRIPT_DELETED`                                                                                                                                                                | 전사 원문이 삭제됐다.                                                            |
| 503  | `AGENT_SERVICE_UNAVAILABLE`, `AI_JOB_UNAVAILABLE`                                                                                                                                   | SDK 명령 또는 Spring Boot 내부 작업을 접수할 수 없었다. 접수 후 나중에 실패하면 상태 조회와 이벤트에 반영한다. |

## 8. 대표 호출 흐름

1. **입장** · MOA `meetingId`를 확보한 활성 프로젝트 멤버는 A21.로 참가 기록을 확보한 뒤 W01.을 구독한다. Webex 회의 컨텍스트 기반 조회(A03.)와 실제 참석 보고(M02.)는 별도 연동 흐름이다.
2. **전사** · A05. 참가자 동의 → A06. 수집 시작 → 봇 STT → M02. 확정 전사 수신·저장 → W01. 실시간 표시. M03 → J01은 Spring에서 STT를 수행하는 설계다. 재접속 시
   A16.에서 누락 구간을 읽는다.
3. **질문** · A12. 버튼/채팅 호출 또는 J02. 호출어 감지 → Spring Boot 질문 잠금 → J03. Spring AI 답변 생성 및 근거 저장 → 음성은 J04. TTS와 SDK 재생, 채팅은
   개인 이벤트 전달 → A15. 답변과 근거 조회.
4. **종료** · A09. 또는 M02. Webex 종료 → MOA 종료 상태와 전사 삭제 예정일 저장 → J05. 요약 생성 → A17.에서 조회하고 W01.로 상태 변경을 전달한다.

# [ERD] v1

> **사용DB**
>
>
> PostgreSQL
> +pgvector (mvp 이후 고도화용)

# ERD

<details>
<summary>내보내기 시점의 ERD 이미지</summary>

![MOA ERD 스냅샷](moa-erd.png)

</details>

현재 컬럼 정의는 아래 테이블 명세를 기준으로 확인한다.

## 1. 프로젝트·사용자

비고 : 회의를 넘어 유지됨

### users

> Webex 계정 기준 사용자.
> 회의가 바뀌어도 같은 사람으로 식별
>

- id ( bigint, PK ) : 사용자 고유 ID
- webex_oidc_sub ( varchar ) : Webex OAuth 사용자 고유 식별값 (`sub`)
    - *그 발급자가 정한 **사용자 고유 번호**. 같은 사람이면 항상 같은 값*
- webex_oidc_issuer ( varchar ) : 인증 토큰 발급자 (`iss`)
    - *이 토큰을 **누가 발급했는지**. Webex 인증 서버 주소*
- (webex_oidc_issuer, webex_oidc_sub) ( UK ) : 같은 Webex 계정 중복 가입 방지
- webex_user_id ( varchar ) : Embedded App 안에서 받는 값. `getUser().id`이고, 개인정보 비공개 시에는 파생 ID
- email ( varchar ) : 이메일
- name ( varchar ) : 서비스에 표시하는 회원 이름. 최초 가입 시 Webex 이름 사용
- 기존 DB의 표시 이름 통합은 [PostgreSQL 마이그레이션](../migrations/merge-user-display-name.sql)을 적용한다.
- auth_provider ( varchar ) : 인증 제공자 `WEBEX`
- created_at ( timestamptz ) : 회원 생성 시각
- +) 탈퇴 기능 (MVP에서는 제외)
    
  -

### project

> 회의들을 묶는 프로젝트. 장기 기억의 단위이고, 종료되면 기억 삭제
>

- id ( bigint, PK ) : 프로젝트 ID. 장기 기억의 단위
- name ( varchar ) : 프로젝트 이름
- owner_user_id ( bigint, FK→[users.id](http://users.id) ) : 프로젝트 소유자(관리자)
- created_at ( timestamptz ) : 생성 시각
- ended_at ( timestamptz, NULL ) : 종료 시각. 장기 기억 삭제 기준

### project_member

> 프로젝트 멤버와 역할. 지난 회의 기억을 열람할 수 있는 사람을 정함
>

- id ( bigint, PK ) : 프로젝트 멤버 ID
- project_id ( bigint, FK→[project.id](http://project.id) ) : 소속 프로젝트 ID
- user_id ( bigint, FK→[users.id](http://users.id) ) : 회원 ID
- role ( varchar ) : `OWNER | MEMBER`. 멤버만 지난 회의 기억 열람 가능
- (project_id, user_id) ( UK ) : 같은 프로젝트에 중복 가입 방지

## 2. 회의

### meeting

> 회의 한 번 = meeting 하나. 회의별 데이터 격리, 상태 관리, 원문 삭제 시점 관리
>

- meeting_id ( uuid, PK ) : 회의 ID(`meeting_id`). 회의별 데이터 격리 기준. API로 노출되는 ID라 uuid(v7) 사용
- project_id ( bigint, FK→[project.id](http://project.id) ) : 소속 프로젝트
- webex_meeting_id ( varchar, UK ) : 프론트가 확보한 실제 Webex 회의 발생 건 ID. MOA 회의 연결과 중복 등록 방지에 사용
- webex_join_url ( text, NULL ) : 재참가에 사용할 Webex HTTPS 참가 주소. A01 에서 받지 못했으면 A04 가 Webex `webLink` 를 조회해 저장한다
- webex_scheduled_meeting_id ( varchar, NULL ) : Embedded SDK `meeting.id`(예약 회의 ID). A04 가 Webex 회의 조회에 쓴다. 없으면 webex_meeting_id 로 조회한다
- title ( varchar ) : 회의 제목
- meeting_status ( varchar ) : 회의의 상태
    - +) meeting_status type

        | Enum | 의미 |
        | --- | --- |
        | `IN_PROGRESS` | 회의 진행 중 |
        | `COMPLETED` | 회의 정상 종료 |

- agent_status ( varchar ) : AI 봇의 Webex 회의 연결 상태. API 명세 공통 상태값이며 봇이 M02 로 보고하는 값과 같다 (moa_backend#19)
    - +) agent_status type

        | 값 | 뜻 |
        | --- | --- |
        | `DISCONNECTED` | 회의에 없음 (기본값) |
        | `CONNECTING` | 입장 시도 중 (A04 직후) |
        | `LOBBY` | Webex 대기실에서 입장 허용 대기 |
        | `CONNECTED` | 회의 안에 있음 |
        | `RECONNECTING` | 끊겨서 다시 연결 중 |
        | `FAILED` | 이번 입장 실패. 다시 들어가려면 A04 를 다시 호출 |

- agent_connection_id ( varchar(64), NULL ) : 지금 봇 연결의 ID. A04 가 입장 명령마다 새로 만들고, 이 ID 가 아닌 봇 보고(M02)는 반영하지 않는다 (moa_backend#21)
- processing_epoch ( bigint, NULL ) : 현재 음성 수집 세대. 수집을 시작하거나 멈출 때 갱신하며, 봇 전사 보고의 세대를 검증한다.

- collection_status ( varchar, NULL ) : 음성 수집(전사) 상태. null 은 `STOPPED` 와 같다 (moa_backend#19)
    - +) collection_status type

        | 값 | 뜻 | 이 상태에서 하는 일 |
        | --- | --- | --- |
        | `STOPPED` | 수집 전 | 음성을 받지 않음. 회의가 끝나면 이 값으로 돌아감 |
        | `WAITING_CONSENT` | 동의 대기 | 미동의 참석자 입장·동의 거절·철회로 멈춤. 들어오는 음성은 버림 |
        | `COLLECTING` | 수집 중 | 발언을 전사해서 저장하고, 호출어나 버튼 호출을 기다림 |
        | `PAUSED` | 일시중지 | 관리자가 멈춤. 들어오는 음성은 버리고, 구간은 `transcript_segment`의 `PAUSED` 행으로 기록 |

    - 이전 설계의 `WRITING_PROGRESS`·`WRITING_PAUSED` 는 `COLLECTING`·`PAUSED` 로, `ENDED`·`SUMMARIZING` 은 `meeting_status` 와 요약 상태(A17)로 옮겼다.

- +) status diagram

    ```mermaid
    flowchart LR
        subgraph M["meeting_status (회의)"]
            direction LR
            MI["IN_PROGRESS<br/>진행 중"] -->|회의 종료| MC["COMPLETED<br/>정상 종료"]
        end

        subgraph A["agent_status (AI 봇 연결)"]
            direction LR
            AD["DISCONNECTED"] -->|A04 입장| AC["CONNECTING"]
            AC --> AL["LOBBY"]
            AL --> AO["CONNECTED"]
            AC --> AO
            AO --> AR["RECONNECTING"]
            AR --> AO
            AC -.-> AF["FAILED"]
            AO -.-> AF
        end

        subgraph C["collection_status (음성 수집)"]
            direction LR
            CS["STOPPED"] -->|START<br/>AI 연결 + 전원 동의| CC["COLLECTING"]
            CC -->|PAUSE| CP["PAUSED"]
            CP -->|RESUME| CC
            CC -->|거절·철회·미동의 참석자 입장| CW["WAITING_CONSENT"]
            CW -->|RESUME<br/>전원 동의| CC
        end

        MC -.->|종료 처리| CS
    ```

- started_at ( timestamptz ) : 시작 시각
- ended_at ( timestamptz, NULL ) : 종료 시각. 진행 중에는 null
- raw_transcript_delete_at ( timestamptz, NULL )
  : 원문(전사) 삭제 예정 시각. 종료 + 30일 (MVP 제외)

### meeting_invite

- `code_hash` (varchar(64), PK), `meeting_id` (uuid, FK → meeting.meeting_id), `expires_at` (timestamptz)
- 공유 코드 원문은 발급 응답에만 사용한다.

### project_join_request

- `id` (bigint, PK), `project_id` (FK → project.id), `user_id` (FK → users.id), `requested_at` (timestamptz)
- `status`는 `PENDING | APPROVED | REJECTED`. 승인 시 `project_member`를 같은 트랜잭션에서 생성하거나 복구한다.

### participant

> 이번 회의에 들어온 참석자.
> 화자 추정, 채팅 질문자 식별, 권한 판단에 사용
>

- id ( bigint, PK ) : 참석자 ID (meeting sdk에서 사용자가 가져옴)
- meeting_id ( uuid, FK→meeting.meeting_id ) : 참석한 회의 ID
- user_id ( bigint, FK→[users.id](http://users.id) ) : 참석한 사용자 ID
- `project_id`, FK
- role ( varchar ) : `HOST | ADMIN | ATTENDEE`. 회의 등록자는 `HOST`, 이후 참가자는 `ATTENDEE`로 생성된다. `HOST`는 다른 참가자의 역할을 `ADMIN` 또는 `ATTENDEE`로 변경할 수 있다.
- consent_status ( varchar, NULL ) : 음성 수집 동의 `PENDING | ACCEPTED | DECLINED | REVOKED`. null 은 `PENDING` 과 같다. 수집 대상(활성 프로젝트 멤버인 참가자) 전원이 `ACCEPTED` 여야 수집한다 (A05)
- consent_updated_at ( timestamptz, NULL ) : 마지막 동의 결정 시각
- joined_at ( timestamptz ) : 입장 시각

- (meeting_id, user_id) ( UK ) : 같은 회의 중복 참석 기록 방지

| 구분   | `participant`의 컬럼       | 참조 대상                                 |
|------|-------------------------|---------------------------------------|
| PK   | `id`                    | 참가자 자체 ID                             |
| FK 1 | `(project_id, user_id)` | `project_member(project_id, user_id)` |
| FK 2 | `meeting_id`            | `meeting(id)`                         |

- 개인정보 관련(MVP에서 제외)

  ## consent_record

  > 참석자의 동의·철회 이력. 미동의 상태에서 수집하지 않았다는 근거
  >
    - id ( bigint, PK ) : 동의 기록 ID
    - participant_id ( bigint, FK→[participant.id](http://participant.id) ) : 동의한 참석자
    - action ( varchar ) : `AGREED | WITHDRAWN`
    - scope ( varchar ) : `MEETING`(이번 회의 처리) 또는 `LONG_TERM`(이후 회의에서 재사용)
    - created_at ( timestamptz ) : 동의·철회 시각

## 3. 전사 (실시간 발언)

비고 : 30일 후 삭제는 MVP 제외

### transcript_segment

> 실시간 발언 로그. 챗봇 대화 이력처럼 순서대로 쌓아 LLM 입력과 답변 근거 인용에 사용
>

- id ( bigint, PK ) : 발언 ID
- event_id ( varchar(255), NULL ) : 봇의 M02 보고 ID. UNIQUE(meeting_id, event_id)
- utterance_id ( varchar(255), NULL ) : 봇의 발화 ID. UNIQUE(meeting_id, utterance_id). 기존 행은 두 ID 모두 NULL 허용
- meeting_id ( uuid, FK→meeting.meeting_id ) : 소속 회의
- seq ( int ) : meeting 안 발언 순서. 챗봇 대화 이력처럼 순서대로 쌓는 로그
- speaker_participant_id ( bigint, FK→[participant.id](http://participant.id), NULL ) : 화자. 식별하지 못하면 null
- speaker_display_name ( varchar(255), NULL ) : 발화 시점의 Webex 표시 이름. 봇이 이름을 제공하면 참가자 연결 여부와 관계없이 저장한다.
- speaker_status ( varchar, NULL ) :
  `MATCHED | ESTIMATED | UNKNOWN`
  오디오 스트림에 참가자 ID가 없어 추정이 필요. `PAUSED`·`AUDIO_GAP` 행은 null
- transcript_type ( varchar, NULL ) :  
  `VOICE_QUERY | BUTTON_QUERY | MEETING_SPEECH`
  `transcript_status`가 `PAUSED`·`AUDIO_GAP`인 행은 발언이 아니므로 null
    - +) transcript_type type

        | 값 | 뜻 | 언제 생기나 | 채워지는 컬럼 |
        | --- | --- | --- | --- |
        | `VOICE_QUERY` | AI에게 음성으로 질문 | **호출어** 트리거 이후 
          • STT가 문장을 확정할 때마다 | `text`, 화자, 시작·끝 시각 |
        | `BUTTON_QUERY` | AI에게 음성으로 질문 | **버튼** 트리거 이후 
          • STT가 문장을 확정할 때마다 |  |
        | `MEETING_SPEECH` | 일반 회의 발언 | STT가 문장을 확정할 때마다 |  |
        |  |  |  |  |

- transcript_status (varchar)  : 전사 상태

  `ACTIVE | PAUSED | AUDIO_GAP`

    - +) transcript_status type

        | 값 | 뜻 | 언제 생기나 | 채워지는 컬럼 |
        | --- | --- | --- | --- |
        | `ACTIVE`  | 기록 진행 구간 | 정상 연결 시 | `text`, 화자, 시작·끝 시각 |
        | `PAUSED` | 기록 중지 구간 | 호스트가 일시중지를 누를 때 생기고, 재개할 때 닫힘 | 시작·끝 시각만 (`text`, 화자는 비어 있음) |
        | `AUDIO_GAP` | 음성 누락 구간 | AI 참가자의 연결이 끊기거나 프레임 자체가 안들어올때 생기고, 다시 들어오면 닫힘 |  |
    - +) 침묵 (정상) vs AUDIO_GAP (오류)
        
        
        |  | 침묵 (정상) | AUDIO_GAP (오류) |
        | --- | --- | --- |
        | 연결 상태 | 연결돼 있음 | 끊겼거나 트랙이 멈춤 |
        | 들어오는 데이터 | 오디오 프레임이 계속 옴. 
        내용이 조용한 소리일 뿐 | 프레임 자체가 안 옴 |
        | 처리 | VAD가 "말 없음"으로 판단 
        → 저장할 것 없음 | 구간을 `AUDIO_GAP`으로 기록 |

- text ( text ) : STT 확정 문장. 답변할 때 LLM 입력과 근거 인용에 사용
- interaction_id ( bigint, FK→[interaction.id](http://interaction.id), NULL ) : 질문
  발언(`VOICE_QUERY`·`BUTTON_QUERY`·`CHAT_QUERY`)일 때 연결된 문답. 그 외 행은 null
- started_at ( timestamptz ) : 발언 시작 시각
- ended_at ( timestamptz ) : 발언 끝 시각
- (meeting_id, seq) ( UK ) : 순서 중복 방지, 최근 발언 조회용 인덱스

- transcript_chunk ( MVP 에서 제외 )

  ## transcript_chunk (2단계, 필요할 때 도입)

  > 발언을 30~60초 단위로 묶은 검색용 데이터. 회의가 길어져 전체 로그를 넣기 어려울 때 도입
  >
    - id ( bigint, PK ) : 묶음 ID
    - meeting_id ( uuid, FK→meeting.meeting_id ) : 소속 회의
    - start_seq ( int ) : 포함된 발언 범위 시작
    - end_seq ( int ) : 포함된 발언 범위 끝
    - started_at ( timestamptz ) : 묶음 시작 시각
    - ended_at ( timestamptz ) : 묶음 끝 시각
    - text ( text ) : `[시각 화자] 발언` 형태로 묶은 30~60초 분량. 한국어 키워드 인덱스(PGroonga) 대상
    - embedding ( vector ) : 의미 검색용 벡터(pgvector)
    - embedding_model ( varchar ) : 임베딩을 만든 모델. 회의가 길어져 전체 로그를 넣기 어려울 때 검색용으로 사용

## 4. 회의 맥락 (meeting 안의 작업 메모)

(MVP에서 제외)

### agenda

> 이번 회의의 안건. 안건별로 맥락을 분리하는 기준
>

- id ( bigint, PK ) : 안건 ID
- meeting_id ( uuid, FK→meeting.meeting_id ) : 소속 회의
- title ( varchar ) : 안건 제목
- status ( varchar ) : `OPEN | CLOSED`
- opened_at ( timestamptz ) : 안건 시작 시각. 안건별로 맥락을 분리하는 기준

### context_item

> 안건 안의 대안, 근거, 제약, 미해결 질문. 정정되면 덮어쓰지 않고 이력 보존
>

- id ( bigint, PK ) : 맥락 항목 ID
- agenda_id ( bigint, FK→[agenda.id](http://agenda.id) ) : 소속 안건
- item_type ( varchar ) : `ALTERNATIVE | RATIONALE | CONSTRAINT | OPEN_QUESTION | FACT | CLAIM`
- content ( text ) : 항목 내용
- is_current ( boolean ) : 최신 여부. 정정되면 false로 바꾸고 이력은 보존
- superseded_by ( bigint, FK→context_[item.id](http://item.id), NULL ) : 이 항목을 대체한 새 항목
- embedding ( vector ) : 맥락 검색용 벡터
- created_at ( timestamptz ) : 생성 시각

### context_evidence

> 맥락 항목과 원문 발언을 연결. 원문 위치 참조용
>

- id ( bigint, PK ) : 근거 연결 ID
- context_item_id ( bigint, FK→context_[item.id](http://item.id) ) : 근거가 필요한 맥락 항목
- transcript_segment_id ( bigint, FK→transcript_[segment.id](http://segment.id), NULL ) : 근거 발언. 원문 위치 참조용이고, 원문이 삭제되면
  null

## 5. 프로젝트 회의 요약 (장기)

- memory 관련

  ## memory_item

  > 회의 간 장기 기억. 회의가 끝날 때 결정, 제약, 사실, 할 일을 근거 발췌와 함께 정리해 저장
  >
    - id ( bigint, PK ) : 기억 ID
    - project_id ( bigint, FK→[project.id](http://project.id) ) : 소속 프로젝트. 장기 기억 검색 범위
    - source_meeting_id ( uuid, FK→meeting.meeting_id ) : 기억이 나온 회의
    - decision_id ( bigint, NULL ) : 결정에서 나온 기억이면 해당 결정 (※ decision 테이블은 현재 설계에서 제외됨)
    - kind ( varchar ) : `DECISION | CONSTRAINT | FACT | SUMMARY | ACTION_ITEM | OPEN_QUESTION`
    - content ( text ) : 정리된 기억 문장. 예: "실시간 알림은 WebSocket으로 구현 (합의)"
    - source_excerpt ( text ) : 근거 발췌
    - source_spoken_at ( timestamptz ) : 근거 발언 시각. "11월 25일 회의에서…"처럼 출처를 말할 때 사용
    - is_current ( boolean ) : 최신 여부. 번복되면 false
    - superseded_by ( bigint, FK→memory_[item.id](http://item.id), NULL ) : 이 기억을 대체한 새 기억
    - created_at ( timestamptz ) : 생성 시각. 회의 종료 후 정리 작업에서 생성

  ## memory_embedding

  > 장기 기억 검색용 벡터. 모델별로 저장해 모델 교체·비교 가능
  >
    - id ( bigint, PK ) : 임베딩 ID
    - memory_id ( bigint, FK→memory_[item.id](http://item.id) ) : 대상 기억
    - model ( varchar ) : 임베딩 모델. 모델별 partial index를 걸 수 있음
    - embedding ( vector ) : 기억 검색용 벡터. 차원을 고정하지 않아 모델 교체와 비교가 가능
    - (memory_id, model) ( UK ) : 기억 하나당 모델별로 하나만

### meeting_summary

> 회의 한 번의 요약. "지난 회의에서 뭐 했지?"에 사용
>

- id ( bigint, PK ) : 요약 ID
- meeting_id ( uuid, FK→meeting.meeting_id, UK )
  : 대상 회의. 회의당 하나
  - status ( varchar(30), NULL ) : `PENDING | READY | FAILED`. 기존 요약에서 상태가 null이면 READY로 읽는다.
  - summary ( text ) : 회의 요약. "지난 회의에서 뭐 했지?"에 사용
  - 안건별로 요약
  - +) summary 예시

        ```
        ## **회의 정리본 예시**
        
        **회의명: 회의 음성 AI 프로젝트 개발 회의**
        
        1. Overview
        
        **회의 개요**
        
        - 회의 목적: MVP 개발 방향 및 기술 스택 결정
        - 주요 주제: STT, 세션 관리, LLM 응답 구조
        
        2. Agenda Summary
        
        **안건별 논의 내용**
        
        **안건 1. STT 기술 선정**
        
        - Whisper를 활용하는 방안 제안
        - 실시간 음성 처리에서 지연 시간 고려 필요
        - 서버 자원 사용량에 대한 검토 필요
        
        3. Decisions
        
        **결정 사항**
        
        - MVP에서는 Whisper를 우선 적용한다.
        - 회의 세션 상태는 Redis로 관리한다.
        - 회의 전사 데이터는 PostgreSQL에 저장한다.
        
        4. Action Items
        
        **실행 항목**
        
        - STT 성능 테스트 진행 (담당자 A)
        - Redis 세션 구조 설계 (담당자 B)
        - Webex SDK 연동 테스트 (담당자 C)
        
        5. Open Issues
        
        **미해결 사항**
        
        - 실시간 STT에서 지연 시간을 어느 수준까지 허용할 것인가?
        - 화자 분리 기술은 MVP에 포함할 것인가?
        
        6. Evidence
        
        **근거 정보**
        
        - 안건 1 관련 대화: 00:12:30 ~ 00:18:20
        - Redis 관련 대화: 00:25:10 ~ 00:29:40
        - url
        - 이전회의의 정리본
        ```

- created_at ( timestamptz ) : 생성 시각
- 임베딩 관련
    - embedding ( vector ) :
      요약 문장을 **숫자 배열로 바꾼 값
      (pgvector에서 vector 타입 제공)**
    - embedding_model ( varchar )
      : 그 숫자 배열을 **어떤 모델로 만들었는지** 적어 두는 이름표

<aside>
💡

**검색 방법 테스트**
의미 기반 검색(벡터 유사도 기반), 키워드, 하이브리드

</aside>

## 6. 질문·답변

### interaction

> 음성 호출과 채팅 질문, AI 답변을 한 곳에 기록.
> channel로 음성/채팅 구분
>

- id ( bigint, PK ) : 문답 ID
- meeting_id ( uuid, FK→meeting.meeting_id ) : 질문이 나온 회의
- channel ( varchar, NN ) : 응답을 주는 방식
  `VOICE | CHAT`
- invocation_type ( varchar ) : AI를 부르는 방식
  `WAKEWORD | BUTTON | CHAT`
    - +) invocation type

        | 값 | 뜻 | 예 |
        | --- | --- | --- |
        | `WAKEWORD` | 회의 중 호출어로 부름 | "메이트야, 이거 금요일까지 가능해?" |
        | `BUTTON` | Embedded App의 호출 버튼을 누르고 음성으로 질문 | 호출어가 잘 안 먹힐 때 쓰는 보조 수단 |
        | `CHAT` | 개인 채팅창에 글로 질문 | "방금 답변 근거 알려줘" |

- asked_by ( bigint, FK→[participant.id](http://participant.id), NULL )
  : 질문자. `BUTTON`·`CHAT`은 누가 물었는지 알아서 필수, `WAKEWORD`만 누구인지 몰라 null
  - question_text ( text, NULL ) : 질문 내용. `COLLECTING` 중에는 null
  - answer_text ( text, NULL )
  : AI 답변. 답변 전·실패 시 null. 대화 로그에도 포함되어 "아까 네가 한 말"에 대응
  - status ( varchar ) :
  `COLLECTING | PROCESSING | COMPLETED | CANCELLED | FAILED`
  - +) status type


        |  | 뜻 | 언제 |
        | --- | --- | --- |
        | `COLLECTING` | 질문 음성 수집 중 | "메이트야" 직후 질문을 받고 있는 상태. 
        1.5초 침묵이면 질문 끝으로 판단하고, 최대 8초 기다림 |
        | `PROCESSING` | 답변 처리 중 | 맥락 검색 → LLM 답변 생성 → 음성으로 말하는 중 |
        | `COMPLETED` | 답변 완료 | 답변을 끝까지 전달함 |
        | `CANCELLED` | 사용자 취소 | 취소 버튼이나 답변을 중단함 |
        | `FAILED` | 실패 | STT, LLM, TTS 오류로 답변하지 못함 |
    - +) status diagram

        ```mermaid
        stateDiagram-v2
            direction LR
        
            [*] --> COLLECTING: 호출어 / 버튼 (음성)
            [*] --> PROCESSING: 채팅 질문 (수집 단계 없음)
        
            COLLECTING --> PROCESSING: 1.5초 침묵 (질문 끝)
            COLLECTING --> FAILED: 8초간 질문 없음 / STT 인식 실패
            COLLECTING --> CANCELLED: 취소 버튼
        
            PROCESSING --> COMPLETED: 답변 전달 완료
            PROCESSING --> CANCELLED: 취소 버튼 / "그만"
            PROCESSING --> FAILED: LLM·TTS 오류
        
            COMPLETED --> [*]
            CANCELLED --> [*]
            FAILED --> [*]
        ```

- question_started_at ( timestamptz ) : 질문 생성 시작 시각
- question_ended_at ( timestamptz ) : 질문 생성 종료 시각
- response_started_at ( timestamptz, NULL )
  : 첫 응답 시작 시각(음성은 첫 오디오, 채팅은 첫 토큰).
  **응답 지연 측정용**(목표 5초)
  - response_ended_at ( timestamptz, NULL ) : 최종 종료 시간
  - response_ended_at 기준


        | status | response_ended_at 기준 |
        | --- | --- |
        | `COMPLETED` (음성) | TTS 음성의 **마지막 조각까지 회의로 내보낸 시각** |
        | `COMPLETED` (채팅) | 답변 텍스트의 **마지막 부분을 질문자에게 보낸 시각** |
        | `CANCELLED` | 취소 요청을 받고 **실제로 음성 송출과 생성을 멈춘 시각** |
        | `FAILED` (질문 없음) | 8초 대기 제한이 끝난 시각, 또는 인식 실패를 판정한 시각 |
        | `FAILED` (오류) | STT·LLM·TTS 오류를 확인하고 처리를 포기한 시각 |
- fail_reason ( text, NULL ) :  EXCEPTION 메세지 저장. `FAILED`일 때만 값이 있음
  (e.g., STT/LLM/TTS 모델 오류, 시간초과)
- ref_interaction_id   ( MVP 에서 제외 )
    - ref_interaction_id ( bigint, FK→[interaction.id](http://interaction.id), NULL )
      : 후속 질문일 때 원래 질문. *예: "방금 답변 근거 알려줘"*

### interaction_evidence

> 답변이 어떤 근거(이번 회의 발언, 지난 회의 요약, 외부 검색, 문서)를 썼는지 기록
>

- id ( bigint, PK ) : 근거 연결 ID
- interaction_id ( bigint, FK→[interaction.id](http://interaction.id), NN ) : 근거에 해당하는 문답
- source_type ( varchar ) : `EXTERNAL | SUMMARY | DOCUMENT | TRANSCRIPT`
- source_id ( bigint, NULL ) :
  type에 대한 테이블 id |
  type == `EXTERNAL, DOCUMENT` 이면 null값
- source_url ( text, NULL ) : `EXTERNAL, DOCUMENT` 의 url (ex. [www.asdf.com](http://www.asdf.com)) |
  type == `SUMMARY, TRANSCRIPT` 이면 null값

---

**ERD 밖에서 지킬 규칙**

- 질문 잠금과 중복 호출 방지는 **Redis**에 둡니다.
- 최근 발언은 Redis에 따로 두지 않고 **DB에서 바로 조회**합니다.
- 음성 답변은 비공개 채팅(`channel = CHAT`) 기록을 근거로 쓰지 않습니다. 음성으로 답한 채팅 질문(`CHAT_QUERY`)은 전사에 남으므로 공용 맥락입니다.
- 채팅 기록은 `asked_by` 본인만 조회할 수 있습니다.

# 기타

### 지금 설계에서 Redis가 필요한가

MVP에서는 꼭 필요하지 않을 수 있습니다. 지금 Redis에 남은 역할은 세 가지예요.

| 역할              | 내용                                   | Redis 없이 하려면                                                          |
|-----------------|--------------------------------------|-----------------------------------------------------------------------|
| 질문 잠금           | 회의당 음성 질문 하나만 동시에 처리                 | 서버 메모리 변수, 또는 PostgreSQL 잠금(`advisory lock`, `interaction.status` 조회) |
| 중복 호출 방지        | "메이트야"가 짧은 시간에 두 번 감지돼도 한 번만 처리      | 서버 메모리에 마지막 호출 시각 저장                                                  |
| WebSocket 연결 관리 | 어느 참석자가 어느 연결인지 매핑(채팅 답변을 본인에게만 보내기) | 서버 메모리의 연결 목록                                                         |

**규모 추정** (회의 하루 100건 가정)

- PostgreSQL의 `int`(4바이트) 최댓값은 **2,147,483,647**(약 21억)

| 테이블                  | 회의당             | 하루       | 1년        | 행 크기              | 1년 용량   |
|----------------------|-----------------|----------|-----------|-------------------|---------|
| `interaction`        | 질문 10~30개       | 1천~3천 행  | 약 100만 행  | 1~3KB (질문·답변 텍스트) | 1~3GB   |
| `transcript_segment` | 1시간에 600~1,000개 | 6만~10만 행 | 2천만~3천만 행 | 0.3~0.5KB         | 10GB 안팎 |

**1. 파티셔닝**

`transcript_segment`처럼 행이 수천만 개를 넘어가면 월별 파티션을 고려해요.

```sql
CREATE TABLE transcript_segment
(
    ...
) PARTITION BY RANGE (started_at);-- 월별 파티션: 2026_12, 2027_01 ...
```

오래된 달은 `DROP`만 하면 돼서 대량 `DELETE`보다 훨씬 빨라요. `interaction`은 이 단계까지 갈 일이 거의 없어요.

**쿼리 습관**

- 목록은 항상 `LIMIT`과 페이지네이션(seq나 시각 기준 커서)으로 가져오기
- LLM 입력에 넣는 "최근 발언"은 `ORDER BY seq DESC LIMIT n`처럼 범위를 정해서 조회하기
- `answer_text` 같은 긴 텍스트는 목록 화면에서 빼고, 상세를 볼 때만 가져오기

### POSTGRE의 UUID

**자료형**

- `uuid` 타입은 16바이트로 저장돼요. 문자열로 저장하면 36바이트라 절반도 안 됩니다.
- 비교, 정렬, 인덱스가 바로 돼요.
- 형식이 틀린 값은 넣을 때 바로 에러가 나요.

**만드는 함수**

| 함수                     | 버전       | 사용 가능 시점                     |
|------------------------|----------|------------------------------|
| `gen_random_uuid()`    | v4 (무작위) | PostgreSQL 13부터 기본 내장        |
| `uuidv7()`             | v7 (시간순) | PostgreSQL 18부터 내장           |
| `uuid_generate_v4()` 등 | v1, v4 등 | `uuid-ossp` 확장 설치 필요 (옛날 방식) |

### LONG(BIGINT) VS UUID

원래는 FASTAPI + SPRING이라 여러 서버에서 호환가능한 UUID.
지금은 SPRING AI쓰기로 해서 BIGINT 사용.

| 기준            | 결과                                                                |
|---------------|-------------------------------------------------------------------|
| 여러 서버가 INSERT | Spring 하나 → Long으로 충분                                             |
| 저장 전에 ID 필요   | 같은 서버 안에서 처리 → 저장 후 ID를 써도 됨                                      |
| 성능·용량         | Long이 유리                                                          |
| API로 ID 노출    | **여전히 UUID가 유리**. Embedded App이 `meeting`, `interaction` ID를 주고받음 |

**1. 권한 체크에 구멍이 생겼을 때 피해를 줄여요 (심층 방어)**

API가 수십 개가 되면 하나쯤 체크를 빼먹는 실수가 생길 수 있어요.

- **Long이면:** `/meetings/1`부터 `/meetings/10000`까지 반복문 한 번으로 전부 긁어 갈 수 있어요.
- **UUID면:** 체크가 빠졌어도 ID를 알아낼 방법이 없어서 사실상 접근할 수 없어요.

### 복합키

**`project_member`: 복합키 적절**

| 이유                               | 설명                              |
|----------------------------------|---------------------------------|
| 아무도 참조하지 않음                      | 다른 테이블이 "멤버 한 명"을 FK로 가리키지 않아요. 
 복합키의 가장 큰 단점(참조하는 쪽도 두 컬럼)이 없어요. |
| 조합 자체가 의미                        | "이 프로젝트의 이 사용자"가 곧 이 행의 정체예요.   
 따로 붙인 `id`는 아무 의미가 없어요.          |
| 중복 방지가 저절로                       | PK라서 같은 사람이 두 번 가입하는 걸 막아요.     

지금은 `id`(PK)와 UK가 따로 있어서 인덱스가 두 개인데,
하나로 줄어요. |
| 조회 패턴과 맞음 | 권한 체크가 항상 `WHERE project_id = ? AND user_id = ?`라서 PK 인덱스를 그대로 써요. |

**`transcript_segment`: 복합키 비추천**

| 이유              | 설명                                                                                                          |
|-----------------|-------------------------------------------------------------------------------------------------------------|
| 다른 테이블이         
 참조함             | `interaction_evidence.source_id`가 발언 하나를 bigint 컬럼 하나로 가리켜요. 키가 `(meeting_id, seq)` 두 개가 되면 이 컬럼에 담을 수 없어요. |
| 나중에 참조할 테이블도 있음 | MVP 제외인 `context_evidence`, `transcript_chunk`도 발언을 가리켜요. 도입할 때 전부 두 컬럼 FK가 돼요.                             |
| 이점이 이미 있음       | 순서 보장, 중복 방지, "최근 발언 N개" 조회는 지금의 `(meeting_id, seq)` UK가 이미 해 주고 있어요.                                       |
| 아끼는 게 적음        | 복합키로 바꿔서 줄어드는 건 `id` 컬럼(bigint 8바이트)과 인덱스 하나예요. 참조 구조를 복잡하게 만들 만큼 크지 않아요.                                   |

### PARTICIPATE 가져오는법

**Meetings SDK에서 얻을 수 있는 것**

- 참가자의 이메일은 SDK가 직접 주지 않아요. 0.109.0 버전부터 개인정보 보호를 위해 참가자 이메일이 빠졌고, 대신 participant
  identity(`members.membersCollection.members[id].participant.identity`)로 /people API에서 상세 정보를 조회하라고
  안내해요. [cdn.jsdelivr.net](https://cdn.jsdelivr.net/npm/@webex/plugin-meetings@3.12.0/README.md)
- 이 **`participant.identity`가 매칭 키**예요. Webex 계정의 고유 ID(Common Identity ID, UUID 형식)로 알려져 있어요.
- 참고로 REST API의 personId는 이 UUID를 감싼 형태예요. personId를 base64로 디코딩하면 끝부분에 UUID가 나오고, 이게 Common Identity ID예요.

# 도메인

| 도메인   | 타입           | 붙일 컬럼                                                                      |
|-------|--------------|----------------------------------------------------------------------------|
| 시퀀스   | bigint       | 각 테이블 `id`, 그리고 그걸 가리키는 FK (`user_id`, `project_id` 등)                     |
| 회의ID  | uuid         | `meeting.meeting_id`와 이를 가리키는 FK들                                          |
| 외부식별자 | varchar(255) | `webex_oidc_sub`, `webex_oidc_issuer`, `webex_user_id`, `webex_meeting_id` |
| 이름    | varchar(100) | `name`, `title`                                                            |
| 이메일   | varchar(255) | `email`                                                                    |
| 코드    | varchar(30)  | `role`, `status`, `channel`, `invocation_type`, `transcript_type` 등 enum 값 |
| 일시    | timestamptz  | `*_at` 컬럼 전부                                                               |
| 순서    | int          | `seq`                                                                      |
| 내용    | text         | `text`, `summary`, `question_text`, `answer_text`, `fail_reason`           |
| 주소    | text         | `source_url`                                                               |
| 벡터    | vector       | `embedding`                                                                |

# 관계

- +) 참고

    | 표기 | 읽는 법 | 뜻 |
    | --- | --- | --- |
    | **1** | 정확히 하나 | 반드시 하나 있어야 함 |
    | **0..1** | 0개 또는 1개 | 없어도 되고, 있으면 최대 하나 |
    | **0..N** | 0개 이상 | 없어도 되고, 여러 개 가능 |
    | **1..N** | 1개 이상 | 최소 하나는 있어야 하고, 여러 개 가능 |
    
    |  | 식별 관계 | 비식별 관계 |
    | --- | --- | --- |
    | 부모 PK의 위치 | 자식의 **PK 일부**가 됨 | 자식의 **일반 컬럼**(FK)이 됨 |
    | 의미 | 부모 없이는 자식을 구분할 수 없음 | 자식은 자기 ID로 혼자 구분됨 |
    | ERD 선 | 실선 | 점선 |
    | 이 프로젝트 예시 | `project_member`: PK가 `(project_id, user_id)`라 프로젝트와 회원 없이는 행을 특정할 수 없음 | `meeting.project_id`: 회의는 `meeting_id`만으로 구분되고, 소속 프로젝트는 그냥 속성 |

| #  | 부모 (1)                               | 자식 (N)               | FK 컬럼 (자식 쪽)             | 도메인    | NULL          | 카디널리티 (부모 : 자식) | 식별 여부          | 비고                                |
|----|--------------------------------------|----------------------|--------------------------|--------|---------------|-----------------|----------------|-----------------------------------|
|    |                                      |                      |                          |        |               |                 |                | 프로젝트 소유자                          |
| 1  | users                                | project_member       | `user_id`                | 시퀀스    | NOT NULL (PK) | 1 : 0..N        | **식별**         | 복합 PK `(project_id, user_id)`의 일부 |
| 2  | project                              | project_member       | `project_id`             | 시퀀스    | NOT NULL (PK) | 1 : 1..N        | **식별**         | 복합 PK의 일부. 소유자도 멤버로 등록            |
| 4  | project                              | meeting              | `project_id`             | 시퀀스    | NOT NULL      | 1 : 0..N        | 비식별            | 회의는 프로젝트 하나에 속함                   |
| 5  | project_member                       | participant          | `project_id`, `user_id`  | 시퀀스 ×2 | NOT NULL      | 1 : 0..N        | 비식별            | **복합 FK.** 멤버만 참여자가 될 수 있음        |
| 6  | meeting                              | participant          | `meeting_id`             | 회의ID   | NOT NULL      | 1 : 1..N        | 비식별            | UK `(meeting_id, user_id)`        |
| 7  | meeting                              | transcript_segment   | `meeting_id`             | 회의ID   | NOT NULL      | 1 : 0..N        | 비식별            | UK `(meeting_id, seq)`            |
| 8  | participant                          | transcript_segment   | `speaker_participant_id` | 시퀀스    | **NULL**      | 0..1 : 0..N     | 비식별            | 화자 미상, 구간 기록이면 NULL               |
|    |                                      |                      |                          |        |               |                 |                |                                   |
| 10 | meeting                              | meeting_summary      | `meeting_id`             | 회의ID   | NOT NULL (UK) | 1 : 0..1        | 비식별            | 회의당 요약 최대 하나                      |
| 11 | meeting                              | interaction          | `meeting_id`             | 회의ID   | NOT NULL      | 1 : 0..N        | 비식별            |                                   |
| 12 | participant                          | interaction          | `asked_by`               | 시퀀스    | **NULL**      | 0..1 : 0..N     | 비식별            | 호출어 질문은 NULL                      |
| 13 | interaction                          | interaction_evidence | `interaction_id`         | 시퀀스    | NOT NULL      | 1 : 0..N        | 비식별            |                                   |
| 14 | meeting_summary / transcript_segment | interaction_evidence | `source_id`              | 시퀀스    | **NULL**      | -               | **FK 없음 (배타)** | `source_type`에 따라 대상이 바뀜. 선 대신 메모 |

### 1. 참여자 → 전사 (화자)

```
participant 0..1 ──── 0..N transcript_segment
```

**왼쪽 0..1 (발언 하나에서 본 화자 수)**

- **최대 1:** 발언 한 줄에는 화자가 한 명이에요. 앞에서 말한 대로 스트림별로 STT를 돌리니까요.
- **최소 0:** 화자가 없을 수 있어요.
    - 화자를 추정하지 못한 발언 (`speaker_status = UNKNOWN`)
    - `PAUSED`, `AUDIO_GAP` 행. 발언이 아니라 구간 기록이라 화자가 없어요.
    - 그래서 `speaker_participant_id`가 NULL 허용이에요.

**오른쪽 0..N (참여자 한 명에서 본 발언 수)**

- **0:** 회의 내내 한마디도 안 한 참여자도 있어요.
- **N:** 말을 많이 하면 발언이 여러 줄 쌓여요.

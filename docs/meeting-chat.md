# 회의 공용 채팅

서버 환경 변수 `GMS_KEY`에 팀 키를 설정한다. 기본 모델은 `gpt-6.1-sol`이고 `moa.chat.model`로 변경할 수 있다. GMS 모델이 Responses API의 `web_search`와 스트리밍을 지원해야 한다. PostgreSQL과 Redis가 필요하다.

모든 요청은 MOA Bearer JWT를 전달한다. 경로의 기본값은 `/api/v1/meetings/{meetingId}`이다.

1. `GET /events`에 헤더를 지원하는 fetch 스트림으로 연결한다. `READY`를 받으면 이벤트를 잠시 버퍼링하고 `GET /interactions?channel=CHAT&size=20`로 현재 문답을 불러온다. 목록은 최신순이고 다음 페이지에는 응답의 `nextCursor`를 사용한다.
2. `POST /interactions`에 `{"questionText":"공개된 Webex 로그인 문서에서 권장하는 방식은?","channel":"CHAT"}`를 보낸다. 접수 응답은 202, 회의에서 다른 답변을 생성 중이면 409다.
3. `INTERACTION_CREATED`로 질문을 표시하고, `AI_CHUNK`의 `delta`를 해당 `interactionId`의 답변에 붙인다. `offset`은 자바스크립트 문자열 길이 기준 시작 위치다. 중복 부분은 건너뛰고, 간격이 생기면 상세를 다시 조회한다. 종료 상태에 도달한 답변의 뒤늦은 조각은 무시한다.
4. `AI_DONE`, `INTERACTION_FAILED`, `INTERACTION_CANCELED`를 받으면 `GET /interactions/{interactionId}`로 최종 상태와 출처를 동기화한다. 웹 출처는 `evidence[].sourceUrl`이다. 연결이 끊기면 1단계부터 복구한다. Redis Pub/Sub은 이전 이벤트를 재생하지 않는다.
5. 질문자나 회의 호스트는 `POST /interactions/{interactionId}/cancel`로 답변을 중단할 수 있다. 이미 저장된 부분은 조회할 수 있다.

GMS에는 현재 질문과 같은 회의의 최근 문답 맥락을 보낸다. 전사가 연결되기 전에는 실제 회의 발언을 근거로 제시할 수 없다.

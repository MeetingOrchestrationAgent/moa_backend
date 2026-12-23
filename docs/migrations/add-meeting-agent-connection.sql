-- moa_backend#21: AI 입장(A04)과 봇 보고(M02)를 잇는 봇 연결 ID
-- ddl-auto 가 꺼진 환경에서 적용한다. 기존 행은 null 이며, 다음 A04 에서 채워진다.
BEGIN;

ALTER TABLE meeting ADD COLUMN IF NOT EXISTS agent_connection_id varchar(64);

COMMIT;

-- moa_backend#19: 음성 수집 상태와 참가자 동의 상태
-- ddl-auto 가 꺼진 환경에서 적용한다. 기존 행은 null 로 두며, 코드는 null 을 STOPPED·PENDING 으로 읽는다.
-- agent_status 는 이전 값 중 DISCONNECTED 만 저장되어 왔으므로 값 변환이 필요 없다.
BEGIN;

ALTER TABLE meeting ADD COLUMN IF NOT EXISTS collection_status varchar(30);

ALTER TABLE participant ADD COLUMN IF NOT EXISTS consent_status varchar(30);
ALTER TABLE participant ADD COLUMN IF NOT EXISTS consent_updated_at timestamptz;

COMMIT;

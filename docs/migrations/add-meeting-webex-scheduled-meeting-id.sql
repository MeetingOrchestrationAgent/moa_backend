-- A04 가 Webex 회의 조회(GET /v1/meetings/{id})에 쓸 예약 회의 ID. 기존 회의는 NULL 이고 webex_meeting_id 로 조회한다.
ALTER TABLE meeting ADD COLUMN IF NOT EXISTS webex_scheduled_meeting_id varchar(255);

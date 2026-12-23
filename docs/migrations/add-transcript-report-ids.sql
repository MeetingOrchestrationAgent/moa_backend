-- 기존 전사에는 봇의 보고 ID가 없으므로 NULL을 허용한다.
BEGIN;

ALTER TABLE transcript_segment
    ADD COLUMN IF NOT EXISTS event_id varchar(255),
    ADD COLUMN IF NOT EXISTS utterance_id varchar(255);

CREATE UNIQUE INDEX IF NOT EXISTS uk_transcript_meeting_event
    ON transcript_segment (meeting_id, event_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_transcript_meeting_utterance
    ON transcript_segment (meeting_id, utterance_id);

COMMIT;

ALTER TABLE meeting_summary
    ADD COLUMN IF NOT EXISTS status varchar(30);

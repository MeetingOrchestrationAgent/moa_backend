ALTER TABLE transcript_segment
    ADD COLUMN IF NOT EXISTS speaker_display_name varchar(255);

BEGIN;

ALTER TABLE participant DROP CONSTRAINT IF EXISTS participant_role_check;
ALTER TABLE participant ADD CONSTRAINT participant_role_check
    CHECK (role IN ('HOST', 'ADMIN', 'ATTENDEE'));

COMMIT;

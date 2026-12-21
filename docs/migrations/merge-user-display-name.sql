BEGIN;

LOCK TABLE users IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_attribute
        WHERE attrelid = 'users'::regclass
          AND attname = 'nickname'
          AND NOT attisdropped
    ) THEN
        -- 사용자가 설정한 표시 이름을 보존하고 빈 값은 기존 이름을 유지한다.
        UPDATE users
        SET name = nickname
        WHERE nickname ~ '[^[:space:]]'
          AND name IS DISTINCT FROM nickname;

        ALTER TABLE users DROP COLUMN nickname;
    END IF;
END;
$$;

COMMIT;

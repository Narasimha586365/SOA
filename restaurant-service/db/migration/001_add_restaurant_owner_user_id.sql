-- Apply only to a separate shared working copy after making a verified backup.
-- Never apply this migration to the original database.
-- Safe to rerun: adds only a nullable BIGINT column and only when it is absent.
ALTER TABLE restaurants ADD COLUMN IF NOT EXISTS owner_user_id BIGINT;

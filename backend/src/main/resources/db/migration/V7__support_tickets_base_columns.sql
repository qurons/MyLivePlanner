-- V7: Align support_tickets with BaseEntity (deleted_at, version)

ALTER TABLE support_tickets
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

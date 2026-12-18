-- V10: private calendar subscription feed (ICS). One active link per user; only its hash is stored.
CREATE TABLE calendar_feeds (
    user_id     UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

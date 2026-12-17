-- V6: Spring Modulith JPA Event Publication table

CREATE TABLE IF NOT EXISTS event_publication (
    id                      UUID PRIMARY KEY,
    listener_id             VARCHAR(512) NOT NULL,
    event_type              VARCHAR(512) NOT NULL,
    serialized_event        TEXT NOT NULL,
    publication_date        TIMESTAMPTZ NOT NULL,
    completion_date         TIMESTAMPTZ,
    status                  VARCHAR(64),
    completion_attempts     INTEGER NOT NULL DEFAULT 0,
    last_resubmission_date  TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_event_publication_serialized ON event_publication(listener_id, event_type);
CREATE INDEX IF NOT EXISTS idx_event_publication_completion ON event_publication(completion_date);

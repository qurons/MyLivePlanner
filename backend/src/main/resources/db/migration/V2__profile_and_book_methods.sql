-- V2: Profile, Life Areas, Life Wheel & Book Methods (Roles, Life Dashboard, Mission)

CREATE TABLE user_profiles (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    name                VARCHAR(120),
    birth_year          INTEGER,
    locale              VARCHAR(16) NOT NULL DEFAULT 'uz-Latn',
    timezone            VARCHAR(64) NOT NULL DEFAULT 'Asia/Tashkent',
    base_currency       VARCHAR(3) NOT NULL DEFAULT 'UZS',
    week_start          VARCHAR(16) NOT NULL DEFAULT 'MONDAY',
    coach_style         VARCHAR(24) NOT NULL DEFAULT 'GENTLE',
    ai_finance_consent  BOOLEAN NOT NULL DEFAULT FALSE,
    ai_consent_given_at TIMESTAMPTZ,
    onboarding_done     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ,
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE life_areas (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code            VARCHAR(32) NOT NULL,
    name            VARCHAR(80) NOT NULL,
    icon            VARCHAR(48) NOT NULL DEFAULT 'compass',
    color           VARCHAR(16) NOT NULL DEFAULT '#1F7A6B',
    sort_order      INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_life_areas_user_updated ON life_areas(user_id, updated_at);

CREATE TABLE life_wheel_scores (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    area_id         UUID NOT NULL REFERENCES life_areas(id) ON DELETE CASCADE,
    score           INTEGER NOT NULL CHECK (score BETWEEN 1 AND 10),
    assessed_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_life_wheel_user_updated ON life_wheel_scores(user_id, updated_at);

-- FR-BOOK-18: User life roles (3-7 roles: father, leader, student...)
CREATE TABLE user_roles (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(80) NOT NULL,
    icon            VARCHAR(48) NOT NULL DEFAULT 'user',
    sort_order      INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_user_roles_user_updated ON user_roles(user_id, updated_at);

-- FR-BOOK-01: Designing Your Life 4-gauge dashboard (Health, Work, Play, Love: 0-100)
CREATE TABLE life_dashboard_scores (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    health          INTEGER NOT NULL CHECK (health BETWEEN 0 AND 100),
    work            INTEGER NOT NULL CHECK (work BETWEEN 0 AND 100),
    play            INTEGER NOT NULL CHECK (play BETWEEN 0 AND 100),
    love            INTEGER NOT NULL CHECK (love BETWEEN 0 AND 100),
    assessed_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_life_dashboard_user_updated ON life_dashboard_scores(user_id, updated_at);

-- FR-BOOK-15: Personal Mission Statement ("80th birthday" exercise)
CREATE TABLE mission_statements (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text                TEXT NOT NULL,
    core_values         JSONB NOT NULL DEFAULT '[]'::jsonb,
    eulogy_answers_enc  TEXT,
    revision            INTEGER NOT NULL DEFAULT 1,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ,
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_mission_user_updated ON mission_statements(user_id, updated_at);

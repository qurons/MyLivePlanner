-- V5: AI, Sync, Billing, Notification, Admin & Analytics Modules

-- AI Module
CREATE TABLE ai_conversations (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title           VARCHAR(255),
    feature         VARCHAR(48) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE ai_messages (
    id              UUID PRIMARY KEY,
    conversation_id UUID NOT NULL REFERENCES ai_conversations(id) ON DELETE CASCADE,
    role            VARCHAR(16) NOT NULL, -- USER, ASSISTANT, SYSTEM, TOOL
    content         TEXT NOT NULL,
    tool_calls      JSONB,
    tokens_in       INTEGER NOT NULL DEFAULT 0,
    tokens_out      INTEGER NOT NULL DEFAULT 0,
    feedback        SMALLINT, -- +1 helpful, -1 unhelpful
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE ai_suggestions (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            VARCHAR(48) NOT NULL, -- GOAL_CASCADE, TASK_BATCH, TRANSACTION, HABIT, MISSION, ODYSSEY
    payload         JSONB NOT NULL,
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING', -- PENDING, ACCEPTED, REJECTED, EDITED
    resolved_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ai_suggestions_user_status ON ai_suggestions(user_id, status);

CREATE TABLE ai_usage (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    feature         VARCHAR(48) NOT NULL,
    provider        VARCHAR(32) NOT NULL,
    model           VARCHAR(64) NOT NULL,
    tokens_in       INTEGER NOT NULL DEFAULT 0,
    tokens_out      INTEGER NOT NULL DEFAULT 0,
    cost_usd        NUMERIC(12, 6) NOT NULL DEFAULT 0,
    latency_ms      INTEGER NOT NULL DEFAULT 0,
    outcome         VARCHAR(24) NOT NULL DEFAULT 'SUCCESS',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ai_usage_user_created ON ai_usage(user_id, created_at DESC);

CREATE TABLE ai_prompts (
    id              UUID PRIMARY KEY,
    prompt_key      VARCHAR(64) NOT NULL,
    locale          VARCHAR(16) NOT NULL DEFAULT 'uz-Latn',
    version         INTEGER NOT NULL,
    text            TEXT NOT NULL,
    model           VARCHAR(64) NOT NULL,
    traffic_pct     INTEGER NOT NULL DEFAULT 100,
    is_active       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (prompt_key, locale, version)
);

CREATE TABLE ai_embeddings (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source_type     VARCHAR(32) NOT NULL,
    source_id       UUID NOT NULL,
    embedding       vector(1024) NOT NULL,
    content_hash    VARCHAR(64) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ai_embeddings_hnsw ON ai_embeddings USING hnsw (embedding vector_cosine_ops);

-- Sync Module
CREATE TABLE sync_changes (
    server_seq      BIGSERIAL PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entity          VARCHAR(48) NOT NULL,
    entity_id       UUID NOT NULL,
    op              VARCHAR(16) NOT NULL, -- UPSERT, DELETE
    payload         JSONB NOT NULL,
    changed_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sync_changes_user_seq ON sync_changes(user_id, server_seq);

CREATE TABLE processed_changes (
    change_id       UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    processed_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE conflict_logs (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entity          VARCHAR(48) NOT NULL,
    entity_id       UUID NOT NULL,
    resolution      VARCHAR(48) NOT NULL,
    details         JSONB NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Billing Module
CREATE TABLE plans (
    id              UUID PRIMARY KEY,
    code            VARCHAR(32) NOT NULL UNIQUE,
    name            VARCHAR(80) NOT NULL,
    period          VARCHAR(16) NOT NULL, -- FREE, MONTHLY, YEARLY
    price           NUMERIC(19, 2) NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    features        JSONB NOT NULL DEFAULT '{}'::jsonb,
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO plans (id, code, name, period, price, currency, features) VALUES
('00000000-0000-7000-8000-000000001001', 'FREE', 'Bepul', 'FREE', 0, 'UZS', '{"maxGoals":3,"maxHabits":5,"maxAccounts":2,"aiChatPerDay":10}'),
('00000000-0000-7000-8000-000000001002', 'PREMIUM_MONTHLY', 'Premium Oylik', 'MONTHLY', 29000, 'UZS', '{"maxGoals":-1,"maxHabits":-1,"maxAccounts":-1,"aiChatPerDay":200}'),
('00000000-0000-7000-8000-000000001003', 'PREMIUM_YEARLY', 'Premium Yillik', 'YEARLY', 249000, 'UZS', '{"maxGoals":-1,"maxHabits":-1,"maxAccounts":-1,"aiChatPerDay":200}');

CREATE TABLE subscriptions (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plan_id             UUID NOT NULL REFERENCES plans(id),
    provider            VARCHAR(24) NOT NULL, -- GOOGLE_PLAY, CLICK, PAYME, UZUM, APP_STORE, PROMO
    external_sub_id     VARCHAR(255),
    status              VARCHAR(24) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, TRIAL, GRACE, EXPIRED, CANCELLED
    current_period_end  TIMESTAMPTZ NOT NULL,
    auto_renew          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_subscriptions_user ON subscriptions(user_id, status);

CREATE TABLE payments (
    id              UUID PRIMARY KEY,
    subscription_id UUID NOT NULL REFERENCES subscriptions(id) ON DELETE CASCADE,
    provider        VARCHAR(24) NOT NULL,
    external_id     VARCHAR(255) NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    status          VARCHAR(24) NOT NULL,
    raw_payload     JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE promo_codes (
    id              UUID PRIMARY KEY,
    code            VARCHAR(32) NOT NULL UNIQUE,
    plan_id         UUID NOT NULL REFERENCES plans(id),
    days            INTEGER NOT NULL,
    max_uses        INTEGER NOT NULL,
    used_count      INTEGER NOT NULL DEFAULT 0,
    expires_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Notification Module
CREATE TABLE notification_jobs (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            VARCHAR(48) NOT NULL,
    payload         JSONB NOT NULL DEFAULT '{}'::jsonb,
    send_at         TIMESTAMPTZ NOT NULL,
    status          VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE push_campaigns (
    id              UUID PRIMARY KEY,
    title           VARCHAR(160) NOT NULL,
    body            TEXT NOT NULL,
    segment         JSONB NOT NULL DEFAULT '{}'::jsonb,
    locale          VARCHAR(16) NOT NULL DEFAULT 'uz-Latn',
    scheduled_at    TIMESTAMPTZ,
    status          VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Admin Module
CREATE TABLE admin_roles (
    id              UUID PRIMARY KEY,
    code            VARCHAR(32) NOT NULL UNIQUE,
    name            VARCHAR(80) NOT NULL
);

CREATE TABLE permissions (
    id              UUID PRIMARY KEY,
    code            VARCHAR(64) NOT NULL UNIQUE,
    description     VARCHAR(255)
);

CREATE TABLE role_permissions (
    role_id         UUID NOT NULL REFERENCES admin_roles(id) ON DELETE CASCADE,
    permission_id   UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE admin_users (
    id              UUID PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,
    full_name       VARCHAR(120) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    totp_secret_enc TEXT,
    totp_enabled    BOOLEAN NOT NULL DEFAULT FALSE,
    role_id         UUID NOT NULL REFERENCES admin_roles(id),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY,
    admin_id        UUID REFERENCES admin_users(id) ON DELETE SET NULL,
    action          VARCHAR(64) NOT NULL,
    entity          VARCHAR(64) NOT NULL,
    entity_id       VARCHAR(64),
    reason          TEXT,
    before_state    JSONB,
    after_state     JSONB,
    ip_address      VARCHAR(64),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_created ON audit_logs(created_at DESC);

CREATE TABLE feature_flags (
    flag_key        VARCHAR(64) PRIMARY KEY,
    enabled         BOOLEAN NOT NULL DEFAULT FALSE,
    rollout_pct     INTEGER NOT NULL DEFAULT 0,
    description     VARCHAR(255),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE app_versions (
    id              UUID PRIMARY KEY,
    platform        VARCHAR(24) NOT NULL,
    min_version     VARCHAR(32) NOT NULL,
    latest_version  VARCHAR(32) NOT NULL,
    force_update    BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE goal_templates (
    id              UUID PRIMARY KEY,
    area_code       VARCHAR(32) NOT NULL,
    title_i18n      JSONB NOT NULL,
    description_i18n JSONB NOT NULL,
    milestones      JSONB NOT NULL DEFAULT '[]'::jsonb,
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE quotes (
    id              UUID PRIMARY KEY,
    text_i18n       JSONB NOT NULL,
    author          VARCHAR(120),
    active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE support_tickets (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    subject         VARCHAR(200) NOT NULL,
    message         TEXT NOT NULL,
    status          VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Analytics Module
CREATE TABLE analytics_events (
    id              UUID PRIMARY KEY,
    user_id         UUID,
    name            VARCHAR(64) NOT NULL,
    props           JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_analytics_events_name_time ON analytics_events(name, occurred_at DESC);

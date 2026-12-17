-- V4: Journal (AES-256-GCM) & Finance Module Tables

CREATE TABLE journal_entries (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    entry_date      DATE NOT NULL,
    mood            SMALLINT CHECK (mood BETWEEN 1 AND 5),
    content_enc     TEXT NOT NULL,
    gratitude_enc   TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_journal_user_date ON journal_entries(user_id, entry_date DESC);

CREATE TABLE accounts (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type            VARCHAR(24) NOT NULL, -- CASH, CARD, BANK, WALLET, SAVINGS
    name            VARCHAR(100) NOT NULL,
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    opening_balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    balance         NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    last4           VARCHAR(4),
    color           VARCHAR(16) NOT NULL DEFAULT '#12263A',
    archived        BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_accounts_user_updated ON accounts(user_id, updated_at);

CREATE TABLE categories (
    id              UUID PRIMARY KEY,
    user_id         UUID REFERENCES users(id) ON DELETE CASCADE, -- NULL = system category
    type            VARCHAR(16) NOT NULL, -- INCOME, EXPENSE
    parent_id       UUID REFERENCES categories(id) ON DELETE SET NULL,
    code            VARCHAR(48),
    name            VARCHAR(80) NOT NULL,
    icon            VARCHAR(48) NOT NULL DEFAULT 'tag',
    color           VARCHAR(16) NOT NULL DEFAULT '#5A6573',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_categories_user ON categories(user_id);

CREATE TABLE transactions (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id          UUID NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
    type                VARCHAR(16) NOT NULL, -- INCOME, EXPENSE, TRANSFER
    amount              NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    currency            VARCHAR(3) NOT NULL DEFAULT 'UZS',
    amount_base         NUMERIC(19, 2) NOT NULL,
    fx_rate             NUMERIC(19, 6) NOT NULL DEFAULT 1.000000,
    category_id         UUID REFERENCES categories(id) ON DELETE SET NULL,
    occurred_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    note                TEXT,
    tags                JSONB NOT NULL DEFAULT '[]'::jsonb,
    goal_id             UUID REFERENCES goals(id) ON DELETE SET NULL,
    transfer_account_id UUID REFERENCES accounts(id) ON DELETE SET NULL,
    receipt_file_id     UUID,
    source              VARCHAR(16) NOT NULL DEFAULT 'MANUAL', -- MANUAL, AI, IMPORT
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ,
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_transactions_user_occurred ON transactions(user_id, occurred_at DESC);
CREATE INDEX idx_transactions_user_updated ON transactions(user_id, updated_at);

CREATE TABLE recurring_transactions (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    template        JSONB NOT NULL,
    rrule           VARCHAR(255) NOT NULL,
    next_run_at     TIMESTAMPTZ NOT NULL,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE budgets (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_id     UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    period_month    VARCHAR(7) NOT NULL, -- YYYY-MM
    limit_amount    NUMERIC(19, 2) NOT NULL CHECK (limit_amount > 0),
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    alert_80_sent   BOOLEAN NOT NULL DEFAULT FALSE,
    alert_100_sent  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0,
    UNIQUE (user_id, category_id, period_month)
);

CREATE TABLE savings_goals (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    goal_id         UUID REFERENCES goals(id) ON DELETE SET NULL,
    account_id      UUID REFERENCES accounts(id) ON DELETE SET NULL,
    title           VARCHAR(160) NOT NULL,
    target_amount   NUMERIC(19, 2) NOT NULL CHECK (target_amount > 0),
    current_amount  NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    due_date        DATE NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE debts (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    counterparty    VARCHAR(160) NOT NULL,
    direction       VARCHAR(16) NOT NULL, -- LENT, BORROWED
    amount          NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    paid_amount     NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    currency        VARCHAR(3) NOT NULL DEFAULT 'UZS',
    due_date        DATE,
    status          VARCHAR(24) NOT NULL DEFAULT 'OPEN', -- OPEN, PARTIAL, SETTLED
    note            TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE exchange_rates (
    id              UUID PRIMARY KEY,
    rate_date       DATE NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    rate_to_uzs     NUMERIC(19, 6) NOT NULL,
    source          VARCHAR(32) NOT NULL DEFAULT 'CBU_UZ',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (rate_date, currency)
);

-- Seed system expense & income categories (TZ 5.7)
INSERT INTO categories (id, user_id, type, code, name, icon, color) VALUES
('00000000-0000-7000-8000-000000000101', NULL, 'EXPENSE', 'food', 'Oziq-ovqat', 'utensils', '#E8643C'),
('00000000-0000-7000-8000-000000000102', NULL, 'EXPENSE', 'transport', 'Transport', 'car', '#2F5BD3'),
('00000000-0000-7000-8000-000000000103', NULL, 'EXPENSE', 'housing', 'Uy-joy', 'home', '#12263A'),
('00000000-0000-7000-8000-000000000104', NULL, 'EXPENSE', 'utilities', 'Kommunal', 'zap', '#F2B33D'),
('00000000-0000-7000-8000-000000000105', NULL, 'EXPENSE', 'telecom', 'Aloqa', 'phone', '#1F7A6B'),
('00000000-0000-7000-8000-000000000106', NULL, 'EXPENSE', 'health', 'Salomatlik', 'heart-pulse', '#1F7A6B'),
('00000000-0000-7000-8000-000000000107', NULL, 'EXPENSE', 'education', 'Taʼlim', 'book-open', '#2F5BD3'),
('00000000-0000-7000-8000-000000000108', NULL, 'EXPENSE', 'clothing', 'Kiyim', 'shirt', '#C8436A'),
('00000000-0000-7000-8000-000000000109', NULL, 'EXPENSE', 'entertainment', 'Koʻngilochar', 'sparkles', '#E8643C'),
('00000000-0000-7000-8000-000000000110', NULL, 'EXPENSE', 'gifts_weddings', 'Sovgʻalar va toʻylar', 'gift', '#C8436A'),
('00000000-0000-7000-8000-000000000111', NULL, 'EXPENSE', 'family', 'Oila', 'users', '#C8436A'),
('00000000-0000-7000-8000-000000000112', NULL, 'EXPENSE', 'business', 'Biznes', 'briefcase', '#2F5BD3'),
('00000000-0000-7000-8000-000000000113', NULL, 'EXPENSE', 'other_expense', 'Boshqa', 'circle-ellipsis', '#5A6573'),
('00000000-0000-7000-8000-000000000201', NULL, 'INCOME', 'salary', 'Maosh', 'wallet', '#1F7A6B'),
('00000000-0000-7000-8000-000000000202', NULL, 'INCOME', 'freelance_biz', 'Biznes / Frilans', 'trending-up', '#1F7A6B'),
('00000000-0000-7000-8000-000000000203', NULL, 'INCOME', 'other_income', 'Boshqa daromad', 'plus-circle', '#1F7A6B');

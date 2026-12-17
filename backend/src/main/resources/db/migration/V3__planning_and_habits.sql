-- V3: Planning, Visions, Goals Cascade, Tasks, Habits & Book Method Extensions

CREATE TABLE visions (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    area_id         UUID REFERENCES life_areas(id) ON DELETE SET NULL,
    statement       TEXT NOT NULL,
    horizon_year    INTEGER NOT NULL,
    image_file_ids  JSONB NOT NULL DEFAULT '[]'::jsonb,
    workview_text   TEXT,
    lifeview_text   TEXT,
    coherence_notes TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_visions_user_updated ON visions(user_id, updated_at);

CREATE TABLE goals (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    parent_id       UUID REFERENCES goals(id) ON DELETE SET NULL,
    level           VARCHAR(24) NOT NULL, -- VISION, LONG_TERM, YEARLY, QUARTERLY, MONTHLY, WEEKLY
    area_id         UUID REFERENCES life_areas(id) ON DELETE SET NULL,
    role_id         UUID REFERENCES user_roles(id) ON DELETE SET NULL,
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    why             TEXT,
    metric_type     VARCHAR(24) NOT NULL DEFAULT 'PERCENT', -- NUMBER, PERCENT, BOOLEAN, AMOUNT
    start_value     NUMERIC(19, 4) NOT NULL DEFAULT 0,
    target_value    NUMERIC(19, 4) NOT NULL DEFAULT 100,
    current_value   NUMERIC(19, 4) NOT NULL DEFAULT 0,
    unit            VARCHAR(32),
    start_date      DATE,
    due_date        DATE,
    status          VARCHAR(24) NOT NULL DEFAULT 'ACTIVE', -- DRAFT, ACTIVE, PAUSED, COMPLETED, CANCELLED, ARCHIVED
    priority        INTEGER NOT NULL DEFAULT 2,
    weight          NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    progress        NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    source          VARCHAR(24) NOT NULL DEFAULT 'USER', -- USER, AI, TEMPLATE
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_goals_user_parent ON goals(user_id, parent_id);
CREATE INDEX idx_goals_user_updated ON goals(user_id, updated_at);

CREATE TABLE goal_checkins (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    goal_id         UUID NOT NULL REFERENCES goals(id) ON DELETE CASCADE,
    checkin_value   NUMERIC(19, 4) NOT NULL,
    note            TEXT,
    checked_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_goal_checkins_goal ON goal_checkins(goal_id, checked_at DESC);

CREATE TABLE milestones (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    goal_id         UUID NOT NULL REFERENCES goals(id) ON DELETE CASCADE,
    title           VARCHAR(255) NOT NULL,
    due_date        DATE,
    done_at         TIMESTAMPTZ,
    sort_order      INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_milestones_goal ON milestones(goal_id);

CREATE TABLE plan_periods (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    period_type     VARCHAR(16) NOT NULL, -- YEAR, QUARTER, MONTH, WEEK, DAY
    period_start    DATE NOT NULL,
    priorities      JSONB NOT NULL DEFAULT '[]'::jsonb,
    review          JSONB NOT NULL DEFAULT '{}'::jsonb,
    ai_summary      TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0,
    UNIQUE (user_id, period_type, period_start)
);

CREATE INDEX idx_plan_periods_user_updated ON plan_periods(user_id, updated_at);

CREATE TABLE tasks (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    goal_id         UUID REFERENCES goals(id) ON DELETE SET NULL,
    plan_period_id  UUID REFERENCES plan_periods(id) ON DELETE SET NULL,
    parent_task_id  UUID REFERENCES tasks(id) ON DELETE CASCADE,
    role_id         UUID REFERENCES user_roles(id) ON DELETE SET NULL,
    title           VARCHAR(255) NOT NULL,
    notes           TEXT,
    due_date        DATE,
    start_time      TIME,
    duration_min    INTEGER,
    priority        INTEGER NOT NULL DEFAULT 2,
    quadrant        VARCHAR(8) NOT NULL DEFAULT 'Q2', -- Q1, Q2, Q3, Q4
    status          VARCHAR(24) NOT NULL DEFAULT 'TODO', -- TODO, IN_PROGRESS, DONE, CANCELLED
    task_type       VARCHAR(24) NOT NULL DEFAULT 'TASK', -- TASK, EXPERIMENT
    is_big_rock     BOOLEAN NOT NULL DEFAULT FALSE,
    is_mit          BOOLEAN NOT NULL DEFAULT FALSE,
    energy_impact   SMALLINT, -- -1, 0, +1 (FR-BOOK-03)
    engagement      SMALLINT, -- 1..5 (FR-BOOK-03)
    rrule           VARCHAR(255),
    tags            JSONB NOT NULL DEFAULT '[]'::jsonb,
    completed_at    TIMESTAMPTZ,
    sort_order      INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_tasks_user_due ON tasks(user_id, due_date);
CREATE INDEX idx_tasks_user_updated ON tasks(user_id, updated_at);

CREATE TABLE task_reminders (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    task_id         UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    remind_at       TIMESTAMPTZ NOT NULL,
    channel         VARCHAR(24) NOT NULL DEFAULT 'LOCAL',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE habits (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    goal_id             UUID REFERENCES goals(id) ON DELETE SET NULL,
    role_id             UUID REFERENCES user_roles(id) ON DELETE SET NULL,
    title               VARCHAR(255) NOT NULL,
    kind                VARCHAR(16) NOT NULL DEFAULT 'BUILD', -- BUILD, BREAK
    identity_statement  VARCHAR(255),
    cue_time            TIME,
    cue_place           VARCHAR(128),
    stack_after_habit_id UUID REFERENCES habits(id) ON DELETE SET NULL,
    minimal_version     VARCHAR(255),
    bundle_with         VARCHAR(255),
    reward              VARCHAR(255),
    frequency_type      VARCHAR(24) NOT NULL DEFAULT 'DAILY', -- DAILY, WEEKLY_N, SPECIFIC_DAYS
    days_mask           INTEGER NOT NULL DEFAULT 127,
    times_per_week      INTEGER,
    target_count        INTEGER NOT NULL DEFAULT 1,
    unit                VARCHAR(32),
    reminder_time       TIME,
    streak_current      INTEGER NOT NULL DEFAULT 0,
    streak_best         INTEGER NOT NULL DEFAULT 0,
    clean_days          INTEGER NOT NULL DEFAULT 0,
    archived            BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ,
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_habits_user_updated ON habits(user_id, updated_at);

CREATE TABLE habit_logs (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    habit_id        UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    log_date        DATE NOT NULL,
    count           INTEGER NOT NULL DEFAULT 1,
    status          VARCHAR(16) NOT NULL DEFAULT 'DONE', -- DONE, SKIPPED, FROZEN
    note            TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0,
    UNIQUE (habit_id, log_date)
);

CREATE TABLE odyssey_plans (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    variant         SMALLINT NOT NULL CHECK (variant BETWEEN 1 AND 3),
    title           VARCHAR(255) NOT NULL,
    timeline        JSONB NOT NULL DEFAULT '[]'::jsonb,
    questions       JSONB NOT NULL DEFAULT '[]'::jsonb,
    resources       SMALLINT NOT NULL DEFAULT 50 CHECK (resources BETWEEN 0 AND 100),
    likeability     SMALLINT NOT NULL DEFAULT 50 CHECK (likeability BETWEEN 0 AND 100),
    confidence      SMALLINT NOT NULL DEFAULT 50 CHECK (confidence BETWEEN 0 AND 100),
    coherence       SMALLINT NOT NULL DEFAULT 50 CHECK (coherence BETWEEN 0 AND 100),
    is_chosen       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE experiments (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    odyssey_plan_id UUID REFERENCES odyssey_plans(id) ON DELETE SET NULL,
    question        TEXT NOT NULL,
    method          VARCHAR(24) NOT NULL DEFAULT 'CONVERSATION', -- CONVERSATION, EXPERIENCE
    who_where       VARCHAR(255),
    result          TEXT,
    insight         TEXT,
    status          VARCHAR(24) NOT NULL DEFAULT 'PLANNED',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE decisions (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title           VARCHAR(255) NOT NULL,
    options         JSONB NOT NULL DEFAULT '[]'::jsonb,
    criteria        JSONB NOT NULL DEFAULT '[]'::jsonb,
    chosen_option   VARCHAR(255),
    reason          TEXT,
    review_at       DATE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE habit_audit_items (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name                VARCHAR(255) NOT NULL,
    rating              VARCHAR(16) NOT NULL, -- PLUS, MINUS, NEUTRAL
    converted_habit_id  UUID REFERENCES habits(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMPTZ,
    version             BIGINT NOT NULL DEFAULT 0
);

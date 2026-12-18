-- Free launch (audit FREE-001/002/004).

-- Plan features are the editable source of plan limits; EntitlementService has the same values as defaults.
-- -1 means unlimited. Free launch: goals, habits and accounts are not capped; AI keeps cost-aware quotas.
UPDATE plans SET features = '{
  "maxGoals": -1, "maxHabits": -1, "maxAccounts": -1,
  "ai": {
    "CHAT":           {"limit": 20, "window": "DAY"},
    "NL_PARSE":       {"limit": 50, "window": "DAY"},
    "GOAL_DECOMPOSE": {"limit": 10, "window": "MONTH"},
    "WEEK_PLAN":      {"limit": 3,  "window": "WEEK"},
    "PERIOD_REVIEW":  {"limit": 4,  "window": "MONTH"}
  }
}'::jsonb WHERE code = 'FREE';

UPDATE plans SET features = '{
  "maxGoals": -1, "maxHabits": -1, "maxAccounts": -1,
  "ai": {
    "CHAT":           {"limit": 200, "window": "DAY"},
    "NL_PARSE":       {"limit": 300, "window": "DAY"},
    "GOAL_DECOMPOSE": {"limit": -1,  "window": "MONTH"},
    "WEEK_PLAN":      {"limit": -1,  "window": "WEEK"},
    "PERIOD_REVIEW":  {"limit": -1,  "window": "MONTH"}
  }
}'::jsonb WHERE code IN ('PREMIUM_MONTHLY', 'PREMIUM_YEARLY');

-- One row per user per active UTC day; nothing else about the visit is stored.
CREATE TABLE analytics_daily_active (
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    active_day  DATE NOT NULL,
    PRIMARY KEY (user_id, active_day)
);
CREATE INDEX idx_analytics_daily_active_day ON analytics_daily_active(active_day);

-- Events no longer carry entity ids.
UPDATE analytics_events SET props = props - 'taskId' WHERE props ? 'taskId';
CREATE INDEX IF NOT EXISTS idx_analytics_events_user_name ON analytics_events(user_id, name);

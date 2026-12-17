-- New profiles no longer default to Uzbekistan; the app sets the real zone and currency.
-- Existing rows keep their values.
ALTER TABLE user_profiles ALTER COLUMN timezone SET DEFAULT 'UTC';
ALTER TABLE user_profiles ALTER COLUMN base_currency SET DEFAULT 'USD';

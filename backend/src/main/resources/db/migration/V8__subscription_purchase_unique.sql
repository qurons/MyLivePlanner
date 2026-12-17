-- A store purchase token can back only one subscription row (and so only one account).
ALTER TABLE subscriptions
    ADD CONSTRAINT uq_subscriptions_provider_external UNIQUE (provider, external_sub_id);

CREATE TABLE subscription_filters (
    subscription_id BIGINT NOT NULL REFERENCES subscriptions (id) ON DELETE CASCADE,
    filter_value TEXT NOT NULL,
    PRIMARY KEY (subscription_id, filter_value)
);

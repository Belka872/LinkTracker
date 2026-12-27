CREATE TABLE outbox_messages (
    id UUID PRIMARY KEY,
    aggregate_id BIGINT NOT NULL,
    topic TEXT NOT NULL,
    message_key TEXT NOT NULL,
    payload JSONB NOT NULL,
    status TEXT NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    sent_at TIMESTAMPTZ,
    last_error TEXT,
    CONSTRAINT outbox_messages_status_check CHECK (status IN ('NEW', 'SENT'))
);

CREATE INDEX outbox_messages_ready_idx
    ON outbox_messages (status, next_attempt_at, created_at)
    WHERE status = 'NEW';

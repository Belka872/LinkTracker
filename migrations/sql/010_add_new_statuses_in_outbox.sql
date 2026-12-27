ALTER TABLE outbox_messages
    DROP CONSTRAINT outbox_messages_status_check;

ALTER TABLE outbox_messages
    ADD CONSTRAINT outbox_messages_status_check
        CHECK (status IN ('NEW', 'SENT', 'FAILED'));

CREATE TABLE subscriptions (
    id BIGSERIAL PRIMARY KEY,
    chat_id BIGINT NOT NULL REFERENCES chats (id) ON DELETE CASCADE,
    link_id BIGINT NOT NULL REFERENCES links (id) ON DELETE CASCADE,
    CONSTRAINT subscriptions_chat_link_unique UNIQUE (chat_id, link_id)
);

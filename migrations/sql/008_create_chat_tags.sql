CREATE TABLE chat_tags (
    chat_id BIGINT NOT NULL REFERENCES chats (id) ON DELETE CASCADE,
    tag_id BIGINT NOT NULL REFERENCES tags (id) ON DELETE CASCADE,
    PRIMARY KEY (chat_id, tag_id)
);

INSERT INTO chat_tags (chat_id, tag_id)
SELECT DISTINCT subscriptions.chat_id, subscription_tags.tag_id
FROM subscriptions
JOIN subscription_tags ON subscription_tags.subscription_id = subscriptions.id
ON CONFLICT DO NOTHING;

CREATE INDEX idx_chat_tags_chat_id ON chat_tags (chat_id);

CREATE INDEX idx_chat_tags_tag_id ON chat_tags (tag_id);

CREATE INDEX idx_chats_chat_id ON chats (chat_id);

CREATE INDEX idx_links_url ON links (url);

CREATE INDEX idx_subscriptions_link_id ON subscriptions (link_id);

CREATE INDEX idx_tags_name ON tags (name);

CREATE INDEX idx_subscription_tags_tag_id ON subscription_tags (tag_id);

CREATE INDEX idx_subscription_filters_subscription_id ON subscription_filters (subscription_id);

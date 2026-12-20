CREATE TABLE oauth_link_intents (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    provider VARCHAR(30) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_oauth_link_intent_token_hash UNIQUE (token_hash)
);

CREATE INDEX ix_oauth_link_intents_user_provider
    ON oauth_link_intents (user_id, provider);

ALTER TABLE oauth_accounts
    ADD COLUMN provider_email VARCHAR(254);

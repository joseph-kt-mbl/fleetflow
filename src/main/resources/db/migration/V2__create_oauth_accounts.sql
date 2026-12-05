CREATE TABLE oauth_accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    provider VARCHAR(30) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_oauth_provider_subject
        UNIQUE (provider, provider_subject),

    CONSTRAINT uq_oauth_user_provider
        UNIQUE (user_id, provider)
);

CREATE INDEX ix_oauth_accounts_user
    ON oauth_accounts (user_id);

-- password_hash is currently NOT NULL. We'll leave it unchanged for now

ALTER TABLE app_users
    ALTER COLUMN password_hash DROP NOT NULL;
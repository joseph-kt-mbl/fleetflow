-- Password reset: one-time tokens (only the SHA-256 hash is stored) and a marker used to
-- invalidate access tokens issued before the password was changed.

ALTER TABLE app_users ADD COLUMN password_changed_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE password_reset_tokens (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES app_users (id),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  used_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_reset_tokens_user ON password_reset_tokens (user_id, created_at);

-- UC-01 alternative flow: the workspace stays UNVERIFIED until the owner proves the mailbox.
-- Existing accounts are treated as verified so nobody is locked out by this upgrade.

ALTER TABLE app_users ADD COLUMN email_verified_at TIMESTAMP WITH TIME ZONE;
UPDATE app_users SET email_verified_at = created_at;

CREATE TABLE email_verification_tokens (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES app_users (id),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  used_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_verification_user ON email_verification_tokens (user_id, created_at);

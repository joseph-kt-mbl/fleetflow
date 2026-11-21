-- Server-side sessions and rotating refresh tokens (FR-IAM-01).
-- A session survives token rotation; revoking it kills its access tokens (claim "sid") and refresh tokens at once.

CREATE TABLE auth_sessions (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES app_users (id),
  tenant_id UUID REFERENCES tenants (id),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  revoked_at TIMESTAMP WITH TIME ZONE,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_sessions_user ON auth_sessions (user_id, revoked_at);

CREATE TABLE refresh_tokens (
  id UUID PRIMARY KEY,
  session_id UUID NOT NULL REFERENCES auth_sessions (id),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  used_at TIMESTAMP WITH TIME ZONE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_refresh_session ON refresh_tokens (session_id);

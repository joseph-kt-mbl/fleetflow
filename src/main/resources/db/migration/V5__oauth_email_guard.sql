-- Keep stored OAuth emails comparable/normalized.
UPDATE oauth_accounts
SET provider_email = lower(provider_email)
WHERE provider_email IS NOT NULL;

-- Legacy Google registrations stored the email only on app_users.
UPDATE oauth_accounts oa
SET provider_email = lower((SELECT u.email FROM app_users u WHERE u.id = oa.user_id))
WHERE oa.provider = 'GOOGLE'
  AND oa.provider_email IS NULL
  AND EXISTS (SELECT 1 FROM app_users u WHERE u.id = oa.user_id);

-- One verified email cannot be attached to two OAuth accounts. Cross-table primary-email
-- collisions are rejected in the application guard (and cleaned up in existing data).
CREATE UNIQUE INDEX uq_oauth_accounts_provider_email
    ON oauth_accounts (provider_email);

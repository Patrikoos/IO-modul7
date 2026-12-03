-- Keep the IO table and all foreign keys pointing to it. Only add the fields owned by Module 1.
ALTER TABLE users ADD COLUMN login varchar(64) COLLATE "C";

UPDATE users
SET login = 'user-' || id::text;

-- IO's development organizer and other existing writers can still insert a row without a login.
ALTER TABLE users
    ALTER COLUMN login SET DEFAULT ('user-' || gen_random_uuid()::text),
    ALTER COLUMN login SET NOT NULL,
    ADD CONSTRAINT uq_users_login UNIQUE (login),
    ADD CONSTRAINT ck_users_login CHECK (login ~ '^[a-z0-9._-]{3,64}$');

-- Preserve original addresses while enforcing the canonical identity used by Module 1.
-- Existing addresses that collide after normalization make this migration roll back.
CREATE UNIQUE INDEX uq_users_email_normalized ON users (lower(btrim(email) COLLATE "C"));

CREATE TABLE user_sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    is_active boolean NOT NULL,
    CONSTRAINT ck_user_sessions_lifetime CHECK (expires_at > created_at)
);

CREATE INDEX ix_user_sessions_user_id ON user_sessions (user_id);

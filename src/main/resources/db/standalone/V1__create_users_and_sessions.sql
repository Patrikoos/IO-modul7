CREATE TABLE users (
    id uuid PRIMARY KEY,
    login varchar(64) COLLATE "C" NOT NULL,
    password_hash varchar(255) NOT NULL,
    first_name varchar(100) NOT NULL,
    last_name varchar(100) NOT NULL,
    email varchar(254) COLLATE "C" NOT NULL,
    role varchar(16) NOT NULL,
    CONSTRAINT uq_users_login UNIQUE (login),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_login CHECK (login ~ '^[a-z0-9._-]{3,64}$'),
    CONSTRAINT ck_users_email CHECK (email = lower(btrim(email))),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'ORGANIZER', 'PARTICIPANT'))
);

CREATE TABLE user_sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    is_active boolean NOT NULL,
    CONSTRAINT ck_user_sessions_lifetime CHECK (expires_at > created_at)
);

CREATE INDEX ix_user_sessions_user_id ON user_sessions (user_id);

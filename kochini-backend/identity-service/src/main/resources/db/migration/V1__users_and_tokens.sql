CREATE TABLE users (
    id            uuid PRIMARY KEY,
    email         varchar(254) NOT NULL UNIQUE,
    password_hash varchar(255) NOT NULL,
    name          varchar(80)  NOT NULL,
    role          varchar(16)  NOT NULL CHECK (role IN ('USER', 'COACH', 'ADMIN')),
    plan          varchar(16)  NOT NULL CHECK (plan IN ('FREE', 'PREMIUM')),
    status        varchar(16)  NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    onboarded     boolean      NOT NULL DEFAULT false,
    goal          varchar(16),
    level         varchar(16),
    timezone      varchar(64),
    created_at    timestamptz  NOT NULL
);

CREATE TABLE refresh_tokens (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash varchar(64)    NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL
);
CREATE INDEX refresh_tokens_user_idx ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_expiry_idx ON refresh_tokens (expires_at);

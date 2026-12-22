-- Unlike the access tokens (JWT), the refresh tokens are stored, so they can be revoked.
CREATE TABLE refresh_tokens (
    id          BIGSERIAL   PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- SHA-256 of the token, in hex: whoever reads this table cannot use the tokens.
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    -- Shared by all the tokens of the same login: on reuse, the whole family is revoked.
    family_id   UUID        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    -- Set at logout or when a reuse is detected.
    revoked_at  TIMESTAMPTZ
);

CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);

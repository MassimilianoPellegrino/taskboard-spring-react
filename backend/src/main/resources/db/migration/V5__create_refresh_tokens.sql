-- The refresh tokens: long-lived, used only to get a new access token.
-- Unlike the access tokens (JWT), they are stored here, so they can be revoked.
CREATE TABLE refresh_tokens (
    id          BIGSERIAL   PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- SHA-256 of the token, in hex: whoever reads this table cannot use the tokens.
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    -- All the tokens born from the same login share the family: on reuse, the whole family is revoked.
    family_id   UUID        NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    -- Set when the token is exchanged for a new one: a token can be used only once.
    used_at     TIMESTAMPTZ,
    -- Set at logout or when a reuse is detected.
    revoked_at  TIMESTAMPTZ
);

CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);

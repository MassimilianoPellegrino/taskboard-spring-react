-- The people who can log in. "users", not "user": USER is a reserved word in PostgreSQL.
CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    -- Never the password: only its BCrypt hash (60 characters, room left for another algorithm).
    password_hash VARCHAR(100) NOT NULL,
    -- USER or ADMIN, the names of the Role enum (stored as text, never as a number).
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER'
);

-- "users", because USER is a reserved word in PostgreSQL.
CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    -- BCrypt hashes have 60 characters: there is room for another algorithm.
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER'
);

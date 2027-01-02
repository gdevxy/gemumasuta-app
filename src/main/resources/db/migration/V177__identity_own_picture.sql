CREATE TABLE identity.own_picture (
    account_id UUID    PRIMARY KEY REFERENCES identity.account (id) ON DELETE CASCADE,
    id         UUID    NOT NULL UNIQUE,
    content    BYTEA   NOT NULL,
    -- Goes before the picture of a way to sign in.
    shown      BOOLEAN NOT NULL
);

-- The accounts table of the account service: one row per Keycloak subject who signed in at least once (D4).
-- Passwords and sessions belong to Keycloak, never to ShareWise.
CREATE TABLE accounts (
    id            UUID         PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    username      VARCHAR(30)  NOT NULL,
    display_name  VARCHAR(100) NOT NULL,
    status        VARCHAR(30)  NOT NULL,
    registered_at TIMESTAMPTZ  NOT NULL
);

-- Unique, because lookup by email or username finds at most one account; both are stored lower case.
CREATE UNIQUE INDEX accounts_email_unique ON accounts (email);
CREATE UNIQUE INDEX accounts_username_unique ON accounts (username);

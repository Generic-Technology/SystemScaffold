CREATE TABLE demo (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL CHECK (length(trim(name)) > 0),
    description VARCHAR(500) NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL
);

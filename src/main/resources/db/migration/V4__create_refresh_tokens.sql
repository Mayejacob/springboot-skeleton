CREATE TABLE refresh_tokens(id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users, family uuid NOT NULL, digest varchar(64) UNIQUE NOT NULL, expires_at timestamptz NOT NULL, used boolean DEFAULT false NOT NULL);
CREATE INDEX refresh_owner ON refresh_tokens(user_id);
CREATE INDEX refresh_family ON refresh_tokens(family);
CREATE INDEX refresh_expiry ON refresh_tokens(expires_at);

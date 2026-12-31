CREATE TABLE verification_tokens(id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users, purpose varchar(12) NOT NULL CHECK(purpose IN ('VERIFY','RESET')), digest varchar(64) UNIQUE NOT NULL, expires_at timestamptz NOT NULL, UNIQUE(user_id,purpose));
CREATE INDEX verification_expiry ON verification_tokens(expires_at);

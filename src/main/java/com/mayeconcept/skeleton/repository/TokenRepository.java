package com.mayeconcept.skeleton.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TokenRepository {
    private final JdbcClient db;

    public TokenRepository(JdbcClient db) {
        this.db = db;
    }

    public record Session(UUID family, boolean used, Instant expiresAt) {}

    public Optional<UUID> owner(String digest, boolean refresh) {
        return db.sql(
                        refresh
                                ? "select user_id from refresh_tokens where digest=?"
                                : "select user_id from verification_tokens where digest=?")
                .param(digest)
                .query(UUID.class)
                .optional();
    }

    public Session session(String digest) {
        return db.sql("select family,used,expires_at from refresh_tokens where digest=? for update")
                .param(digest)
                .query(Session.class)
                .optional()
                .orElse(null);
    }

    public void issue(UUID user, UUID family, String digest, Instant expiry) {
        db.sql(
                        "insert into refresh_tokens(id,user_id,family,digest,expires_at) values(gen_random_uuid(),?,?,?,?)")
                .params(user, family, digest, Timestamp.from(expiry))
                .update();
    }

    public void markUsed(String digest) {
        db.sql("update refresh_tokens set used=true where digest=?").param(digest).update();
    }

    public void revoke(UUID family) {
        db.sql("delete from refresh_tokens where family=?").param(family).update();
    }

    public void revokeAll(UUID user) {
        db.sql("delete from refresh_tokens where user_id=?").param(user).update();
        db.sql("delete from verification_tokens where user_id=? and purpose='RESET'")
                .param(user)
                .update();
    }

    public void challenge(UUID user, String purpose, String digest, Instant expiry) {
        db.sql(
                        "insert into verification_tokens values(gen_random_uuid(),?,?,?,?) on conflict(user_id,purpose) do update set digest=excluded.digest,expires_at=excluded.expires_at")
                .params(user, purpose, digest, Timestamp.from(expiry))
                .update();
    }

    public boolean consume(String digest, String purpose) {
        return db.sql(
                                "delete from verification_tokens where digest=? and purpose=? and expires_at>now()")
                        .params(digest, purpose)
                        .update()
                == 1;
    }
}

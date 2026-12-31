package com.mayeconcept.skeleton.job;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TokenCleanupJob {
    private final JdbcTemplate db;

    public TokenCleanupJob(JdbcTemplate db) {
        this.db = db;
    }

    @Scheduled(cron = "${CLEANUP_CRON:0 15 * * * *}", zone = "UTC")
    @Transactional
    public void clean() {
        if (!Boolean.TRUE.equals(
                db.queryForObject("select pg_try_advisory_xact_lock(8312643)", Boolean.class)))
            return;
        db.update("delete from refresh_tokens where expires_at<=now()");
        db.update("delete from verification_tokens where expires_at<=now()");
        db.update("delete from audit_events where created_at<now()-interval '90 days'");
    }
}

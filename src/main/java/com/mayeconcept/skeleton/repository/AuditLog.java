package com.mayeconcept.skeleton.repository;

import java.util.*;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AuditLog {
    private final JdbcTemplate db;

    public AuditLog(JdbcTemplate db) {
        this.db = db;
    }

    public void record(UUID actor, String action, UUID target) {
        db.update(
                "insert into audit_events(id,actor,action,target,request_id) values(gen_random_uuid(),?,?,?,?)",
                actor,
                action,
                target,
                MDC.get("requestId"));
    }
}

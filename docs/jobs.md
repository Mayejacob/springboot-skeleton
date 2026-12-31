# Email and maintenance

Use the injected MailService when mail is enabled. Each view extends templates/emails/base.html through a Thymeleaf layout fragment. Register new views in MailTemplate. Supply a plain-text fallback for HTML messages.

```java
mailService.send(recipient, "Verify your email", "Confirm at " + trustedUrl,
    MailTemplate.VERIFY, Map.of("name", firstName,
        "actionUrl", trustedUrl, "expiresIn", "24 hours"));
```

Welcome and password change require name. Verify and reset also require actionUrl and expiresIn. For plain text use mailService.send(recipient, subject, text). Both overloads accept optional MailService.Attachment values.

AuthService publishes EmailEvent inside the transaction. After commit the bounded executor handles delivery with up to three attempts. Inspect logs for failed template names. Reset and verification links remain in memory only. If delivery fails or the process stops before sending, request a new link.

Set JOBS_ENABLED=true to enqueue welcome and password-change notifications through JobRunr. Enable JOB_WORKER_ENABLED=true on at least one instance sharing PostgreSQL and the same SMTP configuration. Use make worker locally or docker compose --profile worker up -d --build. Keep the dashboard disabled. Check jobrunr_jobs for FAILED states. Restrict access to job data, which contains recipient names and email addresses. A stable event UUID deduplicates repeated enqueue attempts while JobRunr retains the job. Enqueue occurs after commit. SMTP delivery can duplicate after ambiguous failures and is not guaranteed exactly once.

Cleanup runs hourly at minute 15 UTC. A PostgreSQL advisory transaction lock prevents overlapping cleanup operations. Expired session and challenge removal is idempotent. Set CLEANUP_CRON=- to disable scheduling on selected processes.

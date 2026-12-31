package com.mayeconcept.skeleton.config;

import org.springframework.stereotype.Component;

@Component
class FeatureValidation {
    FeatureValidation(org.springframework.core.env.Environment env, AuthSettings auth) {
        boolean jobs = env.getProperty("app.jobs", Boolean.class, false);
        if (env.getProperty("JOB_WORKER_ENABLED", Boolean.class, false) && !jobs)
            throw new IllegalStateException("Worker requires JOBS_ENABLED=true");
        if (!java.util.Set.of("none", "caffeine", "redis")
                .contains(env.getProperty("app.cache", "")))
            throw new IllegalStateException("Invalid CACHE_TYPE");
        if (env.matchesProfiles("prod", "staging")
                && env.getProperty("app.mail.enabled", Boolean.class, false)) {
            var frontend = java.net.URI.create(auth.frontend());
            if (!"https".equals(frontend.getScheme()) || frontend.getHost() == null)
                throw new IllegalStateException("Set FRONTEND_URL to your HTTPS frontend");
            if (!org.springframework.util.StringUtils.hasText(env.getProperty("MAIL_HOST")))
                throw new IllegalStateException("Set MAIL_HOST");
        }
    }
}

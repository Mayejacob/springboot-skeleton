package com.mayeconcept.skeleton.config;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;

// Prevent the starters from connecting or migrating tables when their features are off.
public final class IntegrationFilter implements AutoConfigurationImportFilter, EnvironmentAware {
    private boolean jobs;
    private boolean redis;

    @Override
    public void setEnvironment(Environment environment) {
        jobs = environment.getProperty("app.jobs", Boolean.class, false);
        redis = "redis".equalsIgnoreCase(environment.getProperty("app.cache"));
        // The distributed limiter manages its own Lettuce client.
    }

    @Override
    public boolean[] match(String[] classes, AutoConfigurationMetadata metadata) {
        boolean[] matches = new boolean[classes.length];
        for (int i = 0; i < classes.length; i++) {
            String name = classes[i];
            matches[i] =
                    name == null
                            || ((jobs || !name.startsWith("org.jobrunr.spring.autoconfigure."))
                                    && (redis
                                            || !name.startsWith(
                                                    "org.springframework.boot.data.redis.autoconfigure.")));
        }
        return matches;
    }
}

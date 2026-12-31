package com.mayeconcept.skeleton.infrastructure.ratelimit;

import com.github.benmanes.caffeine.cache.*;
import io.github.bucket4j.Bucket;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.rate.backend", havingValue = "local")
public class LocalBuckets implements Buckets {
    private final Cache<String, Bucket> cache =
            Caffeine.newBuilder()
                    .maximumSize(50000)
                    .expireAfterAccess(Duration.ofMinutes(16))
                    .build();

    public Bucket get(String key, int capacity, Duration period) {
        return cache.get(
                key,
                k ->
                        Bucket.builder()
                                .addLimit(b -> b.capacity(capacity).refillGreedy(capacity, period))
                                .build());
    }
}

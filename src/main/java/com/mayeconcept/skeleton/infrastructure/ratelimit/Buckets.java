package com.mayeconcept.skeleton.infrastructure.ratelimit;

import io.github.bucket4j.Bucket;
import java.time.Duration;

public interface Buckets {
    Bucket get(String key, int capacity, Duration period);
}

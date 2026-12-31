package com.mayeconcept.skeleton.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.*;

@Configuration
@EnableCaching
public class CacheConfig {
    @Bean
    @ConditionalOnProperty(name = "app.cache", havingValue = "caffeine")
    CacheManager localCache(@Value("${app.roles-ttl}") long ttl) {
        var manager = new CaffeineCacheManager("roles");
        manager.setCaffeine(
                Caffeine.newBuilder()
                        .recordStats()
                        .maximumSize(1000)
                        .expireAfterWrite(Duration.ofSeconds(ttl)));
        return new org.springframework.cache.transaction.TransactionAwareCacheManagerProxy(manager);
    }

    @Bean
    @ConditionalOnProperty(name = "app.cache", havingValue = "none")
    CacheManager none() {
        return new NoOpCacheManager();
    }
}

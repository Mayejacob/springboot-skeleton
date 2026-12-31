package com.mayeconcept.skeleton.config;

import com.mayeconcept.skeleton.dto.Contracts.RoleResponse;
import com.mayeconcept.skeleton.infrastructure.ratelimit.Buckets;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.*;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class RedisConfig {
    @Bean
    @ConditionalOnProperty(name = "app.cache", havingValue = "redis")
    CacheManager remote(
            RedisConnectionFactory connection,
            ObjectMapper mapper,
            @Value("${app.roles-ttl}") long ttl) {
        RedisSerializer<List<RoleResponse>> serializer =
                new RedisSerializer<>() {
                    public byte[] serialize(List<RoleResponse> roles) {
                        return mapper.writeValueAsBytes(roles);
                    }

                    public List<RoleResponse> deserialize(byte[] bytes) {
                        return bytes == null
                                ? null
                                : mapper.readValue(
                                        bytes,
                                        new tools.jackson.core.type.TypeReference<
                                                List<RoleResponse>>() {});
                    }
                };
        return RedisCacheManager.builder(connection)
                .cacheDefaults(
                        RedisCacheConfiguration.defaultCacheConfig()
                                .serializeValuesWith(
                                        RedisSerializationContext.SerializationPair.fromSerializer(
                                                serializer))
                                .entryTtl(Duration.ofSeconds(ttl)))
                .transactionAware()
                .build();
    }

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(name = "app.rate.backend", havingValue = "redis")
    RedisClient limiterClient(
            @Value("${spring.data.redis.host}") String host,
            @Value("${spring.data.redis.port}") int port,
            @Value("${spring.data.redis.password}") String password) {
        var url = RedisURI.builder().withHost(host).withPort(port);
        if (!password.isEmpty()) url.withPassword(password.toCharArray());
        return RedisClient.create(url.build());
    }

    @Bean
    @ConditionalOnProperty(name = "app.rate.backend", havingValue = "redis")
    Buckets distributed(RedisClient client) {
        var proxy =
                Bucket4jLettuce.casBasedBuilder(client)
                        .expirationAfterWrite(
                                ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(
                                        Duration.ofMinutes(1)))
                        .build();
        return (key, count, time) ->
                proxy.builder()
                        .build(
                                ("limits:" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                                () ->
                                        BucketConfiguration.builder()
                                                .addLimit(b ->
                                                        b.capacity(count).refillGreedy(count, time))
                                                .build());
    }
}

package com.fleetflow.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Selects the single {@link RateLimitStore} strategy for the application.
 *
 * <ul>
 *   <li>rate limiting disabled: no-op store</li>
 *   <li>enabled: Redis, wrapped with an in-memory failover when the fallback is enabled</li>
 * </ul>
 */
@Configuration
public class RateLimitConfiguration {

    @Bean
    public RateLimitStore rateLimitStore(
            RateLimitProperties properties,
            RateLimitFallbackProperties fallbackProperties,
            ObjectProvider<StringRedisTemplate> redisTemplate) {
        if (!properties.enabled()) {
            return new DisabledRateLimitStore();
        }
        RateLimitStore redis = new RedisRateLimitStore(redisTemplate.getObject());
        if (!fallbackProperties.enabled()) {
            return redis;
        }
        return new FallbackRateLimitStore(
                redis,
                new InMemoryRateLimitStore(fallbackProperties.maxEntries()),
                fallbackProperties.failureThreshold(),
                fallbackProperties.cooldown());
    }
}

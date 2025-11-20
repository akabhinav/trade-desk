package com.tradedesk.common.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Rate Limiting Configuration
 *
 * Protects services from overload:
 * - Per-user rate limits
 * - Per-IP rate limits
 * - Per-campaign rate limits
 * - Global rate limits
 *
 * Uses Token Bucket algorithm with Resilience4j
 */
@Configuration
public class RateLimitingConfig {

    /**
     * Global API rate limiter
     * 10,000 requests per second
     */
    @Bean
    public RateLimiter globalApiRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(10_000)
                .timeoutDuration(Duration.ofMillis(100))
                .build();

        return RateLimiterRegistry.of(config)
                .rateLimiter("global-api");
    }

    /**
     * Bid request rate limiter
     * 5,000 requests per second (high priority)
     */
    @Bean
    public RateLimiter bidRequestRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(5_000)
                .timeoutDuration(Duration.ofMillis(50))
                .build();

        return RateLimiterRegistry.of(config)
                .rateLimiter("bid-request");
    }

    /**
     * User profile lookup rate limiter
     * 10,000 requests per second
     */
    @Bean
    public RateLimiter userProfileRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(10_000)
                .timeoutDuration(Duration.ofMillis(100))
                .build();

        return RateLimiterRegistry.of(config)
                .rateLimiter("user-profile");
    }

    /**
     * Per-user rate limiter (prevent abuse)
     * 100 requests per minute per user
     */
    @Bean
    public RateLimiterRegistry perUserRateLimiterRegistry() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofMinutes(1))
                .limitForPeriod(100)
                .timeoutDuration(Duration.ofMillis(100))
                .build();

        return RateLimiterRegistry.of(config);
    }

    /**
     * Per-IP rate limiter (DDoS protection)
     * 1,000 requests per minute per IP
     */
    @Bean
    public RateLimiterRegistry perIpRateLimiterRegistry() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofMinutes(1))
                .limitForPeriod(1_000)
                .timeoutDuration(Duration.ofMillis(100))
                .build();

        return RateLimiterRegistry.of(config);
    }
}

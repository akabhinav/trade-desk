package com.tradedesk.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Multi-Tier Cache Manager
 *
 * Performance targets:
 * - L1 (Caffeine): Sub-millisecond access, 100K entries
 * - L2 (Redis/Aerospike): 1-5ms access, millions of entries
 * - L3 (Cold storage): 8ms data thaw time, petabyte scale
 *
 * Cache hierarchy:
 * 1. Check L1 (in-memory) - fastest
 * 2. If miss, check L2 (distributed cache)
 * 3. If miss, fetch from L3 (cold storage)
 * 4. Populate upper tiers on cache miss
 */
@Service
@Slf4j
public class MultiTierCacheManager<T> {

    private final Cache<String, T> l1Cache; // Caffeine
    private final ReactiveRedisTemplate<String, String> redisTemplate; // L2
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    @Value("${cache.l1.max-size:100000}")
    private long l1MaxSize;

    @Value("${cache.l1.ttl-minutes:10}")
    private long l1TtlMinutes;

    @Value("${cache.l2.ttl-minutes:60}")
    private long l2TtlMinutes;

    public MultiTierCacheManager(
            ReactiveRedisTemplate<String, String> redisTemplate,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry) {

        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;

        // Initialize L1 cache with Caffeine
        this.l1Cache = Caffeine.newBuilder()
                .maximumSize(100_000) // 100K entries
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats() // Enable metrics
                .build();

        // Register cache metrics
        registerMetrics();
    }

    /**
     * Get from cache with multi-tier fallback
     *
     * Performance: P99 < 1ms (L1 hit), P99 < 5ms (L2 hit)
     */
    public Mono<T> get(String key, Class<T> valueType, Mono<T> coldStorageFallback) {
        long startTime = System.nanoTime();

        // L1 - Check Caffeine cache (sub-millisecond)
        T l1Value = l1Cache.getIfPresent(key);
        if (l1Value != null) {
            recordLatency("l1", startTime);
            recordHit("l1");
            log.debug("L1 cache hit for key: {}", key);
            return Mono.just(l1Value);
        }
        recordMiss("l1");

        // L2 - Check Redis (1-5ms)
        return redisTemplate.opsForValue().get(key)
                .flatMap(l2Value -> {
                    try {
                        T value = objectMapper.readValue(l2Value, valueType);
                        // Promote to L1
                        l1Cache.put(key, value);
                        recordLatency("l2", startTime);
                        recordHit("l2");
                        log.debug("L2 cache hit for key: {}", key);
                        return Mono.just(value);
                    } catch (JsonProcessingException e) {
                        log.error("Failed to deserialize L2 cache value", e);
                        return Mono.empty();
                    }
                })
                .switchIfEmpty(
                        // L3 - Fetch from cold storage (8ms target)
                        coldStorageFallback
                                .doOnNext(value -> {
                                    recordMiss("l2");
                                    recordHit("l3");
                                    recordLatency("l3", startTime);
                                    // Populate L1 and L2
                                    putAllTiers(key, value);
                                    log.debug("L3 cache miss, fetched from cold storage for key: {}", key);
                                })
                                .doOnError(e -> {
                                    recordMiss("l3");
                                    log.error("Failed to fetch from cold storage for key: {}", key, e);
                                })
                );
    }

    /**
     * Put value in all cache tiers
     */
    public void putAllTiers(String key, T value) {
        // L1
        l1Cache.put(key, value);

        // L2 - Async, fire-and-forget
        try {
            String serialized = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue()
                    .set(key, serialized, Duration.ofMinutes(l2TtlMinutes))
                    .subscribe(
                            result -> log.debug("Stored in L2 cache: {}", key),
                            error -> log.error("Failed to store in L2 cache: {}", key, error)
                    );
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize value for L2 cache", e);
        }
    }

    /**
     * Put value only in L1 cache (for frequently accessed data)
     */
    public void putL1(String key, T value) {
        l1Cache.put(key, value);
    }

    /**
     * Put value only in L2 cache
     */
    public Mono<Boolean> putL2(String key, T value) {
        try {
            String serialized = objectMapper.writeValueAsString(value);
            return redisTemplate.opsForValue()
                    .set(key, serialized, Duration.ofMinutes(l2TtlMinutes));
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize value for L2 cache", e);
            return Mono.just(false);
        }
    }

    /**
     * Invalidate from all tiers
     */
    public Mono<Boolean> invalidate(String key) {
        l1Cache.invalidate(key);
        return redisTemplate.delete(key).map(count -> count > 0);
    }

    /**
     * Invalidate all (use with caution)
     */
    public void invalidateAll() {
        l1Cache.invalidateAll();
        // Note: Redis FLUSHDB should be done carefully in production
    }

    /**
     * Get L1 cache statistics
     */
    public CacheStats getL1Stats() {
        return l1Cache.stats();
    }

    /**
     * Warm cache with data (predictive warming)
     */
    public Mono<Void> warmCache(String key, T value) {
        putAllTiers(key, value);
        return Mono.empty();
    }

    // Metrics

    private void recordHit(String tier) {
        meterRegistry.counter("cache.hit", "tier", tier).increment();
    }

    private void recordMiss(String tier) {
        meterRegistry.counter("cache.miss", "tier", tier).increment();
    }

    private void recordLatency(String tier, long startNanos) {
        long durationNanos = System.nanoTime() - startNanos;
        meterRegistry.timer("cache.access.duration", "tier", tier)
                .record(durationNanos, TimeUnit.NANOSECONDS);
    }

    private void registerMetrics() {
        // Register L1 cache stats
        meterRegistry.gauge("cache.l1.size", l1Cache, Cache::estimatedSize);
        meterRegistry.gauge("cache.l1.hit.rate", l1Cache, cache ->
                cache.stats().hitRate());
        meterRegistry.gauge("cache.l1.eviction.count", l1Cache, cache ->
                cache.stats().evictionCount());
    }
}

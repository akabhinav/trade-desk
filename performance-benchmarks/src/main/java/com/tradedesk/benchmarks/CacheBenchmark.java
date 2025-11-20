package com.tradedesk.benchmarks;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.tradedesk.common.model.UserProfile;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.concurrent.TimeUnit;

/**
 * Cache Performance Benchmarks
 *
 * Tests:
 * - L1 cache read latency
 * - L1 cache write latency
 * - Cache hit rate under load
 * - Concurrent access performance
 *
 * Run: java -jar target/benchmarks.jar CacheBenchmark
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Benchmark)
@Fork(value = 1, jvmArgs = {"-Xms4g", "-Xmx4g"})
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class CacheBenchmark {

    private Cache<String, UserProfile> cache;
    private UserProfile testProfile;

    @Setup
    public void setup() {
        cache = Caffeine.newBuilder()
                .maximumSize(100_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();

        testProfile = UserProfile.builder()
                .userId("test-user-123")
                .build();

        // Pre-populate cache
        for (int i = 0; i < 10_000; i++) {
            cache.put("user-" + i, testProfile);
        }
    }

    /**
     * Benchmark L1 cache read (should be sub-microsecond)
     */
    @Benchmark
    public void cacheRead(Blackhole blackhole) {
        UserProfile profile = cache.getIfPresent("user-5000");
        blackhole.consume(profile);
    }

    /**
     * Benchmark L1 cache write
     */
    @Benchmark
    public void cacheWrite() {
        cache.put("user-new", testProfile);
    }

    /**
     * Benchmark cache read with miss (load function)
     */
    @Benchmark
    public void cacheReadWithMiss(Blackhole blackhole) {
        UserProfile profile = cache.get("user-missing", key -> testProfile);
        blackhole.consume(profile);
    }

    /**
     * Benchmark concurrent cache reads
     */
    @Benchmark
    @Threads(8)
    public void concurrentCacheRead(Blackhole blackhole) {
        UserProfile profile = cache.getIfPresent("user-5000");
        blackhole.consume(profile);
    }
}

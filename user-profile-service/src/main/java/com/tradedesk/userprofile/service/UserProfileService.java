package com.tradedesk.userprofile.service;

import com.tradedesk.cache.AerospikeCacheManager;
import com.tradedesk.cache.MultiTierCacheManager;
import com.tradedesk.common.model.UserProfile;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * User Profile Service
 *
 * Performance Requirements:
 * - 5-10ms retrieval time from DMP/CDP
 * - Sub-millisecond access from hot cache
 * - Support for 11M QPS
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserProfileService {

    private final AerospikeCacheManager aerospikeCache;
    private final MultiTierCacheManager<UserProfile> multiTierCache;
    private final MeterRegistry meterRegistry;

    /**
     * Get user profile with multi-tier caching
     *
     * Cache hierarchy:
     * 1. L1 (Caffeine) - sub-ms
     * 2. L2 (Aerospike) - 1-5ms
     * 3. L3 (Cold storage/DMP) - 5-10ms
     */
    public Mono<UserProfile> getUserProfile(String userId) {
        Timer.Sample sample = Timer.start(meterRegistry);

        // Try multi-tier cache with cold storage fallback
        return multiTierCache.get(
                "user:" + userId,
                UserProfile.class,
                fetchFromDmp(userId) // L3 fallback
        )
        .doOnSuccess(profile -> {
            sample.stop(meterRegistry.timer("userprofile.get.duration", "status", "success"));
            log.debug("Retrieved user profile for userId: {}", userId);
        })
        .doOnError(error -> {
            sample.stop(meterRegistry.timer("userprofile.get.duration", "status", "error"));
            log.error("Failed to get user profile for userId: {}", userId, error);
        });
    }

    /**
     * Update user profile (e.g., after enrichment)
     */
    public Mono<Void> updateUserProfile(String userId, UserProfile profile) {
        profile.setLastUpdated(Instant.now());

        // Store in all cache tiers
        multiTierCache.putAllTiers("user:" + userId, profile);

        // Async write to Aerospike
        aerospikeCache.putUserProfile(userId, profile);

        // TODO: Async write to cold storage (Delta Lake)

        meterRegistry.counter("userprofile.update", "status", "success").increment();

        return Mono.empty();
    }

    /**
     * Delete user profile (GDPR/CCPA compliance)
     */
    public Mono<Boolean> deleteUserProfile(String userId) {
        // Invalidate from all cache tiers
        return multiTierCache.invalidate("user:" + userId)
                .flatMap(invalidated -> {
                    // Delete from Aerospike
                    CompletableFuture<Boolean> deleted = aerospikeCache.deleteUserProfile(userId);

                    // TODO: Mark as deleted in cold storage

                    meterRegistry.counter("userprofile.delete", "status", "success").increment();

                    return Mono.fromFuture(deleted);
                });
    }

    /**
     * Enrich user profile with third-party data
     */
    public Mono<UserProfile> enrichUserProfile(String userId, UserProfile baseProfile) {
        // Simulate third-party data enrichment
        // In production, this would call external DMPs (LiveRamp, Neustar, etc.)

        Timer.Sample sample = Timer.start(meterRegistry);

        return Mono.fromCallable(() -> {
            // Add third-party segments
            if (baseProfile.getThirdPartyData() == null) {
                baseProfile.setThirdPartyData(UserProfile.ThirdPartyData.builder().build());
            }

            // Simulate enrichment (would be actual API calls in production)
            // Example: Income prediction, LTV prediction, etc.

            sample.stop(meterRegistry.timer("userprofile.enrich.duration"));
            return baseProfile;
        })
        .doOnNext(enrichedProfile -> {
            // Store enriched profile back to cache
            updateUserProfile(userId, enrichedProfile).subscribe();
        });
    }

    /**
     * Fetch from DMP/CDP (L3 - cold storage)
     * Target: 5-10ms with 8ms data thaw time
     */
    private Mono<UserProfile> fetchFromDmp(String userId) {
        Timer.Sample sample = Timer.start(meterRegistry);

        return Mono.fromCallable(() -> {
            // Simulate DMP/CDP fetch
            // In production, this would query Delta Lake or CDP APIs

            // Check Aerospike first (before going to cold storage)
            CompletableFuture<UserProfile> aerospikeProfile = aerospikeCache.getUserProfile(userId);
            UserProfile profile = aerospikeProfile.join();

            if (profile != null) {
                sample.stop(meterRegistry.timer("userprofile.dmp.fetch.duration", "source", "aerospike"));
                return profile;
            }

            // Simulate cold storage fetch (Delta Lake thaw time: 8ms target)
            profile = fetchFromColdStorage(userId);

            sample.stop(meterRegistry.timer("userprofile.dmp.fetch.duration", "source", "cold_storage"));
            return profile;
        })
        .doOnSuccess(profile -> {
            if (profile != null) {
                meterRegistry.counter("userprofile.dmp.fetch", "status", "hit").increment();
            } else {
                meterRegistry.counter("userprofile.dmp.fetch", "status", "miss").increment();
            }
        });
    }

    /**
     * Fetch from cold storage (Delta Lake)
     * Target: 8ms data thaw time
     */
    private UserProfile fetchFromColdStorage(String userId) {
        // In production, this would use Spark/Databricks to query Delta Lake
        // For now, return null (profile not found)

        log.debug("Cold storage fetch for userId: {}", userId);

        // Simulate 8ms thaw time
        try {
            Thread.sleep(8);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Return null if not found (would create default profile in production)
        return null;
    }

    /**
     * Warm cache with predicted user profiles
     * Uses AI/ML to predict which users will be active
     */
    public Mono<Void> warmCache(String userId) {
        return fetchFromDmp(userId)
                .flatMap(profile -> {
                    if (profile != null) {
                        multiTierCache.warmCache("user:" + userId, profile);
                        meterRegistry.counter("userprofile.cache.warm", "status", "success").increment();
                    }
                    return Mono.empty();
                });
    }
}

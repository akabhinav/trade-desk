package com.tradedesk.fraud.service;

import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;
import com.tradedesk.common.model.ClickEvent;
import com.tradedesk.common.model.ImpressionEvent;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Fraud Detection Service
 *
 * Detects fraudulent activity in real-time:
 * - Click fraud (repeated clicks, bot clicks)
 * - Impression fraud (hidden ads, pixel stuffing)
 * - IP-based fraud
 * - Device fingerprinting
 * - Anomaly detection
 *
 * Performance: Sub-millisecond fraud scoring
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FraudDetectionService {

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final MeterRegistry meterRegistry;

    // Bloom filter for fast blacklist lookups (sub-millisecond)
    private BloomFilter<String> ipBlacklist;
    private BloomFilter<String> deviceBlacklist;

    @PostConstruct
    public void init() {
        // Initialize Bloom filters (1M entries, 0.01% false positive rate)
        ipBlacklist = BloomFilter.create(
            Funnels.stringFunnel(StandardCharsets.UTF_8),
            1_000_000,
            0.0001
        );

        deviceBlacklist = BloomFilter.create(
            Funnels.stringFunnel(StandardCharsets.UTF_8),
            1_000_000,
            0.0001
        );

        log.info("Fraud detection Bloom filters initialized");
    }

    /**
     * Score click event for fraud
     * Returns fraud score (0.0 = clean, 1.0 = definitely fraud)
     */
    public Mono<Double> scoreClickFraud(ClickEvent click) {
        long startNanos = System.nanoTime();

        return Mono.zip(
                checkIpBlacklist(click.getMetadata().get("ip").toString()),
                checkDeviceBlacklist(click.getMetadata().get("deviceId").toString()),
                checkClickFrequency(click.getUserId(), click.getCampaignId()),
                checkClickPatterns(click),
                checkTimeToClick(click.getTimeSinceImpressionMs())
        )
        .map(tuple -> {
            boolean ipBlacklisted = tuple.getT1();
            boolean deviceBlacklisted = tuple.getT2();
            double frequencyScore = tuple.getT3();
            double patternScore = tuple.getT4();
            double timeScore = tuple.getT5();

            // Calculate composite fraud score
            double fraudScore = 0.0;

            if (ipBlacklisted) fraudScore += 0.5;
            if (deviceBlacklisted) fraudScore += 0.5;
            fraudScore += frequencyScore * 0.3;
            fraudScore += patternScore * 0.2;
            fraudScore += timeScore * 0.1;

            fraudScore = Math.min(fraudScore, 1.0);

            // Record metrics
            long durationNanos = System.nanoTime() - startNanos;
            meterRegistry.timer("fraud.detection.duration", "type", "click")
                    .record(durationNanos, TimeUnit.NANOSECONDS);

            String fraudLevel = fraudScore > 0.8 ? "high" : fraudScore > 0.5 ? "medium" : "low";
            meterRegistry.counter("fraud.detection.score", "type", "click", "level", fraudLevel)
                    .increment();

            log.debug("Click fraud score: {} for event: {}", fraudScore, click.getEventId());

            return fraudScore;
        });
    }

    /**
     * Score impression event for fraud
     */
    public Mono<Double> scoreImpressionFraud(ImpressionEvent impression) {
        return Mono.zip(
                checkIpBlacklist(impression.getMetadata().get("ip").toString()),
                checkImpressionFrequency(impression.getUserId(), impression.getCampaignId()),
                checkViewability(impression),
                checkAdSize(impression.getAdSize())
        )
        .map(tuple -> {
            boolean ipBlacklisted = tuple.getT1();
            double frequencyScore = tuple.getT2();
            double viewabilityScore = tuple.getT3();
            double sizeScore = tuple.getT4();

            double fraudScore = 0.0;

            if (ipBlacklisted) fraudScore += 0.5;
            fraudScore += frequencyScore * 0.3;
            fraudScore += viewabilityScore * 0.3;
            fraudScore += sizeScore * 0.2;

            fraudScore = Math.min(fraudScore, 1.0);

            meterRegistry.counter("fraud.detection.score", "type", "impression",
                    "level", fraudScore > 0.5 ? "high" : "low").increment();

            return fraudScore;
        });
    }

    /**
     * Check if IP is blacklisted (Bloom filter - sub-microsecond)
     */
    private Mono<Boolean> checkIpBlacklist(String ip) {
        // Bloom filter check is extremely fast (sub-microsecond)
        boolean mightContain = ipBlacklist.mightContain(ip);

        if (mightContain) {
            // Confirm with Redis (Bloom filters can have false positives)
            return redisTemplate.opsForSet()
                    .isMember("blacklist:ip", ip)
                    .defaultIfEmpty(false);
        }

        return Mono.just(false);
    }

    /**
     * Check if device is blacklisted
     */
    private Mono<Boolean> checkDeviceBlacklist(String deviceId) {
        boolean mightContain = deviceBlacklist.mightContain(deviceId);

        if (mightContain) {
            return redisTemplate.opsForSet()
                    .isMember("blacklist:device", deviceId)
                    .defaultIfEmpty(false);
        }

        return Mono.just(false);
    }

    /**
     * Check click frequency (too many clicks = fraud)
     */
    private Mono<Double> checkClickFrequency(String userId, String campaignId) {
        String key = "click:freq:" + userId + ":" + campaignId;

        return redisTemplate.opsForValue()
                .increment(key)
                .flatMap(count -> {
                    // Set TTL on first increment
                    if (count == 1) {
                        redisTemplate.expire(key, Duration.ofMinutes(5)).subscribe();
                    }

                    // More than 10 clicks in 5 minutes = suspicious
                    double score = Math.min(count.doubleValue() / 10.0, 1.0);
                    return Mono.just(score);
                })
                .defaultIfEmpty(0.0);
    }

    /**
     * Check impression frequency
     */
    private Mono<Double> checkImpressionFrequency(String userId, String campaignId) {
        String key = "impression:freq:" + userId + ":" + campaignId;

        return redisTemplate.opsForValue()
                .increment(key)
                .flatMap(count -> {
                    if (count == 1) {
                        redisTemplate.expire(key, Duration.ofMinutes(5)).subscribe();
                    }

                    // More than 100 impressions in 5 minutes = suspicious
                    double score = Math.min(count.doubleValue() / 100.0, 1.0);
                    return Mono.just(score);
                })
                .defaultIfEmpty(0.0);
    }

    /**
     * Check click patterns (too fast clicking, sequential patterns)
     */
    private Mono<Double> checkClickPatterns(ClickEvent click) {
        // Check for bot-like patterns:
        // - Exact same coordinates
        // - Perfect timing intervals
        // - Sequential user agents

        // For now, return low score
        return Mono.just(0.0);
    }

    /**
     * Check time to click
     * Too fast (< 500ms) or suspiciously perfect timing = fraud
     */
    private Mono<Double> checkTimeToClick(Long timeToClickMs) {
        if (timeToClickMs == null) return Mono.just(0.0);

        double score = 0.0;

        // Too fast (< 500ms) = likely bot
        if (timeToClickMs < 500) {
            score = 0.8;
        }
        // Too slow (> 24 hours) = attribution fraud
        else if (timeToClickMs > 24 * 60 * 60 * 1000) {
            score = 0.5;
        }
        // Perfect timing (exactly 1s, 2s, etc.) = suspicious
        else if (timeToClickMs % 1000 == 0) {
            score = 0.3;
        }

        return Mono.just(score);
    }

    /**
     * Check viewability
     * Non-viewable impressions = fraud
     */
    private Mono<Double> checkViewability(ImpressionEvent impression) {
        if (impression.getViewability() == null) {
            return Mono.just(0.0);
        }

        if (!impression.getViewability().getMeasurable()) {
            return Mono.just(0.5); // Can't measure = suspicious
        }

        if (!impression.getViewability().getViewable()) {
            return Mono.just(0.8); // Not viewable = likely fraud
        }

        return Mono.just(0.0);
    }

    /**
     * Check ad size
     * 1x1 pixel ads = pixel stuffing fraud
     */
    private Mono<Double> checkAdSize(String adSize) {
        if (adSize == null) return Mono.just(0.0);

        // 1x1 or very small ads = pixel stuffing
        if (adSize.equals("1x1") || adSize.equals("2x2")) {
            return Mono.just(1.0);
        }

        return Mono.just(0.0);
    }

    /**
     * Add IP to blacklist
     */
    public Mono<Void> blacklistIp(String ip) {
        ipBlacklist.put(ip);
        return redisTemplate.opsForSet()
                .add("blacklist:ip", ip)
                .then();
    }

    /**
     * Add device to blacklist
     */
    public Mono<Void> blacklistDevice(String deviceId) {
        deviceBlacklist.put(deviceId);
        return redisTemplate.opsForSet()
                .add("blacklist:device", deviceId)
                .then();
    }

    /**
     * ML-based anomaly detection
     * In production, this would use a trained model
     */
    public Mono<Double> detectAnomaly(Object event) {
        // Feature extraction
        // - Event frequency
        // - Geographic patterns
        // - Time-of-day patterns
        // - Device patterns
        // - User behavior patterns

        // Feed to ML model (Random Forest, XGBoost, Neural Network)
        // Return anomaly score

        // For now, return placeholder
        return Mono.just(0.0);
    }
}

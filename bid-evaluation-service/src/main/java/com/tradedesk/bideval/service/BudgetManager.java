package com.tradedesk.bideval.service;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Budget Manager
 *
 * Real-time budget tracking and pacing:
 * - Sub-millisecond budget checks
 * - Atomic budget deductions (Redis)
 * - Campaign pacing controls
 * - Daily/lifetime budget enforcement
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BudgetManager {

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final MeterRegistry meterRegistry;

    /**
     * Check if budget is available for campaign
     * Target: Sub-millisecond
     */
    public Mono<Boolean> checkAvailable(String campaignId, String advertiserId) {
        String budgetKey = "budget:campaign:" + campaignId;

        return redisTemplate.opsForValue()
                .get(budgetKey)
                .map(budgetStr -> {
                    BigDecimal remainingBudget = new BigDecimal(budgetStr);
                    boolean available = remainingBudget.compareTo(BigDecimal.ZERO) > 0;

                    meterRegistry.counter("budget.check",
                            "campaign", campaignId,
                            "available", String.valueOf(available))
                            .increment();

                    return available;
                })
                .defaultIfEmpty(true); // If no budget set, allow (should not happen in production)
    }

    /**
     * Deduct budget atomically after winning bid
     */
    public Mono<Boolean> deductBudget(String campaignId, BigDecimal amount) {
        String budgetKey = "budget:campaign:" + campaignId;

        return redisTemplate.opsForValue()
                .increment(budgetKey, -amount.doubleValue())
                .map(remaining -> {
                    boolean success = remaining >= 0;

                    meterRegistry.counter("budget.deduct",
                            "campaign", campaignId,
                            "success", String.valueOf(success))
                            .increment();

                    if (!success) {
                        // Rollback if budget went negative
                        redisTemplate.opsForValue()
                                .increment(budgetKey, amount.doubleValue())
                                .subscribe();
                    }

                    return success;
                });
    }

    /**
     * Set campaign budget
     */
    public Mono<Boolean> setBudget(String campaignId, BigDecimal amount) {
        String budgetKey = "budget:campaign:" + campaignId;

        return redisTemplate.opsForValue()
                .set(budgetKey, amount.toString(), Duration.ofDays(1)); // Daily budget
    }

    /**
     * Get remaining budget
     */
    public Mono<BigDecimal> getRemainingBudget(String campaignId) {
        String budgetKey = "budget:campaign:" + campaignId;

        return redisTemplate.opsForValue()
                .get(budgetKey)
                .map(BigDecimal::new)
                .defaultIfEmpty(BigDecimal.ZERO);
    }

    /**
     * Calculate budget pacing multiplier
     * Returns: < 1.0 if overspending, > 1.0 if underspending
     */
    public Mono<Double> calculatePacingMultiplier(String campaignId) {
        // In production, compare actual spend vs. target spend
        // For now, return neutral
        return Mono.just(1.0);
    }
}

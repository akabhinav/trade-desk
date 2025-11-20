package com.tradedesk.bideval.service;

import com.tradedesk.common.model.BidRequestEvent;
import com.tradedesk.common.model.BidResponseEvent;
import com.tradedesk.common.model.UserProfile;
import com.tradedesk.userprofile.service.UserProfileService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Bid Evaluation Service
 *
 * Performance Requirements:
 * - 3-7ms bid decisioning
 * - Within 100-150ms RTB window
 * - 11M QPS capacity
 *
 * Bid Factor Architecture:
 * - User profile score
 * - Contextual relevance
 * - Historical performance
 * - Predicted CTR/conversion rate
 * - Budget constraints
 * - Inventory quality
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BidEvaluationService {

    private final UserProfileService userProfileService;
    private final BidFactorCalculator bidFactorCalculator;
    private final BudgetManager budgetManager;
    private final AiModelPredictor aiModelPredictor;
    private final MeterRegistry meterRegistry;

    /**
     * Evaluate bid request and generate bid response
     * Critical path: Must complete in 3-7ms
     */
    public Mono<BidResponseEvent> evaluateBid(BidRequestEvent bidRequest) {
        long startNanos = System.nanoTime();

        return Mono.just(bidRequest)
                // Parallel execution for speed
                .flatMap(request -> {
                    // Fetch user profile (5-10ms from cache)
                    Mono<UserProfile> userProfileMono = fetchUserProfile(request);

                    // Check budget availability (sub-ms)
                    Mono<Boolean> budgetAvailableMono = checkBudget(request);

                    // Combine in parallel
                    return Mono.zip(userProfileMono, budgetAvailableMono)
                            .flatMap(tuple -> {
                                UserProfile userProfile = tuple.getT1();
                                Boolean budgetAvailable = tuple.getT2();

                                if (!budgetAvailable) {
                                    recordNoBid("budget_exceeded", startNanos);
                                    return Mono.empty();
                                }

                                // Calculate bid factors (1-2ms)
                                return calculateBid(request, userProfile, startNanos);
                            });
                })
                .doOnNext(response -> {
                    long durationNanos = System.nanoTime() - startNanos;
                    recordBidSuccess(durationNanos);

                    if (durationNanos > 7_000_000) { // > 7ms
                        log.warn("Bid evaluation exceeded 7ms target: {}ns for auction {}",
                                durationNanos, bidRequest.getAuctionId());
                    }
                })
                .doOnError(error -> {
                    recordNoBid("error", startNanos);
                    log.error("Bid evaluation failed for auction: {}", bidRequest.getAuctionId(), error);
                });
    }

    /**
     * Fetch user profile with timeout
     * Target: 5-10ms
     */
    private Mono<UserProfile> fetchUserProfile(BidRequestEvent bidRequest) {
        String userId = bidRequest.getUserId();

        if (userId == null || userId.isEmpty()) {
            // Anonymous user - create minimal profile
            return Mono.just(UserProfile.builder()
                    .userId("anonymous")
                    .build());
        }

        return userProfileService.getUserProfile(userId)
                .timeout(java.time.Duration.ofMillis(10)) // 10ms timeout
                .onErrorReturn(UserProfile.builder()
                        .userId(userId)
                        .build()); // Fallback to empty profile on error
    }

    /**
     * Check budget availability
     * Target: Sub-millisecond
     */
    private Mono<Boolean> checkBudget(BidRequestEvent bidRequest) {
        return budgetManager.checkAvailable(bidRequest.getCampaignId(), bidRequest.getAdvertiserId());
    }

    /**
     * Calculate bid using AI/ML models and bid factors
     * Target: 1-2ms
     */
    private Mono<BidResponseEvent> calculateBid(BidRequestEvent bidRequest,
                                                  UserProfile userProfile,
                                                  long startNanos) {

        return Mono.fromCallable(() -> {
            // Calculate base bid factors
            BidResponseEvent.BidFactors factors = bidFactorCalculator.calculate(bidRequest, userProfile);

            // AI/ML predictions (Koa/Kokai engine simulation)
            double predictedCtr = aiModelPredictor.predictCtr(bidRequest, userProfile);
            double predictedConversionRate = aiModelPredictor.predictConversionRate(bidRequest, userProfile);

            // Calculate final bid price
            BigDecimal bidPrice = calculateFinalBid(factors, predictedCtr, predictedConversionRate, bidRequest);

            // Check if bid meets floor price
            if (bidRequest.getFloorPrice() != null && bidPrice.compareTo(bidRequest.getFloorPrice()) < 0) {
                recordNoBid("below_floor", startNanos);
                return null;
            }

            // Build bid response
            BidResponseEvent response = BidResponseEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(com.tradedesk.common.model.EventType.BID_RESPONSE)
                    .timestamp(Instant.now())
                    .auctionId(bidRequest.getAuctionId())
                    .userId(bidRequest.getUserId())
                    .campaignId(bidRequest.getCampaignId())
                    .advertiserId(bidRequest.getAdvertiserId())
                    .bidPriceMicros(bidPrice.multiply(BigDecimal.valueOf(1_000_000)).longValue())
                    .currency(bidRequest.getCurrency() != null ? bidRequest.getCurrency() : "USD")
                    .creativeId(selectCreative(bidRequest, userProfile))
                    .bidFactors(factors)
                    .processingTimeNanos(System.nanoTime() - startNanos)
                    .won(false) // Will be updated after auction
                    .build();

            // Update factors with AI predictions
            response.getBidFactors().setPredictedCtr(predictedCtr);
            response.getBidFactors().setPredictedConversionRate(predictedConversionRate);

            return response;
        });
    }

    /**
     * Calculate final bid price using all factors
     */
    private BigDecimal calculateFinalBid(BidResponseEvent.BidFactors factors,
                                          double predictedCtr,
                                          double predictedConversionRate,
                                          BidRequestEvent bidRequest) {

        // Base bid * all multipliers
        BigDecimal finalBid = factors.getBaseBid()
                .multiply(BigDecimal.valueOf(factors.getUserProfileScore()))
                .multiply(BigDecimal.valueOf(factors.getContextualScore()))
                .multiply(BigDecimal.valueOf(factors.getHistoricalPerformance()))
                .multiply(BigDecimal.valueOf(predictedCtr))
                .multiply(BigDecimal.valueOf(predictedConversionRate))
                .multiply(BigDecimal.valueOf(factors.getBudgetMultiplier()))
                .multiply(BigDecimal.valueOf(factors.getInventoryQuality()));

        // Apply bid shading (optimize for second-price auctions)
        finalBid = applyBidShading(finalBid, bidRequest);

        return finalBid;
    }

    /**
     * Apply bid shading for auction optimization
     */
    private BigDecimal applyBidShading(BigDecimal bid, BidRequestEvent bidRequest) {
        // Reduce bid by 5-15% to optimize win rate vs. cost
        BigDecimal shadingFactor = BigDecimal.valueOf(0.90); // 10% reduction
        return bid.multiply(shadingFactor);
    }

    /**
     * Select creative based on user profile and context
     */
    private String selectCreative(BidRequestEvent bidRequest, UserProfile userProfile) {
        // In production, this would use dynamic creative optimization (DCO)
        // For now, return a placeholder
        return "creative_" + bidRequest.getCampaignId() + "_default";
    }

    // Metrics

    private void recordBidSuccess(long durationNanos) {
        meterRegistry.timer("bid.evaluation.duration", "status", "success")
                .record(durationNanos, java.util.concurrent.TimeUnit.NANOSECONDS);
        meterRegistry.counter("bid.evaluation.count", "status", "success").increment();
    }

    private void recordNoBid(String reason, long startNanos) {
        long durationNanos = System.nanoTime() - startNanos;
        meterRegistry.timer("bid.evaluation.duration", "status", "no_bid", "reason", reason)
                .record(durationNanos, java.util.concurrent.TimeUnit.NANOSECONDS);
        meterRegistry.counter("bid.evaluation.count", "status", "no_bid", "reason", reason).increment();
    }
}

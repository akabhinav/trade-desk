package com.tradedesk.bideval.service;

import com.tradedesk.common.model.BidRequestEvent;
import com.tradedesk.common.model.BidResponseEvent;
import com.tradedesk.common.model.UserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bid Factor Calculator
 *
 * Calculates granular bid factors for precise bidding:
 * - User profile score (audience targeting)
 * - Contextual score (page/app relevance)
 * - Historical performance (campaign data)
 * - Budget multiplier (pacing)
 * - Inventory quality (publisher/placement quality)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BidFactorCalculator {

    /**
     * Calculate all bid factors
     * Target: Sub-millisecond execution
     */
    public BidResponseEvent.BidFactors calculate(BidRequestEvent bidRequest, UserProfile userProfile) {

        return BidResponseEvent.BidFactors.builder()
                .baseBid(calculateBaseBid(bidRequest))
                .userProfileScore(calculateUserProfileScore(userProfile, bidRequest))
                .contextualScore(calculateContextualScore(bidRequest))
                .historicalPerformance(calculateHistoricalPerformance(bidRequest))
                .budgetMultiplier(calculateBudgetMultiplier(bidRequest))
                .inventoryQuality(calculateInventoryQuality(bidRequest))
                .aiModelVersion("kokai-v2.1")
                .build();
    }

    /**
     * Calculate base bid from campaign settings
     */
    private BigDecimal calculateBaseBid(BidRequestEvent bidRequest) {
        // In production, fetch from campaign configuration
        // For now, use a default
        return BigDecimal.valueOf(2.50); // $2.50 base CPM
    }

    /**
     * Calculate user profile score based on targeting criteria
     * Range: 0.0 - 2.0 (2.0 = perfect match)
     */
    private Double calculateUserProfileScore(UserProfile userProfile, BidRequestEvent bidRequest) {
        if (userProfile == null || "anonymous".equals(userProfile.getUserId())) {
            return 0.5; // Low score for anonymous users
        }

        double score = 1.0; // Base score

        // Audience segment matching
        if (userProfile.getSegments() != null && !userProfile.getSegments().isEmpty()) {
            // Check if user is in target segments
            // In production, this would match against campaign targeting
            score += 0.3;
        }

        // Demographics matching
        if (userProfile.getDemographics() != null) {
            // Age, gender, income matching
            score += 0.2;
        }

        // Behavioral signals
        if (userProfile.getBehavioral() != null) {
            // Recent activity, purchase intent
            score += 0.3;
        }

        // Historical performance
        if (userProfile.getPerformance() != null) {
            Double avgCtr = userProfile.getPerformance().getAverageCtr();
            if (avgCtr != null && avgCtr > 0.01) { // > 1% CTR
                score += 0.2;
            }
        }

        return Math.min(score, 2.0); // Cap at 2.0
    }

    /**
     * Calculate contextual relevance score
     * Range: 0.5 - 1.5
     */
    private Double calculateContextualScore(BidRequestEvent bidRequest) {
        double score = 1.0;

        if (bidRequest.getContext() != null) {
            // Category matching
            String[] categories = bidRequest.getContext().getCategories();
            if (categories != null && categories.length > 0) {
                // Check if categories match campaign targeting
                // For now, boost for premium categories
                if (containsPremiumCategory(categories)) {
                    score += 0.2;
                }
            }

            // Domain/app quality
            String domain = bidRequest.getContext().getDomain();
            if (domain != null && isPremiumPublisher(domain)) {
                score += 0.3;
            }
        }

        // Device type matching
        if (bidRequest.getDevice() != null) {
            String deviceType = bidRequest.getDevice().getDeviceType();
            if ("mobile".equalsIgnoreCase(deviceType)) {
                // Adjust for device preference
                score += 0.1;
            }
        }

        return score;
    }

    /**
     * Calculate historical performance multiplier
     * Range: 0.5 - 2.0
     */
    private Double calculateHistoricalPerformance(BidRequestEvent bidRequest) {
        // In production, query historical campaign performance data
        // For now, return neutral score
        return 1.0;
    }

    /**
     * Calculate budget pacing multiplier
     * Range: 0.5 - 1.5
     */
    private Double calculateBudgetMultiplier(BidRequestEvent bidRequest) {
        // In production, check campaign budget pacing
        // If spending too fast: reduce (< 1.0)
        // If spending too slow: increase (> 1.0)
        return 1.0;
    }

    /**
     * Calculate inventory quality score
     * Range: 0.3 - 1.5
     */
    private Double calculateInventoryQuality(BidRequestEvent bidRequest) {
        double score = 1.0;

        // Brand safety check
        if (bidRequest.getBrandSafety() != null) {
            Integer safetyScore = bidRequest.getBrandSafety().getSafetyScore();
            if (safetyScore != null) {
                if (safetyScore > 80) {
                    score += 0.3; // High quality
                } else if (safetyScore < 50) {
                    score -= 0.5; // Low quality
                }
            }

            // Blocked categories
            String[] blockedCategories = bidRequest.getBrandSafety().getBlockedCategories();
            if (blockedCategories != null && blockedCategories.length > 0) {
                score -= 0.2; // Some risk
            }
        }

        // SSP reputation
        String sspId = bidRequest.getSspId();
        if (isPremiumSsp(sspId)) {
            score += 0.2;
        }

        return Math.max(score, 0.3); // Minimum 0.3
    }

    // Helper methods

    private boolean containsPremiumCategory(String[] categories) {
        List<String> premiumCategories = List.of("news", "finance", "automotive", "technology");
        for (String category : categories) {
            if (premiumCategories.contains(category.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private boolean isPremiumPublisher(String domain) {
        // In production, check against whitelist
        List<String> premiumDomains = List.of("nytimes.com", "wsj.com", "cnn.com", "espn.com");
        return premiumDomains.stream().anyMatch(domain::contains);
    }

    private boolean isPremiumSsp(String sspId) {
        // Check against known premium SSPs
        List<String> premiumSsps = List.of("google", "rubicon", "appnexus", "pubmatic");
        return sspId != null && premiumSsps.stream().anyMatch(sspId::toLowerCase()::contains);
    }
}

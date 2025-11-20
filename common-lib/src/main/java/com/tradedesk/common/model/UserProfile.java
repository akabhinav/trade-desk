package com.tradedesk.common.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * User Profile - Retrieved from DMP/CDP within 5-10ms
 * Stored in Aerospike for sub-millisecond access
 */
@Data
@SuperBuilder
@NoArgsConstructor
public class UserProfile {

    /**
     * Unified user ID (UID2)
     */
    private String userId;

    /**
     * Alternative IDs (cookie, mobile ad ID, etc.)
     */
    private Map<String, String> alternativeIds;

    /**
     * Audience segments
     */
    private List<String> segments;

    /**
     * Demographics
     */
    private Demographics demographics;

    /**
     * Behavioral data
     */
    private BehavioralData behavioral;

    /**
     * Interest categories (IAB taxonomy)
     */
    private List<String> interests;

    /**
     * First-party data from advertiser
     */
    private Map<String, Object> firstPartyData;

    /**
     * Third-party data enrichment
     */
    private ThirdPartyData thirdPartyData;

    /**
     * Historical performance
     */
    private PerformanceMetrics performance;

    /**
     * Last updated timestamp
     */
    private Instant lastUpdated;

    /**
     * TTL for cache eviction (seconds)
     */
    private Integer ttlSeconds;

    /**
     * Privacy preferences
     */
    private PrivacyPreferences privacy;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Demographics {
        private String gender;
        private Integer age;
        private String ageRange;
        private String income;
        private String education;
        private String householdSize;
        private String maritalStatus;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class BehavioralData {
        private List<String> recentSearches;
        private List<String> visitedDomains;
        private List<String> purchaseCategories;
        private Integer pageViewsLast30Days;
        private Integer sessionsLast30Days;
        private String devicePreference;
        private List<String> timeOfDayActivity;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class ThirdPartyData {
        private List<String> dataProviders;
        private Map<String, Object> enrichedAttributes;
        private Double incomePrediction;
        private Double lifetimeValuePrediction;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class PerformanceMetrics {
        private Integer totalImpressions;
        private Integer totalClicks;
        private Integer totalConversions;
        private Double averageCtr;
        private Double averageConversionRate;
        private String lastSeenCampaign;
        private Instant lastInteraction;
        private Integer daysSinceLastConversion;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class PrivacyPreferences {
        private Boolean optedOut;
        private Boolean limitedAdTracking;
        private List<String> consentCategories;
        private String consentString; // IAB TCF string
        private String gdprApplies;
        private String ccpaApplies;
    }
}

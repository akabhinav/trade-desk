package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bid Response Event - must be generated within 3-7ms after bid evaluation
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class BidResponseEvent extends BaseEvent {

    /**
     * Corresponding auction ID from bid request
     */
    private String auctionId;

    /**
     * Bid amount in micros (e.g., $1.50 = 1500000)
     */
    private Long bidPriceMicros;

    /**
     * Currency code
     */
    private String currency;

    /**
     * Creative ID to display
     */
    private String creativeId;

    /**
     * Creative markup (HTML/VAST)
     */
    private String creativeMarkup;

    /**
     * Advertiser domain for transparency
     */
    private String advertiserDomain;

    /**
     * IAB category codes
     */
    private List<String> categories;

    /**
     * Impression tracking URL
     */
    private String impressionTrackingUrl;

    /**
     * Click tracking URL
     */
    private String clickTrackingUrl;

    /**
     * Bid factors used in calculation
     */
    private BidFactors bidFactors;

    /**
     * Processing time in nanoseconds
     */
    private long processingTimeNanos;

    /**
     * Whether this bid won the auction
     */
    private Boolean won;

    /**
     * Win price (if auction won)
     */
    private BigDecimal winPrice;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class BidFactors {
        private BigDecimal baseBid;
        private Double userProfileScore;
        private Double contextualScore;
        private Double historicalPerformance;
        private Double predictedCtr;
        private Double predictedConversionRate;
        private Double budgetMultiplier;
        private Double inventoryQuality;
        private String aiModelVersion;
    }
}

package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Impression Event - fires when ad is displayed
 * Critical for attribution tracking and billing
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ImpressionEvent extends BaseEvent {

    /**
     * Auction ID for correlation
     */
    private String auctionId;

    /**
     * Creative displayed
     */
    private String creativeId;

    /**
     * Win price paid
     */
    private BigDecimal winPrice;

    /**
     * Currency
     */
    private String currency;

    /**
     * Publisher ID
     */
    private String publisherId;

    /**
     * Site/app where ad was shown
     */
    private String placementId;

    /**
     * Ad size
     */
    private String adSize;

    /**
     * Viewability data (may come later)
     */
    private ViewabilityData viewability;

    /**
     * Time to render (ms)
     */
    private Integer renderTimeMs;

    /**
     * User agent
     */
    private String userAgent;

    /**
     * Referrer URL
     */
    private String referrer;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class ViewabilityData {
        private Boolean measurable;
        private Boolean viewable;
        private Integer viewablePercentage;
        private Integer timeInViewMs;
        private String provider;
    }
}

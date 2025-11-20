package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Click Event - fires when user clicks on ad
 * Used for CTR calculation and attribution
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ClickEvent extends BaseEvent {

    /**
     * Auction ID for correlation
     */
    private String auctionId;

    /**
     * Impression ID this click corresponds to
     */
    private String impressionId;

    /**
     * Creative clicked
     */
    private String creativeId;

    /**
     * Landing page URL
     */
    private String landingUrl;

    /**
     * Time since impression (ms)
     */
    private Long timeSinceImpressionMs;

    /**
     * Click coordinates (x, y)
     */
    private ClickCoordinates coordinates;

    /**
     * Click type (standard, video click, etc.)
     */
    private String clickType;

    /**
     * Fraud detection score
     */
    private FraudScore fraudScore;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class ClickCoordinates {
        private Integer x;
        private Integer y;
        private Integer adWidth;
        private Integer adHeight;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class FraudScore {
        private Double score;
        private String provider;
        private Boolean flagged;
        private String[] reasons;
    }
}

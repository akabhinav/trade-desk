package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Viewability Event - measures ad visibility per MRC standards
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ViewabilityEvent extends BaseEvent {

    /**
     * Impression ID this viewability event corresponds to
     */
    private String impressionId;

    /**
     * Auction ID
     */
    private String auctionId;

    /**
     * Creative ID
     */
    private String creativeId;

    /**
     * Was the ad measurable?
     */
    private Boolean measurable;

    /**
     * Was the ad viewable per MRC standards?
     * Display: 50% pixels visible for 1 second
     * Video: 50% pixels visible for 2 seconds
     */
    private Boolean viewable;

    /**
     * Percentage of ad pixels visible
     */
    private Integer viewablePercentage;

    /**
     * Time in view (milliseconds)
     */
    private Integer timeInViewMs;

    /**
     * Viewability provider (IAS, Moat, DoubleVerify)
     */
    private String provider;

    /**
     * Ad position on page
     */
    private String adPosition; // above_fold, below_fold

    /**
     * Measurement method
     */
    private String measurementMethod; // geometric, browser_optimization_api

    /**
     * Video quartiles reached (for video ads)
     */
    private VideoQuartiles videoQuartiles;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class VideoQuartiles {
        private Boolean firstQuartile;
        private Boolean midpoint;
        private Boolean thirdQuartile;
        private Boolean completed;
    }
}

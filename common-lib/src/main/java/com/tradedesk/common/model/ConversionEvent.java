package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Conversion Event - fires when user completes desired action
 * Critical for ROAS calculation and campaign optimization
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ConversionEvent extends BaseEvent {

    /**
     * Conversion type (purchase, signup, download, etc.)
     */
    private String conversionType;

    /**
     * Conversion value (revenue)
     */
    private BigDecimal conversionValue;

    /**
     * Currency
     */
    private String currency;

    /**
     * Order ID / transaction ID
     */
    private String orderId;

    /**
     * Products purchased (for e-commerce)
     */
    private List<Product> products;

    /**
     * Attribution path (impressions and clicks leading to conversion)
     */
    private AttributionPath attributionPath;

    /**
     * Time since first touch (ms)
     */
    private Long timeSinceFirstTouchMs;

    /**
     * Time since last touch (ms)
     */
    private Long timeSinceLastTouchMs;

    /**
     * Conversion pixel ID
     */
    private String pixelId;

    /**
     * Is this a post-view or post-click conversion?
     */
    private AttributionType attributionType;

    public enum AttributionType {
        POST_VIEW,
        POST_CLICK,
        MULTI_TOUCH
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Product {
        private String productId;
        private String name;
        private String category;
        private BigDecimal price;
        private Integer quantity;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class AttributionPath {
        private List<TouchPoint> touchPoints;
        private String attributionModel; // last-click, first-click, linear, time-decay, etc.
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class TouchPoint {
        private String eventId;
        private String eventType;
        private String campaignId;
        private String creativeId;
        private Long timestamp;
        private Double attributionWeight;
    }
}

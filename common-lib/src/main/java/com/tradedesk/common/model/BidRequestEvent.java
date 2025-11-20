package com.tradedesk.common.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Bid Request Event - OpenRTB 2.6 compatible
 * Must be processed within 100-150ms RTB window
 */
@Data
@SuperBuilder
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class BidRequestEvent extends BaseEvent {

    /**
     * Auction ID from SSP/exchange
     */
    private String auctionId;

    /**
     * Impression details
     */
    private Impression impression;

    /**
     * Device information
     */
    private Device device;

    /**
     * User information (may be limited due to privacy)
     */
    private User user;

    /**
     * Site or app context
     */
    private Context context;

    /**
     * Floor price from publisher
     */
    private BigDecimal floorPrice;

    /**
     * Currency code (ISO 4217)
     */
    private String currency;

    /**
     * Allowed creative formats
     */
    private List<String> allowedFormats;

    /**
     * Brand safety signals
     */
    private BrandSafety brandSafety;

    /**
     * Supply-side platform identifier
     */
    private String sspId;

    /**
     * Request received timestamp (for latency tracking)
     */
    private long receivedAtNanos;

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Impression {
        private String id;
        private List<Banner> banners;
        private Video video;
        private Native nativeAd;
        private BigDecimal bidFloor;
        private String[] blockedCategories;
        private String[] blockedAdvertisers;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Banner {
        private Integer width;
        private Integer height;
        private String[] mimes;
        private Integer position;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Video {
        private String[] mimes;
        private Integer minDuration;
        private Integer maxDuration;
        private Integer width;
        private Integer height;
        private Integer[] protocols;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Native {
        private String request;
        private String version;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Device {
        private String userAgent;
        private String ip;
        private String ipv6;
        private String deviceType;
        private String make;
        private String model;
        private String os;
        private String osVersion;
        private Integer deviceWidth;
        private Integer deviceHeight;
        private Geo geo;
        private String ifa; // Identifier for Advertising
        private Boolean lmt; // Limit Ad Tracking
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Geo {
        private Double latitude;
        private Double longitude;
        private String country;
        private String region;
        private String city;
        private String zip;
        private Integer locationType;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class User {
        private String id;
        private String buyerUid; // UID2
        private List<String> audienceSegments;
        private String gender;
        private Integer yearOfBirth;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class Context {
        private String domain;
        private String page;
        private String[] keywords;
        private String[] categories;
        private String publisherId;
        private String bundleId; // For mobile apps
        private String appName;
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    public static class BrandSafety {
        private String[] blockedCategories;
        private String[] blockedDomains;
        private Integer safetyScore;
        private String provider; // IAS, DoubleVerify, etc.
    }
}

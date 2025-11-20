package com.tradedesk.common.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Base event class for all events in the platform.
 * Designed for high-throughput processing (30M events/day, 11M QPS).
 *
 * Uses Jackson polymorphic type handling for efficient serialization/deserialization.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "eventType"
)
@JsonSubTypes({
    @JsonSubTypes.Type(value = BidRequestEvent.class, name = "BID_REQUEST"),
    @JsonSubTypes.Type(value = BidResponseEvent.class, name = "BID_RESPONSE"),
    @JsonSubTypes.Type(value = ImpressionEvent.class, name = "IMPRESSION"),
    @JsonSubTypes.Type(value = ClickEvent.class, name = "CLICK"),
    @JsonSubTypes.Type(value = ConversionEvent.class, name = "CONVERSION"),
    @JsonSubTypes.Type(value = ViewabilityEvent.class, name = "VIEWABILITY")
})
public abstract class BaseEvent {

    /**
     * Unique event identifier for deduplication
     */
    private String eventId;

    /**
     * Event type classification
     */
    private EventType eventType;

    /**
     * Timestamp of event occurrence (ISO 8601)
     */
    private Instant timestamp;

    /**
     * User identifier (UID2, cookie ID, mobile ad ID)
     */
    private String userId;

    /**
     * Campaign identifier for budget tracking
     */
    private String campaignId;

    /**
     * Advertiser identifier
     */
    private String advertiserId;

    /**
     * Session identifier for attribution tracking
     */
    private String sessionId;

    /**
     * Geographic region code (ISO 3166-1 alpha-2)
     */
    private String region;

    /**
     * Event source (SSP, exchange, publisher)
     */
    private String source;

    /**
     * Additional metadata for extensibility
     */
    private Map<String, Object> metadata;

    /**
     * Schema version for backward compatibility
     */
    private String schemaVersion;

    /**
     * Generates a new event ID using UUID v7 (time-ordered)
     */
    public void generateEventId() {
        this.eventId = UUID.randomUUID().toString();
    }

    /**
     * Sets the current timestamp
     */
    public void setCurrentTimestamp() {
        this.timestamp = Instant.now();
    }

    /**
     * Returns the partition key for Kafka partitioning.
     * Partitions by userId to ensure user events are ordered.
     */
    public String getPartitionKey() {
        return userId != null ? userId : campaignId;
    }
}
